package com.ivankovalskyi.tarai.feature.legal

import android.content.res.AssetManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.domain.AppLanguage
import com.ivankovalskyi.tarai.ui.BackButton
import com.ivankovalskyi.tarai.ui.LocalAppLanguage
import com.ivankovalskyi.tarai.ui.StarryScreen
import com.ivankovalskyi.tarai.ui.Theme
import com.ivankovalskyi.tarai.ui.TopBar

/**
 * The privacy policy and terms of use, bundled with the app so they open offline. Own copies in
 * `assets/legal`, because the store and payment details differ from the iOS ones.
 */
enum class LegalDocument(@StringRes val title: Int, private val file: String) {
    PRIVACY(R.string.privacy_policy, "privacy"),
    TERMS(R.string.terms_of_use, "terms");

    fun text(assets: AssetManager, language: AppLanguage): String =
        assets.open("legal/$file.${language.code}.md").bufferedReader().use { it.readText() }
}

@Composable
fun LegalScreen(document: LegalDocument, onBack: () -> Unit) {
    StarryScreen {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(document.title), start = { BackButton(onBack) })
            LegalText(document, Modifier.weight(1f))
        }
    }
}

@Composable
fun LegalText(document: LegalDocument, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val language = LocalAppLanguage.current
    val blocks = remember(document, language) { legalBlocks(document.text(assets, language)) }
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        for (block in blocks) {
            when (block) {
                is LegalBlock.Heading -> Text(
                    block.text, Modifier.padding(top = 6.dp).semantics { heading() },
                    style = Theme.headline, color = Theme.paleGold,
                )
                is LegalBlock.Paragraph -> Text(inlineMarkdown(block.text), style = Theme.body, color = Theme.text)
            }
        }
    }
}

sealed interface LegalBlock {
    data class Heading(val text: String) : LegalBlock
    data class Paragraph(val text: String) : LegalBlock
}

/**
 * Splits the small Markdown subset the documents use: `##` headings and paragraphs. The `#` title
 * is left out, the top bar already shows it.
 */
fun legalBlocks(markdown: String): List<LegalBlock> =
    markdown.split(Regex("\\n\\s*\\n")).map { it.trim() }.mapNotNull { block ->
        when {
            block.isEmpty() || block.startsWith("# ") -> null
            block.startsWith("## ") -> LegalBlock.Heading(block.removePrefix("## "))
            else -> LegalBlock.Paragraph(block.lines().joinToString(" ") { it.trim() })
        }
    }

private val inlinePattern = Regex("""\[([^]]+)]\(([^)]+)\)|_([^_]+)_""")

/** Links and italics inside one paragraph. */
fun inlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var end = 0
    for (match in inlinePattern.findAll(text)) {
        append(text.substring(end, match.range.first))
        val (label, url, italic) = match.destructured
        if (url.isNotEmpty()) {
            val style = SpanStyle(color = Theme.gold, textDecoration = TextDecoration.Underline)
            withLink(LinkAnnotation.Url(url, TextLinkStyles(style))) { append(label) }
        } else {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italic) }
        }
        end = match.range.last + 1
    }
    append(text.substring(end))
}
