package dev.neroices.zibzip.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Difference
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import dev.neroices.zibzip.R
import java.util.Locale

@Immutable
sealed interface CodeLanguageGlyph {
    data class Drawable(@param:DrawableRes val resId: Int) : CodeLanguageGlyph
    data class Vector(val imageVector: ImageVector) : CodeLanguageGlyph
}

@Immutable
data class CodeLanguageVisual(
    val glyph: CodeLanguageGlyph,
    val lightContainer: Color,
    val lightContent: Color,
    val darkContainer: Color,
    val darkContent: Color,
) {
    fun container(isDark: Boolean): Color = if (isDark) darkContainer else lightContainer
    fun content(isDark: Boolean): Color = if (isDark) darkContent else lightContent
}

private val ToneAmber = Pair(Color(0xFFFEF3C7) to Color(0xFF78350F), Color(0xFF3B2908) to Color(0xFFFCD34D))
private val ToneBlue = Pair(Color(0xFFDBEAFE) to Color(0xFF1E3A8A), Color(0xFF172554) to Color(0xFF93C5FD))
private val ToneCyan = Pair(Color(0xFFCFFAFE) to Color(0xFF155E75), Color(0xFF0E2F3A) to Color(0xFF67E8F9))
private val ToneRust = Pair(Color(0xFFFFEDD5) to Color(0xFF9A3412), Color(0xFF3D1D0D) to Color(0xFFFDBA74))
private val ToneViolet = Pair(Color(0xFFEDE9FE) to Color(0xFF4C1D95), Color(0xFF291847) to Color(0xFFC4B5FD))
private val ToneEmerald = Pair(Color(0xFFD1FAE5) to Color(0xFF065F46), Color(0xFF0D2F24) to Color(0xFF6EE7B7))
private val ToneRose = Pair(Color(0xFFFFE4E6) to Color(0xFF881337), Color(0xFF3B121E) to Color(0xFFFDA4AF))
private val ToneSlate = Pair(Color(0xFFE2E8F0) to Color(0xFF1E293B), Color(0xFF1E2430) to Color(0xFFCBD5E1))

private fun visual(
    @DrawableRes resId: Int,
    tone: Pair<Pair<Color, Color>, Pair<Color, Color>>,
): CodeLanguageVisual = CodeLanguageVisual(
    glyph = CodeLanguageGlyph.Drawable(resId),
    lightContainer = tone.first.first,
    lightContent = tone.first.second,
    darkContainer = tone.second.first,
    darkContent = tone.second.second,
)

private fun visual(
    icon: ImageVector,
    tone: Pair<Pair<Color, Color>, Pair<Color, Color>>,
): CodeLanguageVisual = CodeLanguageVisual(
    glyph = CodeLanguageGlyph.Vector(icon),
    lightContainer = tone.first.first,
    lightContent = tone.first.second,
    darkContainer = tone.second.first,
    darkContent = tone.second.second,
)

fun codeLanguageVisualFor(fileName: String): CodeLanguageVisual? {
    val base = fileName.substringAfterLast('/').lowercase(Locale.ROOT)
    when (base) {
        "dockerfile" -> return visual(R.drawable.ic_lang_docker, ToneBlue)
        "makefile", "gnumakefile" -> return visual(Icons.Rounded.Build, ToneSlate)
        "cmakelists.txt" -> return visual(R.drawable.ic_lang_cmake, ToneBlue)
        ".gitignore", ".gitattributes", ".gitmodules" -> return visual(R.drawable.ic_lang_git, ToneRust)
        ".bashrc", ".zshrc", ".profile", ".bash_profile" -> return visual(Icons.Rounded.Terminal, ToneEmerald)
    }
    val ext = base.substringAfterLast('.', "")
    return when (ext) {
        "js", "mjs", "cjs" -> visual(R.drawable.ic_lang_javascript, ToneAmber)
        "jsx" -> visual(R.drawable.ic_lang_react, ToneCyan)
        "ts" -> visual(R.drawable.ic_lang_typescript, ToneBlue)
        "tsx" -> visual(R.drawable.ic_lang_react, ToneBlue)
        "css" -> visual(R.drawable.ic_lang_css, ToneCyan)
        "scss", "sass", "less" -> visual(R.drawable.ic_lang_sass, ToneRose)
        "html", "htm", "xhtml" -> visual(R.drawable.ic_lang_html, ToneRust)
        "rs" -> visual(R.drawable.ic_lang_rust, ToneRust)
        "kt", "kts" -> visual(R.drawable.ic_lang_kotlin, ToneViolet)
        "java" -> visual(Icons.Rounded.LocalCafe, ToneRose)
        "py", "pyw" -> visual(R.drawable.ic_lang_python, ToneEmerald)
        "c", "h" -> visual(R.drawable.ic_lang_c, ToneBlue)
        "cpp", "cc", "cxx", "hpp", "hh", "hxx" -> visual(R.drawable.ic_lang_cpp, ToneBlue)
        "go" -> visual(R.drawable.ic_lang_go, ToneCyan)
        "sh", "bash", "zsh", "fish" -> visual(Icons.Rounded.Terminal, ToneEmerald)
        "json" -> visual(Icons.Rounded.DataObject, ToneSlate)
        "xml", "svg", "xsd", "xsl" -> visual(Icons.Rounded.Code, ToneRust)
        "yml", "yaml" -> visual(R.drawable.ic_lang_yaml, ToneViolet)
        "toml" -> visual(R.drawable.ic_lang_toml, ToneAmber)
        "gradle" -> visual(R.drawable.ic_lang_gradle, ToneEmerald)
        "sql" -> visual(Icons.Rounded.Storage, ToneCyan)
        "md", "markdown" -> visual(R.drawable.ic_lang_markdown, ToneSlate)
        "php" -> visual(R.drawable.ic_lang_php, ToneViolet)
        "rb" -> visual(R.drawable.ic_lang_ruby, ToneRose)
        "dart" -> visual(R.drawable.ic_lang_dart, ToneCyan)
        "swift" -> visual(R.drawable.ic_lang_swift, ToneRust)
        "zig" -> visual(R.drawable.ic_lang_zig, ToneAmber)
        "lua" -> visual(R.drawable.ic_lang_lua, ToneBlue)
        "proto" -> visual(Icons.Rounded.Schema, ToneSlate)
        "graphql", "gql" -> visual(R.drawable.ic_lang_graphql, ToneRose)
        "diff", "patch" -> visual(Icons.Rounded.Difference, ToneSlate)
        else -> null
    }
}

@Composable
fun CodeLanguageIcon(
    visual: CodeLanguageVisual,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tint = visual.content(isDark)
    when (val glyph = visual.glyph) {
        is CodeLanguageGlyph.Drawable -> Icon(
            painter = painterResource(glyph.resId),
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(iconSize),
        )
        is CodeLanguageGlyph.Vector -> Icon(
            imageVector = glyph.imageVector,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(iconSize),
        )
    }
}
