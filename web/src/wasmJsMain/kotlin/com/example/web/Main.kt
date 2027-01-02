package com.example.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.ktor.client.HttpClient
import kotlinx.browser.document
import kotlinx.browser.window

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // Same address as the page, so the proxy needs to allow no other site.
    val model = WebModel(WebTmdbApi("${window.location.origin}/tmdb", HttpClient()), BrowserStore)
    model.show(window.location.hash)
    window.addEventListener("hashchange") { model.show(window.location.hash) }
    ComposeViewport(document.getElementById("app")!!) { WebApp(model) }
}
