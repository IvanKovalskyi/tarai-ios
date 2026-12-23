package com.ivankovalskyi.tarai.feature.onboarding

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.ui.CardFace
import com.ivankovalskyi.tarai.ui.CardImages
import com.ivankovalskyi.tarai.ui.GoldButton
import com.ivankovalskyi.tarai.ui.ReminderToggle
import com.ivankovalskyi.tarai.ui.StarryScreen
import com.ivankovalskyi.tarai.ui.Theme
import kotlinx.coroutines.launch

private const val PAGES = 3

/**
 * Three short screens: what the app is, the disclaimer, and the optional morning reminder. Ends by
 * going straight into the free first reading.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == PAGES - 1
    StarryScreen {
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> Page(R.string.onboarding_welcome_title, R.string.onboarding_welcome_text) {
                        CardFace(CardImages.BACK, Modifier.height(220.dp))
                    }
                    1 -> Page(R.string.onboarding_disclaimer_title, R.string.onboarding_disclaimer_text) {
                        PageIcon(R.drawable.ic_sparkles)
                    }
                    else -> Page(
                        R.string.onboarding_daily_title, R.string.onboarding_daily_text,
                        footer = { ReminderToggle(Modifier.padding(horizontal = 40.dp)) },
                    ) { PageIcon(R.drawable.ic_sunrise) }
                }
            }
            Row(Modifier.padding(vertical = 20.dp), Arrangement.spacedBy(8.dp)) {
                repeat(PAGES) { page ->
                    val color = if (page == pager.currentPage) Theme.text else Color.White.copy(alpha = 0.3f)
                    Box(Modifier.size(7.dp).background(color, CircleShape))
                }
            }
            GoldButton(
                stringResource(if (isLast) R.string.make_first_reading else R.string.continue_button),
                onClick = {
                    if (isLast) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                Modifier.padding(start = 32.dp, end = 32.dp, bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun PageIcon(@DrawableRes icon: Int) {
    Box(Modifier.height(120.dp), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(76.dp), Theme.gold)
    }
}

/** Centred when it fits, scrollable when it doesn't (large text). */
@Composable
private fun Page(title: Int, text: Int, footer: @Composable () -> Unit = {}, picture: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            picture()
            Text(
                stringResource(title), Modifier.padding(horizontal = 24.dp).semantics { heading() },
                style = Theme.title(), color = Theme.paleGold, textAlign = TextAlign.Center,
            )
            Text(
                stringResource(text), Modifier.padding(horizontal = 32.dp),
                style = Theme.body, color = Theme.secondaryText, textAlign = TextAlign.Center,
            )
            footer()
        }
    }
}
