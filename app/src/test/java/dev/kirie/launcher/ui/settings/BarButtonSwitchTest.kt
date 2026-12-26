package dev.kirie.launcher.ui.settings

import dev.kirie.launcher.data.HomeBarButton
import dev.kirie.launcher.data.HomeBarExtra
import org.junit.Assert.assertEquals
import org.junit.Test

class BarButtonSwitchTest {
    private val start = listOf(
        HomeBarButton(HomeBarExtra.VOICE, true),
        HomeBarButton(HomeBarExtra.DATE, false),
        HomeBarButton(HomeBarExtra.LENS, true),
        HomeBarButton(HomeBarExtra.DRAWER, false),
    )

    private fun List<HomeBarButton>.shown() = filter { it.on }.map { it.extra }

    @Test
    fun `a button turned on goes after the ones that are on`() {
        val next = start.switched(HomeBarExtra.DRAWER)
        assertEquals(listOf(HomeBarExtra.VOICE, HomeBarExtra.LENS, HomeBarExtra.DRAWER), next.shown())
        assertEquals(start.size, next.size)
    }

    @Test
    fun `off and on again moves a button to the end`() {
        val next = start.switched(HomeBarExtra.VOICE).switched(HomeBarExtra.VOICE)
        assertEquals(listOf(HomeBarExtra.LENS, HomeBarExtra.VOICE), next.shown())
    }
}
