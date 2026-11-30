package ch.elodin.realmquill.chat.framework.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ch.elodin.realmquill.chat.R

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 6f

private sealed interface ImageLoad {
    data object Loading : ImageLoad
    data object Failed : ImageLoad
    data class Ready(val image: ImageBitmap) : ImageLoad
}

/** Image of a message; a tap shows it on the full screen with zoom (maps). */
@Composable
fun ChatImage(imageKey: String, loadImage: suspend (String) -> ImageBitmap?) {
    val load by produceState<ImageLoad>(ImageLoad.Loading, imageKey) {
        value = loadImage(imageKey)?.let { ImageLoad.Ready(it) } ?: ImageLoad.Failed
    }
    var zoomed by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(R.string.image_description)
    when (val current = load) {
        ImageLoad.Loading -> Text(stringResource(R.string.image_loading), style = MaterialTheme.typography.bodySmall)
        ImageLoad.Failed -> Text(
            stringResource(R.string.image_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        is ImageLoad.Ready -> {
            Image(
                bitmap = current.image,
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { zoomed = true },
            )
            if (zoomed) ZoomableImage(current.image, description) { zoomed = false }
        }
    }
}

/** Two fingers: zoom and move. Double tap: back to the full image. Tap or back: close. */
@Composable
private fun ZoomableImage(image: ImageBitmap, description: String, onClose: () -> Unit) {
    var scale by remember { mutableFloatStateOf(MIN_ZOOM) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                        offset = if (scale == MIN_ZOOM) Offset.Zero else offset + pan
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            scale = MIN_ZOOM
                            offset = Offset.Zero
                        },
                        onTap = { onClose() },
                    )
                },
        ) {
            Image(
                bitmap = image,
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
            )
        }
    }
}
