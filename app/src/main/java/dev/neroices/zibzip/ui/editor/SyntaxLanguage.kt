package dev.neroices.zibzip.ui.editor

import androidx.annotation.StringRes
import dev.neroices.zibzip.R
import java.util.Locale

enum class SyntaxLanguage(
    val displayName: String,
    @param:StringRes val labelRes: Int? = null,
) {
    Kotlin("Kotlin"),
    Java("Java"),
    Python("Python"),
    JavaScript("JavaScript"),
    TypeScript("TypeScript"),
    Rust("Rust"),
    C("C"),
    Cpp("C++"),
    Go("Go"),
    Shell("Shell Script", R.string.lang_shell_script),
    Html("HTML"),
    Xml("XML"),
    Css("CSS"),
    Json("JSON"),
    Yaml("YAML"),
    Toml("TOML"),
    Sql("SQL"),
    Markdown("Markdown"),
    Properties("Properties / INI", R.string.lang_properties_ini),
    Lrc("Lyrics (LRC)", R.string.lang_lyrics_lrc),
    Diff("Diff / Patch", R.string.lang_diff_patch),
    PlainText("Plain Text", R.string.lang_plain_text);

    companion object {
        fun detect(fileName: String): SyntaxLanguage {
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val baseName = fileName.substringAfterLast('/').lowercase(Locale.ROOT)

            // Exact filename checks
            when (baseName) {
                "dockerfile" -> return Shell
                "makefile", "gnumakefile" -> return Shell
                "cmakelists.txt" -> return Cpp
                ".gitignore", ".gitattributes", ".gitmodules" -> return Properties
                ".env", ".env.local", ".env.production", ".env.development" -> return Properties
                ".bashrc", ".zshrc", ".profile", ".bash_profile" -> return Shell
            }

            // Extension checks
            return when (ext) {
                "kt", "kts" -> Kotlin
                "java" -> Java
                "py", "pyw" -> Python
                "js", "jsx", "mjs", "cjs" -> JavaScript
                "ts", "tsx" -> TypeScript
                "rs" -> Rust
                "c", "h" -> C
                "cpp", "cc", "cxx", "hpp", "hh", "hxx" -> Cpp
                "go" -> Go
                "sh", "bash", "zsh", "fish" -> Shell
                "html", "htm", "xhtml" -> Html
                "xml", "svg", "plist", "xsd", "xsl", "rss", "atom" -> Xml
                "css", "scss", "sass", "less" -> Css
                "json" -> Json
                "yml", "yaml" -> Yaml
                "toml" -> Toml
                "sql" -> Sql
                "md", "markdown" -> Markdown
                "ini", "conf", "cfg", "properties", "gradle" -> Properties
                "lrc" -> Lrc
                "diff", "patch" -> Diff
                else -> PlainText
            }
        }
    }
}
