package com.climatedata.web

import com.climatedata.web.di.AppContainer
import com.climatedata.web.presentation.homeState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.browser.document
import com.climatedata.web.presentation.HomeState

class HomeStateTest {
    @Test fun rendersExternalTextWithoutInterpretingMarkup() {
        val root = document.createElement("main")
        val title = "<img src=x onerror=alert(1)>"
        renderHome(root, HomeState(title, "Descrizione"))
        assertEquals(title, root.querySelector("h1")?.textContent)
        assertEquals(null, root.querySelector("img"))
        renderHome(root, HomeState("Aggiornato", "Test"))
        assertEquals(1, root.querySelectorAll("h1").length)
    }

    @Test fun mapsDomainToLocalPresentation() {
        val state = homeState(AppContainer().getAppInfo)
        assertEquals("ClimateData", state.title)
        assertTrue(state.description.isNotBlank())
    }
}
