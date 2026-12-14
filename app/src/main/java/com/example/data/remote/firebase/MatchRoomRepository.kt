package com.example.data.remote.firebase

import com.example.data.model.MatchCandidateCard
import com.example.data.model.MatchRoomState
import com.example.util.MatchRoomRules
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import kotlin.random.Random

/** A Swipe Match problem whose message can be shown to the user as is. */
class MatchRoomException(message: String) : IllegalStateException(message)

class MatchRoomRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {

    companion object {
        private const val COLLECTION_ROOMS = "match_rooms"
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val MAX_CODE_ATTEMPTS = 5
        const val MAX_PARTICIPANTS = 10

        fun generateRoomCode(): String {
            return (1..6).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")
        }
    }

    /** Transactions wrap errors, so dig out our own message or explain a rules rejection plainly. */
    private fun Exception.userFacing(
        deniedMessage: String = "This room can no longer be changed. It may have expired or closed."
    ): Exception {
        var cause: Throwable? = this
        while (cause != null) {
            if (cause is MatchRoomException) return cause
            cause = cause.cause
        }
        if (this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return MatchRoomException(deniedMessage)
        }
        return this
    }

    private fun requireUid(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to create or join live Swipe-to-Match rooms.")
    }

    suspend fun createRoom(
        hostName: String,
        regionCode: String,
        selectedProviders: List<String>,
        candidates: List<MatchCandidateCard>,
        roomCodeOverride: String? = null
    ): Result<MatchRoomState> {
        return try {
            val uid = requireUid()
            val cleanHostName = hostName.trim().ifBlank { "WatchPilot Host" }.take(80)
            val providersCsv = selectedProviders.joinToString(",").take(500)
            val candidatesJson = serializeCandidates(candidates.take(18))
            val attempts = if (roomCodeOverride != null) 1 else MAX_CODE_ATTEMPTS

            var createdRef: DocumentReference? = null
            for (attempt in 1..attempts) {
                val roomCode = (roomCodeOverride ?: generateRoomCode()).uppercase().trim()
                val docRef = firestore.collection(COLLECTION_ROOMS).document(roomCode)
                val now = System.currentTimeMillis()
                val payload = hashMapOf<String, Any?>(
                    "roomCode" to roomCode,
                    "hostUid" to uid,
                    "hostName" to cleanHostName,
                    "regionCode" to regionCode.ifBlank { "US" }.take(16),
                    "selectedProviders" to providersCsv,
                    "status" to "OPEN",
                    "participantUids" to listOf(uid),
                    "candidatesJson" to candidatesJson,
                    "swipesByUid" to emptyMap<String, String>(),
                    "matchedMediaId" to null,
                    "matchedTitle" to null,
                    "matchedPosterUrl" to null,
                    "createdAt" to now,
                    "expireAt" to Timestamp(Date(now + MatchRoomRules.ROOM_DELETE_AFTER_MS)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                // Claim the code only if no room uses it, so a clash never touches someone else's room.
                val claimed = firestore.runTransaction<Boolean> { tx ->
                    if (tx.get(docRef).exists()) {
                        false
                    } else {
                        tx.set(docRef, payload)
                        true
                    }
                }.await()
                if (claimed) {
                    createdRef = docRef
                    break
                }
            }
            val docRef = createdRef
                ?: throw MatchRoomException("Could not get a free room code. Please try again.")
            val snap = docRef.get().await()
            val parsed = parseRoomSnapshot(snap)
                ?: throw IllegalStateException("Failed to read created room ${docRef.id}.")
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A new room has nothing to expire, so a rejection here is not about this room.
            Result.failure(e.userFacing("Could not create a room right now. Please try again later."))
        }
    }

    suspend fun joinRoom(rawRoomCode: String): Result<MatchRoomState> {
        return try {
            val uid = requireUid()
            val roomCode = MatchRoomRules.extractRoomCode(rawRoomCode)
                ?: return Result.failure(IllegalArgumentException("Enter a valid 6-character room code (e.g., WP2026)."))

            val docRef = firestore.collection(COLLECTION_ROOMS).document(roomCode)
            // A transaction, so two people joining at once cannot drop each other or overfill the room.
            firestore.runTransaction<Unit> { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    throw MatchRoomException("Room $roomCode not found. Check the code with your host.")
                }
                val room = parseRoomSnapshot(snap)
                    ?: throw MatchRoomException("Could not read room $roomCode.")
                if (uid in room.participantUids) return@runTransaction Unit
                if (MatchRoomRules.isExpired(room, System.currentTimeMillis())) {
                    throw MatchRoomException("Room $roomCode has expired. Ask your host to start a new one.")
                }
                if (room.status != "OPEN") {
                    throw MatchRoomException("Room $roomCode is already ${room.status.lowercase()}.")
                }
                if (room.participantUids.size >= MAX_PARTICIPANTS) {
                    throw MatchRoomException("Room $roomCode is full (max $MAX_PARTICIPANTS participants).")
                }
                tx.update(
                    docRef,
                    mapOf(
                        "participantUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Unit
            }.await()
            val room = parseRoomSnapshot(docRef.get().await())
                ?: throw MatchRoomException("Room $roomCode no longer exists.")
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e.userFacing())
        }
    }

    suspend fun recordRightSwipe(rawRoomCode: String, candidate: MatchCandidateCard): Result<MatchRoomState> {
        return try {
            val uid = requireUid()
            val roomCode = rawRoomCode.uppercase().trim()
            val docRef = firestore.collection(COLLECTION_ROOMS).document(roomCode)
            // A transaction, so two people swiping at the same moment cannot both miss the match.
            firestore.runTransaction<Unit> { tx ->
                val room = parseRoomSnapshot(tx.get(docRef))
                    ?: throw MatchRoomException("Room $roomCode no longer exists.")
                if (uid !in room.participantUids) {
                    throw MatchRoomException("Join room $roomCode before swiping.")
                }
                // Once the room has a result or is closed, later swipes change nothing.
                if (room.status != "OPEN") return@runTransaction Unit
                if (MatchRoomRules.isExpired(room, System.currentTimeMillis())) {
                    throw MatchRoomException("Room $roomCode has expired. Start a new room to keep swiping.")
                }
                val deckCard = room.candidates.find { it.id == candidate.id }
                    ?: throw MatchRoomException("That title is not in this room's deck.")

                val updatedLikes = (room.swipesByUid[uid].orEmpty() + deckCard.id).filter { it.isNotBlank() }
                val mergedSwipes = room.swipesByUid.toMutableMap().apply { put(uid, updatedLikes.toSet()) }
                val isMutualMatch = room.participantUids.size >= 2 &&
                    room.participantUids.all { deckCard.id in mergedSwipes[it].orEmpty() }

                val updates = mutableMapOf<String, Any?>(
                    "swipesByUid.$uid" to updatedLikes.joinToString(","),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isMutualMatch) {
                    updates.putAll(matchedFields(deckCard))
                }
                tx.update(docRef, updates)
                Unit
            }.await()
            val updatedSnap = docRef.get().await()
            Result.success(
                parseRoomSnapshot(updatedSnap)
                    ?: return Result.failure(IllegalStateException("Room $roomCode no longer exists."))
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e.userFacing())
        }
    }

    /** The host settles the room on one of the deck's titles, for when the deck ran out without a match. */
    suspend fun pickResult(rawRoomCode: String, candidateId: String): Result<MatchRoomState> {
        return try {
            val uid = requireUid()
            val roomCode = rawRoomCode.uppercase().trim()
            val docRef = firestore.collection(COLLECTION_ROOMS).document(roomCode)
            firestore.runTransaction<Unit> { tx ->
                val room = parseRoomSnapshot(tx.get(docRef))
                    ?: throw MatchRoomException("Room $roomCode no longer exists.")
                if (room.hostUid != uid) throw MatchRoomException("Only the host can pick for the room.")
                if (room.status != "OPEN") return@runTransaction Unit
                if (MatchRoomRules.isExpired(room, System.currentTimeMillis())) {
                    throw MatchRoomException("Room $roomCode has expired. Start a new room.")
                }
                val deckCard = room.candidates.find { it.id == candidateId }
                    ?: throw MatchRoomException("That title is not in this room's deck.")
                tx.update(docRef, matchedFields(deckCard) + ("updatedAt" to FieldValue.serverTimestamp()))
                Unit
            }.await()
            val room = parseRoomSnapshot(docRef.get().await())
                ?: throw MatchRoomException("Room $roomCode no longer exists.")
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e.userFacing())
        }
    }

    private fun matchedFields(card: MatchCandidateCard): Map<String, Any?> = mapOf(
        "status" to "MATCHED",
        "matchedMediaId" to card.id,
        "matchedTitle" to card.title,
        "matchedPosterUrl" to card.posterUrl
    )

    suspend fun closeRoom(rawRoomCode: String): Result<Unit> {
        return try {
            requireUid()
            val roomCode = rawRoomCode.uppercase().trim()
            firestore.collection(COLLECTION_ROOMS).document(roomCode).update(
                mapOf(
                    "status" to "CLOSED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeRoom(rawRoomCode: String): Flow<MatchRoomState?> = callbackFlow {
        val roomCode = rawRoomCode.uppercase().trim()
        val registration = firestore.collection(COLLECTION_ROOMS).document(roomCode)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    trySend(null)
                } else {
                    trySend(parseRoomSnapshot(snapshot))
                }
            }
        awaitClose { registration.remove() }
    }

    private fun serializeCandidates(candidates: List<MatchCandidateCard>): String {
        val arr = JSONArray()
        for (c in candidates) {
            val obj = JSONObject()
            obj.put("id", c.id)
            obj.put("title", c.title.take(120))
            obj.put("releaseYear", c.releaseYear)
            obj.put("mediaType", c.mediaType)
            obj.put("genres", c.genres.take(80))
            obj.put("rating", c.rating.toDouble())
            obj.put("posterUrl", c.posterUrl.take(300))
            obj.put("providersLabel", c.providersLabel.take(120))
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseCandidates(json: String): List<MatchCandidateCard> {
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val title = obj.optString("title", "")
                    if (id.isBlank() || title.isBlank()) continue
                    add(
                        MatchCandidateCard(
                            id = id,
                            title = title,
                            releaseYear = obj.optInt("releaseYear", 2024),
                            mediaType = obj.optString("mediaType", "MOVIE"),
                            genres = obj.optString("genres", ""),
                            rating = obj.optDouble("rating", 7.5).toFloat(),
                            posterUrl = obj.optString("posterUrl", ""),
                            providersLabel = obj.optString("providersLabel", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseRoomSnapshot(doc: DocumentSnapshot): MatchRoomState? {
        val code = doc.getString("roomCode") ?: doc.id
        val hostUid = doc.getString("hostUid") ?: return null
        val hostName = doc.getString("hostName") ?: "Host"
        val regionCode = doc.getString("regionCode") ?: "US"
        val providersStr = doc.getString("selectedProviders").orEmpty()
        val selectedProviders = providersStr.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val status = doc.getString("status") ?: "OPEN"
        @Suppress("UNCHECKED_CAST")
        val participantUids = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val candidatesJson = doc.getString("candidatesJson") ?: "[]"
        val candidates = parseCandidates(candidatesJson)

        @Suppress("UNCHECKED_CAST")
        val rawSwipes = doc.get("swipesByUid") as? Map<String, Any?> ?: emptyMap()
        val swipesByUid = rawSwipes.mapValues { (_, v) ->
            when (v) {
                is String -> v.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                is List<*> -> v.mapNotNull { it as? String }.toSet()
                else -> emptySet()
            }
        }

        return MatchRoomState(
            roomCode = code,
            hostUid = hostUid,
            hostName = hostName,
            regionCode = regionCode,
            selectedProviders = selectedProviders,
            status = status,
            participantUids = participantUids,
            candidates = candidates,
            swipesByUid = swipesByUid,
            matchedMediaId = doc.getString("matchedMediaId"),
            matchedTitle = doc.getString("matchedTitle"),
            matchedPosterUrl = doc.getString("matchedPosterUrl"),
            createdAt = doc.getLong("createdAt") ?: 0L,
            lastActivityAt = runCatching {
                doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            }.getOrNull() ?: 0L
        )
    }
}
