package com.example.shortcutmaker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class CropTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

@Composable
fun ImageCropDialog(
    source: Bitmap,
    onCancel: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    var transform by remember(source) { mutableStateOf(CropTransform()) }
    var viewportSize by remember(source) { mutableFloatStateOf(0f) }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    stringResource(R.string.crop_image),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    stringResource(R.string.crop_image_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clipToBounds()
                        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                        .onSizeChanged { viewportSize = it.width.toFloat() }
                        .pointerInput(source) {
                            val viewport = size.width.toFloat()
                            val baseScale = max(
                                viewport / source.width,
                                viewport / source.height
                            )
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val previous = transform
                                val nextScale = (previous.scale * zoom).coerceIn(1f, 6f)
                                val factor = nextScale / previous.scale
                                val scaledOffsetX =
                                    previous.offsetX * factor + pan.x +
                                        (centroid.x - viewport / 2f) * (1f - factor)
                                val scaledOffsetY =
                                    previous.offsetY * factor + pan.y +
                                        (centroid.y - viewport / 2f) * (1f - factor)
                                val maxOffsetX =
                                    (source.width * baseScale * nextScale - viewport)
                                        .coerceAtLeast(0f) / 2f
                                val maxOffsetY =
                                    (source.height * baseScale * nextScale - viewport)
                                        .coerceAtLeast(0f) / 2f
                                transform = CropTransform(
                                    scale = nextScale,
                                    offsetX = scaledOffsetX.coerceIn(-maxOffsetX, maxOffsetX),
                                    offsetY = scaledOffsetY.coerceIn(-maxOffsetY, maxOffsetY)
                                )
                            }
                        }
                ) {
                    Image(
                        bitmap = source.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = transform.scale
                                scaleY = transform.scale
                                translationX = transform.offsetX
                                translationY = transform.offsetY
                            },
                        contentScale = ContentScale.Crop
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCancel) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(
                        onClick = {
                            if (viewportSize > 0f) {
                                onApply(createRoundedCrop(source, transform, viewportSize))
                            }
                        }
                    ) {
                        Text(stringResource(R.string.use_cropped_image))
                    }
                }
            }
        }
    }
}

private fun createRoundedCrop(
    source: Bitmap,
    transform: CropTransform,
    viewport: Float
): Bitmap {
    val baseScale = max(viewport / source.width, viewport / source.height)
    val sourceExtent = viewport / (baseScale * transform.scale)
    val cropSize = sourceExtent.roundToInt()
        .coerceIn(1, min(source.width, source.height))
    val left = (
        source.width / 2f - transform.offsetX / (baseScale * transform.scale) - cropSize / 2f
        ).roundToInt().coerceIn(0, source.width - cropSize)
    val top = (
        source.height / 2f - transform.offsetY / (baseScale * transform.scale) - cropSize / 2f
        ).roundToInt().coerceIn(0, source.height - cropSize)

    val outputSize = 256
    val output = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val roundedPath = Path().apply {
        addRoundRect(
            RectF(0f, 0f, outputSize.toFloat(), outputSize.toFloat()),
            outputSize * 0.2f,
            outputSize * 0.2f,
            Path.Direction.CW
        )
    }
    canvas.clipPath(roundedPath)
    canvas.drawBitmap(
        source,
        Rect(left, top, left + cropSize, top + cropSize),
        RectF(0f, 0f, outputSize.toFloat(), outputSize.toFloat()),
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    )
    return output
}
