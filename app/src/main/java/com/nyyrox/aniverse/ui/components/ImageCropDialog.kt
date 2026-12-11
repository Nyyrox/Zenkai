package com.nyyrox.aniverse.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.media.ExifInterface
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * In-app crop & compress dialog for profile avatars (1:1 -> 512x512) and banners (3:1 -> 1200x400).
 * Ensures uploads stay well within Supabase Storage & chat attachment size limits.
 */
@Composable
fun ImageCropDialog(
    imageUri: Uri,
    isBanner: Boolean,
    onDismiss: () -> Unit,
    onCropped: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalAppColors.current
    var bitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(imageUri) { mutableStateOf(false) }
    var zoom by remember(imageUri) { mutableFloatStateOf(1f) }
    var offsetX by remember(imageUri) { mutableFloatStateOf(0f) }
    var offsetY by remember(imageUri) { mutableFloatStateOf(0f) }
    var boxWidthPx by remember { mutableFloatStateOf(1f) }
    var boxHeightPx by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(imageUri) {
        val loaded = withContext(Dispatchers.IO) { decodeOrientedBitmap(context, imageUri, 1600) }
        if (loaded != null) bitmap = loaded else loadFailed = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF0E1016))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBanner) "Crop Profile Banner" else "Crop Profile Picture",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9CA3AF))
                }
            }

            Spacer(Modifier.height(12.dp))

            val aspect = if (isBanner) 16f / 9f else 1f
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .clipToBounds()
                    .pointerInput(bitmap, zoom, boxWidthPx, boxHeightPx) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val bmp = bitmap ?: return@detectDragGestures
                            val baseScale = max(boxWidthPx / bmp.width.toFloat(), boxHeightPx / bmp.height.toFloat())
                            val maxX = ((bmp.width * baseScale * zoom - boxWidthPx) / 2f).coerceAtLeast(0f)
                            val maxY = ((bmp.height * baseScale * zoom - boxHeightPx) / 2f).coerceAtLeast(0f)
                            offsetX = (offsetX + drag.x).coerceIn(-maxX, maxX)
                            offsetY = (offsetY + drag.y).coerceIn(-maxY, maxY)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                boxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                boxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                val bmp = bitmap
                when {
                    loadFailed -> Text("Could not load image", color = Color(0xFFF87171), fontSize = 13.sp)
                    bmp == null -> CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp)
                    else -> {
                        val baseScale = max(boxWidthPx / bmp.width.toFloat(), boxHeightPx / bmp.height.toFloat())
                        val baseW = bmp.width * baseScale
                        val baseH = bmp.height * baseScale
                        val maxX = ((baseW * zoom - boxWidthPx) / 2f).coerceAtLeast(0f)
                        val maxY = ((baseH * zoom - boxHeightPx) / 2f).coerceAtLeast(0f)
                        val clampedX = offsetX.coerceIn(-maxX, maxX)
                        val clampedY = offsetY.coerceIn(-maxY, maxY)
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Crop preview",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .requiredSize(
                                    width = with(density) { baseW.toDp() },
                                    height = with(density) { baseH.toDp() }
                                )
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = clampedX
                                    translationY = clampedY
                                }
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (!isBanner) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.85f),
                                    radius = size.minDimension / 2f - 2f,
                                    style = Stroke(width = 3f)
                                )
                            } else {
                                drawRect(
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = Stroke(width = 3f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Zoom (${String.format("%.1fx", zoom)})", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(enabled = bitmap != null) {
                            val bmp = bitmap ?: return@clickable
                            val m = Matrix().apply { postRotate(90f) }
                            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                            if (rotated !== bmp) bmp.recycle()
                            bitmap = rotated
                            offsetX = 0f
                            offsetY = 0f
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                        contentDescription = "Rotate 90 degrees",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text("Rotate", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
            Slider(
                value = zoom,
                onValueChange = { zoom = it },
                valueRange = 1f..4f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.15f)
                )
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
                val btnText = if (colors.accent.luminance() > 0.55f) Color.Black else Color.White
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (bitmap != null) colors.accent else Color.White.copy(alpha = 0.15f))
                        .clickable(enabled = bitmap != null) {
                            val bmp = bitmap ?: return@clickable
                            val outW = if (isBanner) 1280 else 512
                            val outH = if (isBanner) 720 else 512
                            val maxKb = if (isBanner) 550 * 1024 else 260 * 1024
                            val baseScale = max(boxWidthPx / bmp.width.toFloat(), boxHeightPx / bmp.height.toFloat())
                            val maxX = ((bmp.width * baseScale * zoom - boxWidthPx) / 2f).coerceAtLeast(0f)
                            val maxY = ((bmp.height * baseScale * zoom - boxHeightPx) / 2f).coerceAtLeast(0f)
                            val bytes = renderCroppedJpeg(
                                src = bmp,
                                viewW = boxWidthPx,
                                viewH = boxHeightPx,
                                zoom = zoom,
                                offsetX = offsetX.coerceIn(-maxX, maxX),
                                offsetY = offsetY.coerceIn(-maxY, maxY),
                                outW = outW,
                                outH = outH,
                                maxBytes = maxKb
                            )
                            onCropped(bytes)
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Crop & Upload", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = btnText)
                }
            }
        }
    }
}

private fun decodeOrientedBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null
        val orientation = context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return raw
        }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
            if (it !== raw) raw.recycle()
        }
    } catch (_: Throwable) {
        null
    }
}

private fun renderCroppedJpeg(
    src: Bitmap,
    viewW: Float,
    viewH: Float,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    outW: Int,
    outH: Int,
    maxBytes: Int
): ByteArray {
    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val baseScale = max(viewW / src.width.toFloat(), viewH / src.height.toFloat())
    val outFactorX = outW / viewW
    val outFactorY = outH / viewH
    val m = Matrix().apply {
        postTranslate(-src.width / 2f, -src.height / 2f)
        postScale(baseScale * zoom * outFactorX, baseScale * zoom * outFactorY)
        postTranslate(outW / 2f + offsetX * outFactorX, outH / 2f + offsetY * outFactorY)
    }
    canvas.drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

    var quality = 90
    val baos = ByteArrayOutputStream()
    do {
        baos.reset()
        out.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        quality -= 8
    } while (baos.size() > maxBytes && quality >= 46)
    out.recycle()
    return baos.toByteArray()
}
