package com.ivankovalskyi.tarai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.app.AppContainer
import com.ivankovalskyi.tarai.app.container
import com.ivankovalskyi.tarai.domain.AppLanguage
import com.ivankovalskyi.tarai.domain.SeededRandom

/** Dark, starry, gold-on-navy look shared by every screen. Same colours and sizes as on iOS. */
object Theme {
    val night = Color(0.06f, 0.07f, 0.14f)
    val midnight = Color(0.10f, 0.11f, 0.22f)
    val gold = Color(0.85f, 0.73f, 0.43f)
    val paleGold = Color(0.95f, 0.88f, 0.70f)
    val text = Color(0.94f, 0.93f, 0.97f)
    val secondaryText = Color(0.70f, 0.70f, 0.80f)
    val surface = Color.White.copy(alpha = 0.06f)
    val danger = Color(1f, 0.42f, 0.40f)

    const val CARD_ASPECT_RATIO = 7f / 12f
    val cardShape = RoundedCornerShape(10.dp)
    val panelShape = RoundedCornerShape(16.dp)
    val rowShape = RoundedCornerShape(14.dp)

    /**
     * Space under the main button on Home and New reading. Shared, so the button doesn't jump
     * between the two screens (Ivan, 19.12). The free-reading note fits into it.
     */
    val spaceUnderMainButton = 44.dp

    fun title(size: Int = 30) = TextStyle(
        fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = (size * 1.25).sp,
    )

    val headline = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 23.sp)
    val reading = TextStyle(fontSize = 17.sp, lineHeight = 26.sp)
    val bodyStrong = body.copy(fontWeight = FontWeight.SemiBold)
    val subheadline = TextStyle(fontSize = 15.sp, lineHeight = 20.sp)
    val footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    val captionStrong = caption.copy(fontWeight = FontWeight.SemiBold)
    val caption2 = TextStyle(fontSize = 11.sp, lineHeight = 13.sp)
}

/** The language card texts are shown in; always the language the UI strings resolved to. */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.EN }

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("No AppContainer") }

@Composable
fun TaroshiTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Theme.gold,
        onPrimary = Theme.night,
        secondary = Theme.gold,
        background = Theme.night,
        onBackground = Theme.text,
        surface = Theme.night,
        onSurface = Theme.text,
        onSurfaceVariant = Theme.secondaryText,
        error = Theme.danger,
    )
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(
            LocalAppLanguage provides AppLanguage.from(stringResource(R.string.language_code)),
            LocalContainer provides LocalContext.current.container,
            content = content,
        )
    }
}

/** Deep gradient with a still field of stars, always the same ones. */
@Composable
fun StarfieldBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val stars = remember {
        val random = SeededRandom(42)
        List(140) {
            Star(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radius = random.nextDouble(0.4, 1.4).toFloat(),
                alpha = random.nextDouble(0.25, 0.9).toFloat(),
            )
        }
    }
    Box(modifier.background(Brush.verticalGradient(listOf(Theme.midnight, Theme.night)))) {
        Canvas(Modifier.matchParentSize()) {
            for (star in stars) {
                drawCircle(Theme.paleGold, star.radius.dp.toPx(), Offset(star.x * size.width, star.y * size.height), star.alpha)
            }
        }
        content()
    }
}

private class Star(val x: Float, val y: Float, val radius: Float, val alpha: Float)

/** A starry background that fills the screen. */
@Composable
fun StarryScreen(content: @Composable BoxScope.() -> Unit) = StarfieldBackground(Modifier.fillMaxSize(), content)

/** Rounded translucent panel used for text blocks. */
fun Modifier.panel(): Modifier = this
    .fillMaxWidth()
    .background(Theme.surface, Theme.panelShape)
    .border(1.dp, Theme.gold.copy(alpha = 0.15f), Theme.panelShape)
    .padding(16.dp)
