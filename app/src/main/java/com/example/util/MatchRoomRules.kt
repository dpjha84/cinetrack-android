package com.example.util

import com.example.data.model.MatchCandidateCard
import com.example.data.model.MatchRoomState
import java.net.URLDecoder

/** Pure Swipe Match rules, kept apart from Firestore so they can be unit tested. */
object MatchRoomRules {

    /** A room nobody has touched for this long is over. Firestore rules enforce the same limit. */
    const val ROOM_IDLE_EXPIRY_MS = 24L * 60 * 60 * 1000

    /** Abandoned rooms are deleted by a Firestore TTL policy on `expireAt` after this long. */
    const val ROOM_DELETE_AFTER_MS = 7L * 24 * 60 * 60 * 1000

    /** Referrer source that marks a Play Store install from a room invite. */
    const val INVITE_SOURCE = "match_room"

    /** An invite read from the install referrer is used only if the install began this recently. */
    const val INVITE_MAX_AGE_MS = ROOM_IDLE_EXPIRY_MS

    private val EXACT_CODE = Regex("^[A-Z0-9]{6}$")
    private val LABELLED_CODE = Regex("CODE\\W{0,3}([A-Z0-9]{6})(?![A-Z0-9])")
    // Generated codes never use I, O, 0 or 1, which keeps ordinary words out.
    private val BARE_CODE = Regex("(?<![A-Z0-9])([A-HJ-NP-Z2-9]{6})(?![A-Z0-9])")

    data class LikeTally(val card: MatchCandidateCard, val likes: Int)

    /** Finds a room code in what the user typed or pasted, such as a whole invite message. */
    fun extractRoomCode(raw: String): String? {
        val text = raw.trim().uppercase()
        if (EXACT_CODE.matches(text)) return text
        LABELLED_CODE.find(text)?.let { return it.groupValues[1] }
        return BARE_CODE.find(text)?.groupValues?.get(1)
    }

    /** The room code in a Play install referrer such as `utm_source=match_room&utm_content=AB23CD`. */
    fun inviteCodeFromReferrer(referrer: String?): String? {
        if (referrer.isNullOrBlank()) return null
        val params = referrerParams(referrer)
        if (params["utm_source"] != INVITE_SOURCE) return null
        return params["utm_content"]?.uppercase()?.takeIf { EXACT_CODE.matches(it) }
    }

    /** The decoded key/value pairs of a Play install referrer string. */
    fun referrerParams(referrer: String?): Map<String, String> {
        if (referrer.isNullOrBlank()) return emptyMap()
        return referrer.split('&').mapNotNull { part ->
            val key = part.substringBefore('=', "").trim()
            if (key.isEmpty()) return@mapNotNull null
            val value = runCatching { URLDecoder.decode(part.substringAfter('='), "UTF-8") }.getOrNull()
                ?: return@mapNotNull null
            key to value.trim()
        }.toMap()
    }

    fun isExpired(room: MatchRoomState, nowMs: Long): Boolean {
        val lastActivity = maxOf(room.createdAt, room.lastActivityAt)
        return lastActivity > 0 && nowMs - lastActivity > ROOM_IDLE_EXPIRY_MS
    }

    /**
     * Titles in the deck that people in the room liked, most likes first and then in deck order.
     * Shown when the deck runs out without a match.
     */
    fun mostLiked(room: MatchRoomState, limit: Int = 3): List<LikeTally> {
        val counts = HashMap<String, Int>()
        room.participantUids.forEach { uid ->
            room.swipesByUid[uid].orEmpty().forEach { id -> counts[id] = (counts[id] ?: 0) + 1 }
        }
        return room.candidates
            .mapIndexedNotNull { index, card -> counts[card.id]?.let { Triple(card, it, index) } }
            .sortedWith(compareByDescending<Triple<MatchCandidateCard, Int, Int>> { it.second }.thenBy { it.third })
            .take(limit)
            .map { LikeTally(it.first, it.second) }
    }
}
