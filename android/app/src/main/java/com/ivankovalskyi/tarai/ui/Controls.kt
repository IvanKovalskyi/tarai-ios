package com.ivankovalskyi.tarai.ui

import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import kotlinx.coroutines.delay

/** True when the user turned system animations off. */
@Composable
fun reduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** The tap felt when a card turns over. */
fun View.flipHaptic() {
    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
}

/**
 * Clickable that shrinks and darkens while pressed, with a spring and a light tap. With system
 * animations off it only darkens. A quick tap is held for a moment so the effect stays visible.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    /** Off where the action already has its own haptic, like turning a card over. */
    haptic: Boolean = true,
    role: Role = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val view = LocalView.current
    val still = reduceMotion()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) {
            shown = true
            if (haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        } else if (shown) {
            delay(140)
            shown = false
        }
    }
    val amount by animateFloatAsState(
        if (shown) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "press",
    )
    graphicsLayer {
        val scale = if (still) 1f else 1f - 0.06f * amount
        scaleX = scale
        scaleY = scale
        // The shade below must only darken what is drawn, not the background behind it.
        compositingStrategy = if (amount > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
        .drawWithContent {
            drawContent()
            if (amount > 0f) drawRect(Color.Black.copy(alpha = 0.16f * amount.coerceAtMost(1f)), blendMode = BlendMode.SrcAtop)
        }
        .clickable(interactions, indication = null, enabled = enabled, onClickLabel = onClickLabel, role = role, onClick = onClick)
}

/** The main gold call-to-action button. */
@Composable
fun GoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit = {
        Text(text, style = Theme.headline, color = Theme.night, textAlign = TextAlign.Center)
    },
) {
    Box(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .pressable(enabled = enabled, onClick = onClick)
            .background(Brush.verticalGradient(listOf(Theme.paleGold, Theme.gold)), RoundedCornerShape(50))
            .heightIn(min = 54.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** A quiet outlined secondary button. */
@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .border(1.dp, Theme.gold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Theme.subheadline, fontWeight = FontWeight.Medium, color = Theme.gold)
    }
}

/** A small text-only button with a comfortable touch area. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Theme.gold) {
    Box(
        modifier.pressable(onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Theme.footnote, fontWeight = FontWeight.SemiBold, color = color, textAlign = TextAlign.Center)
    }
}

/** A round icon button, as in the top bar. */
@Composable
fun RoundIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit, tint: Color = Theme.gold) {
    Box(
        Modifier
            .size(48.dp)
            .pressable(onClick = onClick)
            .padding(2.dp)
            .background(Color.White.copy(alpha = 0.08f), CircleShape)
            .border(1.dp, Theme.gold.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, Modifier.size(22.dp), tint)
    }
}

/** Title in the middle, a button at each end. */
@Composable
fun TopBar(title: String = "", start: @Composable () -> Unit, end: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp)) { start() }
        Text(
            title,
            Modifier.weight(1f).semantics { if (title.isNotEmpty()) heading() },
            style = Theme.headline,
            color = Theme.text,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.size(48.dp)) { end() }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) =
    RoundIconButton(R.drawable.ic_back, stringResource(R.string.back), onBack, tint = Theme.text)

/** An icon with a headline, used above the AI text. */
@Composable
fun RowScope.IconHeadline(@DrawableRes icon: Int, text: String) {
    Icon(painterResource(icon), null, Modifier.size(22.dp), Theme.paleGold)
    Text(text, style = Theme.headline, color = Theme.paleGold)
}

/** Icon, title and text in the middle of an empty screen. */
@Composable
fun EmptyMessage(@DrawableRes icon: Int, title: String, text: String?, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), null, Modifier.size(52.dp), Theme.secondaryText)
        Text(title, style = Theme.title(22), color = Theme.text, textAlign = TextAlign.Center)
        if (text != null) Text(text, style = Theme.subheadline, color = Theme.secondaryText, textAlign = TextAlign.Center)
    }
}
