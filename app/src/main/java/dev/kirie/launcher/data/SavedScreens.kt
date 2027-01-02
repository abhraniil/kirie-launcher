package dev.kirie.launcher.data

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Home screens put aside to go back to (Ultimate). Kept in one file, which Android backs up. */
object SavedScreens {
    const val MOST = 8

    data class Screen(val id: Long, val layout: String)

    private fun file(context: Context) = AtomicFile(File(context.filesDir, "saved_screens.json"))

    fun list(context: Context): List<Screen> = runCatching { read(context) }.getOrDefault(emptyList())

    // Cleanup uses the strict reader. If a saved screen cannot be read, keep its assets.
    internal fun read(context: Context): List<Screen> {
        val bytes = try {
            file(context).readFully()
        } catch (_: java.io.FileNotFoundException) {
            return emptyList()
        }
        val all = JSONArray(String(bytes))
        return List(all.length()) { i -> all.getJSONObject(i).let { Screen(it.getLong("id"), it.getString("layout")) } }
    }

    /** Adds [layout], saved at [now]. False, with nothing changed, when [MOST] are kept already. */
    @Synchronized
    fun add(context: Context, layout: HomeLayout, now: Long = System.currentTimeMillis()): Boolean {
        val kept = read(context)
        if (kept.size >= MOST) return false
        write(context, kept + Screen(now, LayoutCodec.encode(layout)))
        return true
    }

    @Synchronized
    fun remove(context: Context, id: Long) = write(context, read(context).filter { it.id != id })

    private fun write(context: Context, screens: List<Screen>) {
        val json = JSONArray(screens.map { JSONObject().put("id", it.id).put("layout", it.layout) })
        val target = file(context)
        val out = target.startWrite()
        try {
            out.write(json.toString().toByteArray())
            target.finishWrite(out)
        } catch (e: Exception) {
            target.failWrite(out)
            throw e
        }
    }
}
