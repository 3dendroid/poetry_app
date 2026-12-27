package app.naizust.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val cache = LruCache<String, ImageBitmap>(40)

/** Portraits are made by tools/library/portraits.py, which names the files the same way. */
private fun load(assets: AssetManager, author: String): ImageBitmap? = try {
    assets.open("portraits/%08x.webp".format(author.hashCode())).use(BitmapFactory::decodeStream)?.asImageBitmap()
} catch (_: IOException) {
    null
}

/** Portrait of a library author, or the initials of anyone else. Decorative: the name is always next to it. */
@Composable
fun Portrait(author: String, modifier: Modifier = Modifier, shape: Shape = RectangleShape) {
    val assets = LocalContext.current.assets
    val image by produceState(cache[author], author) {
        value = cache[author] ?: withContext(Dispatchers.IO) { load(assets, author) }?.also { cache.put(author, it) }
    }
    Box(
        modifier.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        when (val portrait = image) {
            null -> Text(
                author.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            else -> Image(portrait, null, Modifier.matchParentSize(), Alignment.TopCenter, ContentScale.Crop)
        }
    }
}
