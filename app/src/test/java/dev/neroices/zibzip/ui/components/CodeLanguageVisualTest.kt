package dev.neroices.zibzip.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Terminal
import dev.neroices.zibzip.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodeLanguageVisualTest {

    @Test
    fun codeLanguageVisualFor_mapsCommonLanguagesAndExactNames() {
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_javascript), codeLanguageVisualFor("app.js")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_typescript), codeLanguageVisualFor("index.ts")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_react), codeLanguageVisualFor("App.tsx")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_css), codeLanguageVisualFor("styles.css")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_rust), codeLanguageVisualFor("main.rs")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_kotlin), codeLanguageVisualFor("MainActivity.kt")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_python), codeLanguageVisualFor("script.py")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_cpp), codeLanguageVisualFor("engine.cpp")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_html), codeLanguageVisualFor("index.html")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_docker), codeLanguageVisualFor("Dockerfile")?.glyph)
        assertEquals(CodeLanguageGlyph.Drawable(R.drawable.ic_lang_git), codeLanguageVisualFor(".gitignore")?.glyph)
        assertEquals(CodeLanguageGlyph.Vector(Icons.Rounded.DataObject), codeLanguageVisualFor("package.json")?.glyph)
        assertEquals(CodeLanguageGlyph.Vector(Icons.Rounded.Terminal), codeLanguageVisualFor("deploy.sh")?.glyph)
        assertNull(codeLanguageVisualFor("photo.jpg"))
    }
}
