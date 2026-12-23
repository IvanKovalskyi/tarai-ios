package com.ivankovalskyi.tarai.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.domain.Card
import com.ivankovalskyi.tarai.domain.DrawnCard

/** Card scans from the app's assets. Recently shown ones stay decoded. */
class CardImages(private val assets: AssetManager) {
    private val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    /** Safe to call from any thread; the reading screen warms its cards up while they are shuffled. */
    fun load(name: String): ImageBitmap = cache.get(name) ?: run {
        val bitmap = assets.open("cards/$name.jpg").use { BitmapFactory.decodeStream(it) }
        bitmap.setHasMipMap(true) // small cards would look grainy without it
        bitmap.asImageBitmap().also { cache.put(name, it) }
    }

    companion object {
        const val BACK = "card-back"
    }
}

/** One side of a card: an image clipped to the card shape with a thin gold edge. Decorative for TalkBack. */
@Composable
fun CardFace(imageName: String, modifier: Modifier = Modifier, isReversed: Boolean = false) {
    val images = LocalContainer.current.images
    val image = remember(imageName) { images.load(imageName) }
    Image(
        bitmap = image,
        contentDescription = null,
        modifier = modifier
            .aspectRatio(Theme.CARD_ASPECT_RATIO)
            .shadow(6.dp, Theme.cardShape)
            .clip(Theme.cardShape)
            .rotate(if (isReversed) 180f else 0f)
            .border(1.dp, Theme.gold.copy(alpha = 0.5f), Theme.cardShape),
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.Medium,
    )
}

/** A tarot card that can lie face down and flip over in 3D. A reversed card shows its face upside down. */
@Composable
fun CardView(card: Card, isReversed: Boolean, isFaceUp: Boolean, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(
        if (isFaceUp) 180f else 0f, spring(dampingRatio = 0.8f, stiffness = 110f), label = "flip",
    )
    Box(
        modifier
            .aspectRatio(Theme.CARD_ASPECT_RATIO)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            },
    ) {
        if (rotation < 90f) {
            CardFace(CardImages.BACK, Modifier.fillMaxSize())
        } else {
            // Pre-rotated so the face reads correctly once the whole card has turned 180°.
            CardFace(card.id, Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }, isReversed)
        }
    }
}

/** What TalkBack reads for a card, with its place in the spread so face-down cards can be told apart. */
@Composable
fun cardDescription(card: Card, drawn: DrawnCard, isFaceUp: Boolean, positionTitle: String? = null): String {
    val text = if (isFaceUp) cardTitle(card, drawn) else stringResource(R.string.face_down_card)
    return if (positionTitle == null) text else "$positionTitle, $text"
}

/** "The Fool" or "The Fool, reversed". */
@Composable
fun cardTitle(card: Card, drawn: DrawnCard): String {
    val name = card.name.value(LocalAppLanguage.current)
    return if (drawn.isReversed) stringResource(R.string.card_reversed, name) else name
}
