package dev.kirie.launcher.data

import android.content.Context
import android.content.SharedPreferences

/** The text of Note widgets, by widget id. */
object NoteStore {
    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("kirie_notes", Context.MODE_PRIVATE)

    fun get(context: Context, id: String): String = prefs(context).getString(id, "").orEmpty()

    fun set(context: Context, id: String, text: String) = prefs(context).edit().putString(id, text).apply()

    fun remove(context: Context, ids: Collection<String>) =
        prefs(context).edit().apply { ids.forEach(::remove) }.apply()

    /** The notes of the widgets in [ids] that have any text, for a backup. */
    fun export(context: Context, ids: Collection<String>): Map<String, String> =
        ids.associateWith { get(context, it) }.filterValues { it.isNotEmpty() }

    fun import(context: Context, notes: Map<String, String>, replaceIds: Set<String> = emptySet()) {
        if (notes.isEmpty() && replaceIds.isEmpty()) return
        val written = prefs(context).edit().apply {
            replaceIds.forEach(::remove)
            notes.forEach { (id, text) -> putString(id, text) }
        }.commit()
        if (!written) throw java.io.IOException("Couldn't save restored widget data")
    }
}
