package dev.kirie.launcher.data

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderNamesTest {
    private val none = -1

    @Test
    fun sameCategoryNamesFolder() {
        assertEquals(
            "Games",
            FolderNames.suggest(listOf("com.a.chess" to ApplicationInfo.CATEGORY_GAME, "com.b.sudoku" to ApplicationInfo.CATEGORY_GAME)),
        )
    }

    @Test
    fun packageWordsWhenNoCategory() {
        assertEquals("Chat", FolderNames.suggest(listOf("com.whatsapp" to none, "org.telegram.messenger" to none)))
        assertEquals("Photos", FolderNames.suggest(listOf("com.adobe.photoshop.express" to none, "com.niksoftware.snapseed" to none)))
    }

    @Test
    fun categoryWinsOverWords() {
        // A music player that says it's an audio app, and one known only by its package.
        assertEquals("Music", FolderNames.suggest(listOf("com.x.player" to ApplicationInfo.CATEGORY_AUDIO, "com.spotify.music" to none)))
    }

    @Test
    fun sameMakerWhenKindsDiffer() {
        assertEquals(
            "Google",
            FolderNames.suggest(listOf("com.google.android.apps.maps" to none, "com.google.android.gm" to none, "com.google.android.youtube" to none)),
        )
        assertEquals("Samsung", FolderNames.suggest(listOf("com.sec.android.app.camera" to none, "com.samsung.android.calendar" to none)))
    }

    @Test
    fun mixedFolderStaysUnnamed() {
        assertNull(FolderNames.suggest(listOf("com.whatsapp" to none, "com.spotify.music" to none)))
        assertNull(FolderNames.suggest(listOf("com.unknown.one" to none, "com.unknown.two" to none)))
    }
}
