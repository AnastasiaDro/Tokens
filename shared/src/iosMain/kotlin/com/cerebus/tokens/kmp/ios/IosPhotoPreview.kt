package com.cerebus.tokens.kmp.ios

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFGetTypeID
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFNumberGetTypeID
import platform.CoreFoundation.CFNumberGetValue
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFURLCreateFromFileSystemRepresentation
import platform.CoreFoundation.kCFBooleanFalse
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFNumberIntType
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateThumbnailAtIndex
import platform.ImageIO.CGImageSourceCreateWithURL
import platform.ImageIO.kCGImagePropertyOrientation
import platform.ImageIO.kCGImagePropertyPixelHeight
import platform.ImageIO.kCGImagePropertyPixelWidth
import platform.ImageIO.kCGImageSourceCreateThumbnailFromImageAlways
import platform.ImageIO.kCGImageSourceCreateThumbnailWithTransform
import platform.ImageIO.kCGImageSourceShouldCache
import platform.ImageIO.kCGImageSourceThumbnailMaxPixelSize
import tokens.shared.generated.resources.Res
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import presentation.photo.photoPreviewText
import tokens.shared.generated.resources.reinforcement_photo
import kotlin.math.ceil
import org.jetbrains.skia.Image as SkiaImage

@Composable
internal fun IosPhotoPreview(path: String?, modifier: Modifier = Modifier) {
    val photoDescription = stringResource(Res.string.reinforcement_photo)
    val text = photoPreviewText()
    key(path) {
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            // Compose constraints are already in physical pixels.
            val target = if (constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
                IntSize(constraints.maxWidth, constraints.maxHeight)
            } else {
                IntSize.Zero
            }
            val state by produceState<PhotoPreviewState>(
                if (path == null) PhotoPreviewState.Empty else PhotoPreviewState.Loading,
                target,
            ) {
                if (path != null && target.width > NO_PIXELS && target.height > NO_PIXELS) {
                    value = loadPhoto(path, target)?.let(PhotoPreviewState::Ready) ?: PhotoPreviewState.Unavailable
                }
            }
            when (val photo = state) {
                is PhotoPreviewState.Ready -> Image(photo.bitmap, photoDescription,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                PhotoPreviewState.Unavailable -> Text(text.unavailable,
                    style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    maxLines = ERROR_MAX_LINES, overflow = TextOverflow.Ellipsis)
                PhotoPreviewState.Loading -> Text(text.loading, textAlign = TextAlign.Center)
                PhotoPreviewState.Empty -> Text("＋",
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private const val ERROR_MAX_LINES = 3

private sealed interface PhotoPreviewState {
    data object Empty : PhotoPreviewState
    data object Loading : PhotoPreviewState
    data object Unavailable : PhotoPreviewState
    data class Ready(val bitmap: ImageBitmap) : PhotoPreviewState
}

private suspend fun loadPhoto(path: String, target: IntSize): ImageBitmap? =
    withContext(Dispatchers.Default) { decodePhotoPreview(path, target) }

@OptIn(ExperimentalForeignApi::class)
private fun decodePhotoPreview(path: String, target: IntSize): ImageBitmap? = memScoped {
    if (path.isEmpty() || target.width <= NO_PIXELS || target.height <= NO_PIXELS) return null
    val pathBytes = path.encodeToByteArray()
    val url = pathBytes.usePinned { bytes ->
        CFURLCreateFromFileSystemRepresentation(null, bytes.addressOf(FIRST_PATH_BYTE).reinterpret(),
            pathBytes.size.toLong(), false)
    } ?: return null
    val options = CFDictionaryCreateMutable(null, OPTION_CAPACITY, null, null) ?: run {
        CFRelease(url)
        return null
    }
    try {
        CFDictionarySetValue(options, kCGImageSourceShouldCache, kCFBooleanFalse)
        val source = CGImageSourceCreateWithURL(url, options) ?: return null
        try {
            val properties = CGImageSourceCopyPropertiesAtIndex(source, FIRST_IMAGE, options) ?: return null
            val maxEdge = try {
                thumbnailMaxEdge(properties, target) ?: return null
            } finally {
                CFRelease(properties)
            }
            val edge = alloc<IntVar>().apply { value = maxEdge }
            val maxPixels = CFNumberCreate(null, kCFNumberIntType, edge.ptr) ?: return null
            try {
                CFDictionarySetValue(options, kCGImageSourceCreateThumbnailFromImageAlways, kCFBooleanTrue)
                CFDictionarySetValue(options, kCGImageSourceCreateThumbnailWithTransform, kCFBooleanTrue)
                CFDictionarySetValue(options, kCGImageSourceThumbnailMaxPixelSize, maxPixels)
                val thumbnail = CGImageSourceCreateThumbnailAtIndex(source, FIRST_IMAGE, options) ?: return null
                try {
                    thumbnail.toPreviewBitmap()
                } finally {
                    CGImageRelease(thumbnail)
                }
            } finally {
                CFRelease(maxPixels)
            }
        } finally {
            CFRelease(source)
        }
    } finally {
        CFRelease(options)
        CFRelease(url)
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun thumbnailMaxEdge(properties: CFDictionaryRef, target: IntSize): Int? {
    val rawWidth = properties.intValue(kCGImagePropertyPixelWidth) ?: return null
    val rawHeight = properties.intValue(kCGImagePropertyPixelHeight) ?: return null
    if (rawWidth <= NO_PIXELS || rawHeight <= NO_PIXELS) return null
    val orientation = properties.intValue(kCGImagePropertyOrientation)
    val swapsAxes = orientation != null && orientation in EXIF_FIRST_SWAPPED_ORIENTATION..EXIF_LAST_SWAPPED_ORIENTATION
    val imageWidth = if (swapsAxes) rawHeight else rawWidth
    val imageHeight = if (swapsAxes) rawWidth else rawHeight
    val cropScale = maxOf(target.width.toDouble() / imageWidth, target.height.toDouble() / imageHeight)
    val sourceEdge = maxOf(imageWidth, imageHeight)
    val cropEdge = ceil(sourceEdge * cropScale).toInt()
    // Limit offscreen pixels even for panoramas whose short side cannot cover the target.
    val maxEdge = maxOf(target.width, target.height) * MAX_THUMBNAIL_EDGE_MULTIPLIER
    return minOf(sourceEdge, cropEdge, maxEdge)
}

@OptIn(ExperimentalForeignApi::class)
private fun CFDictionaryRef.intValue(key: CFStringRef?): Int? = memScoped {
    val property = CFDictionaryGetValue(this@intValue, key) ?: return null
    if (CFGetTypeID(property) != CFNumberGetTypeID()) return null
    val number = alloc<IntVar>()
    if (CFNumberGetValue(property.reinterpret(), kCFNumberIntType, number.ptr)) number.value else null
}

@OptIn(ExperimentalForeignApi::class)
private fun CGImageRef.toPreviewBitmap(): ImageBitmap? {
    val width = CGImageGetWidth(this)
    val height = CGImageGetHeight(this)
    val info = ImageInfo(width.toInt(), height.toInt(), ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB)
    val pixels = ByteArray(info.minRowBytes * info.height)
    val colorSpace = CGColorSpaceCreateWithName(kCGColorSpaceSRGB) ?: return null
    try {
        pixels.usePinned { pinned ->
            val context = CGBitmapContextCreate(pinned.addressOf(FIRST_PIXEL_BYTE), width, height,
                BITS_PER_COMPONENT, info.minRowBytes.toULong(), colorSpace,
                CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value)
                ?: return null
            try {
                CGContextDrawImage(context, CGRectMake(ORIGIN, ORIGIN, width.toDouble(), height.toDouble()), this)
            } finally {
                CGContextRelease(context)
            }
        }
    } finally {
        CGColorSpaceRelease(colorSpace)
    }
    return SkiaImage.makeRaster(info, pixels, info.minRowBytes).toComposeImageBitmap()
}

private const val NO_PIXELS = 0
private const val FIRST_PATH_BYTE = 0
private const val FIRST_PIXEL_BYTE = 0
private const val OPTION_CAPACITY = 0L
private const val FIRST_IMAGE = 0uL
private const val EXIF_FIRST_SWAPPED_ORIENTATION = 5
private const val EXIF_LAST_SWAPPED_ORIENTATION = 8
private const val MAX_THUMBNAIL_EDGE_MULTIPLIER = 2
private const val BITS_PER_COMPONENT = 8uL
private const val ORIGIN = 0.0
