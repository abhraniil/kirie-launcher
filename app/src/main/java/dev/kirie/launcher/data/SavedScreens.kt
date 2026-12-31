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

    fun list(context: Context): List<Screen> = runCatching {
        val all = JSONArray(String(file(context).readFully()))
        List(all.length()) { i -> all.getJSONObject(i).let { Screen(it.getLong("id"), it.getString("layout")) } }
    }.getOrDefault(emptyList())

    /** Adds [layout], saved at [now]; the oldest goes once there are more than [MOST]. */
    fun add(context: Context, layout: HomeLayout, now: Long = System.currentTimeMillis()) =
        write(context, (list(context) + Screen(now, LayoutCodec.encode(layout))).takeLast(MOST))

    fun remove(context: Context, id: Long) = write(context, list(context).filter { it.id != id })

    private fun write(context: Context, screens: List<Screen>) {
        val json = JSONArray(screens.map { JSONObject().put("id", it.id).put("layout", it.layout) })
        val target = file(context)
        val out = target.startWrite()
        try {
            out.write(json.toString().toByteArray())
            target.finishWrite(out)
        } catch (e: Exception) {
            target.failWrite(out)
        }
    }
}
