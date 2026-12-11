package com.climatedata.web

import com.climatedata.web.di.AppContainer
import com.climatedata.web.presentation.homeState
import com.climatedata.web.presentation.HomeState
import kotlinx.browser.document
import org.w3c.dom.Element

fun main() {
    val state = homeState(AppContainer().getAppInfo)
    val root = document.getElementById("app") ?: error("Missing #app element")
    renderHome(root, state)
}

fun renderHome(root: Element, state: HomeState) {
    root.textContent = ""
    val title = document.createElement("h1").apply { textContent = state.title }
    val description = document.createElement("p").apply { textContent = state.description }
    root.appendChild(title)
    root.appendChild(description)
    // Nessuna subscription o coroutine: il contenuto è interamente locale e immutabile.
}
