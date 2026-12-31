package dev.kirie.launcher.media

import android.app.Application
import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class LastTracksTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val art = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)

    @Test fun theSongAndItsCoverOutlastTheApp() {
        LastTracks.save(context, LastTracks.see("music.app", "Song", "Singer", art))
        LastTracks.forget()
        val back = LastTracks.load(context)!!
        assertEquals("music.app", back.packageName)
        assertEquals("Song", back.title)
        assertEquals("Singer", back.artist)
        assertEquals(384, back.art!!.width)
    }

    @Test fun aSongKeepsItsCoverWhenThePlayerDropsIt() {
        LastTracks.see("music.app", "Song", "Singer", art)
        assertSame(art, LastTracks.see("music.app", "Song", "Singer", null).art)
    }

    @Test fun anotherSongDoesNotInheritTheCover() {
        LastTracks.see("music.app", "Song", "Singer", art)
        val next = LastTracks.see("music.app", "Next song", "Singer", null)
        assertNull(next.art)
        LastTracks.save(context, next)
        LastTracks.forget()
        assertNotNull(LastTracks.load(context))
        assertNull(LastTracks.current!!.art)
    }
}
