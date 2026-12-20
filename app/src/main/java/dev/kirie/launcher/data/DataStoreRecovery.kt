package dev.kirie.launcher.data

import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences

/**
 * A damaged store file (a cut-off write or restore) would throw on every read, so Kirie
 * crashed at each start and Android dropped it as the home app. Starting that store afresh
 * keeps the launcher usable; the other stores are untouched.
 */
internal fun resetWhenCorrupt(): ReplaceFileCorruptionHandler<Preferences> =
    ReplaceFileCorruptionHandler { e ->
        Log.w("Kirie", "A settings file was damaged and has been reset", e)
        emptyPreferences()
    }
