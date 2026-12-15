package dev.kirie.launcher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconDiskCacheTest {
    private fun sig(
        key: String = "pkg/.Main#0",
        apk: String = "/data/app/~~abc/pkg-1/base.apk",
        modified: Long = 1000L,
        shape: String = "CIRCLE",
        pack: String = "/",
        themed: Boolean = false,
        dark: Boolean = false,
        override: String = "",
        mask: String = "M50,0 C10,0 0,10 0,50",
    ) = IconDiskCache.signature(key, apk, modified, 220, shape, pack, 0L, themed, dark, override, mask)

    @Test
    fun sameInputsSameFile() {
        assertEquals(IconDiskCache.nameOf(sig()), IconDiskCache.nameOf(sig()))
        assertTrue(IconDiskCache.nameOf(sig()).matches(Regex("[0-9a-f]{40}\\.png")))
    }

    @Test
    fun anythingThatChangesTheLookChangesTheFile() {
        val base = IconDiskCache.nameOf(sig())
        listOf(
            sig(apk = "/data/app/~~xyz/pkg-2/base.apk"), // app updated
            sig(modified = 2000L),
            sig(shape = "SQUIRCLE"),
            sig(pack = "/com.pack"),
            sig(themed = true),
            sig(dark = true),
            sig(override = "com.pack/icon_x"),
            sig(mask = "M0,0 L100,0 L100,100 L0,100 Z"),
            sig(key = "pkg/.Main#10"), // work profile
        ).forEach { assertNotEquals(base, IconDiskCache.nameOf(it)) }
    }
}
