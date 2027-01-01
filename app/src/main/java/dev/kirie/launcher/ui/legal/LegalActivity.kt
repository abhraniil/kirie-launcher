package dev.kirie.launcher.ui.legal

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The privacy policy or the open-source licences, read from the app itself so they work offline. */
class LegalActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val licences = intent.getBooleanExtra(EXTRA_LICENCES, false)
        setContent {
            KirieTheme {
                val colors = KirieTheme.colors
                val paragraphs by produceState(emptyList<String>()) {
                    value = withContext(Dispatchers.IO) { paragraphs(this@LegalActivity, licences) }
                }
                SelectionContainer(Modifier.fillMaxSize().background(colors.ground)) {
                    LazyColumn(Modifier.safeDrawingPadding(), contentPadding = PaddingValues(24.dp)) {
                        items(paragraphs) { text ->
                            val title = text.startsWith("#")
                            Text(
                                text.trimStart('#', ' '),
                                style = TextStyle(
                                    fontFamily = Brand,
                                    fontWeight = if (title) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = if (title) 18.sp else 14.sp,
                                    color = colors.ink,
                                ),
                                modifier = Modifier.padding(bottom = 12.dp).then(if (title) Modifier.semantics { heading() } else Modifier),
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_LICENCES = "licences"

        fun open(context: Context, licences: Boolean) = context.startActivity(
            Intent(context, LegalActivity::class.java).putExtra(EXTRA_LICENCES, licences),
        )

        /** The text in blocks, wrapped lines joined again. */
        private fun paragraphs(context: Context, licences: Boolean): List<String> {
            val files = if (!licences) {
                listOf("PRIVACY.md")
            } else {
                val texts = context.assets.list("legal").orEmpty().filter { it.startsWith("Apache") || it.startsWith("OFL") || it.startsWith("MIT") }.sorted()
                listOf("NOTICE.txt") + texts
            }
            return files.flatMap { name ->
                // A checkout with Windows line endings would otherwise leave stray returns inside lines.
                val body = context.assets.open("legal/$name").bufferedReader().use { it.readText() }.replace("\r\n", "\n")
                val heading = if (name.startsWith("Apache") || name.startsWith("OFL")) {
                    listOf("# " + name.removeSuffix(".txt").replace("Apache-RobotoSlab", "Apache License 2.0").removePrefix("OFL-").replace("MIT-SileroVAD", "MIT License (Silero VAD)"))
                } else emptyList()
                heading + body.split(Regex("\\n\\s*\\n")).map { block ->
                    // A list keeps its lines.
                    if (block.trimStart().startsWith("- ")) block.replace("\n  ", " ").trim()
                    else block.lines().joinToString(" ") { it.trim() }.trim()
                }.filter { it.isNotEmpty() }
            }
        }
    }
}
