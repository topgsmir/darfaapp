package com.v2ray.ang.util

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.v2ray.ang.AppConfig
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import java.util.EnumMap

/**
 * QR code decoder utility.
 */
object QRCodeDecoder {
    private const val MAX_IMAGE_DIMENSION = 2048

    val HINTS: MutableMap<DecodeHintType, Any?> = EnumMap(DecodeHintType::class.java)

    /**
     * Creates a QR code bitmap from the given text.
     *
     * @param text The text to encode in the QR code.
     * @param size The size of the QR code bitmap.
     * @return The generated QR code bitmap, or null if an error occurs.
     */
    fun createQRCode(text: String, size: Int = 800): Bitmap? {
        return runCatching {
            val hints = mapOf(EncodeHintType.CHARACTER_SET to Charsets.UTF_8)
            val bitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val pixels = IntArray(size * size) { i ->
                if (bitMatrix.get(i % size, i / size)) 0xff000000.toInt() else 0xffffffff.toInt()
            }
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, size, 0, 0, size, size)
            }
        }.getOrNull()
    }

    /**
     * Decodes a QR code from a local image file. This method is time-consuming and should be called in a background thread.
     *
     * @param picturePath The local path of the image file to decode.
     * @return The content of the QR code, or null if decoding fails.
     */
    fun syncDecodeQRCode(picturePath: String): String? {
        return syncDecodeQRCode(getDecodeAbleBitmap(picturePath))
    }

    /** Decode a gallery image without first loading the full-resolution photo into memory. */
    fun syncDecodeQRCode(contentResolver: ContentResolver, uri: Uri): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(contentResolver, uri)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.setTargetSampleSize(
                        calculateQrImageSampleSize(
                            info.size.width,
                            info.size.height,
                            MAX_IMAGE_DIMENSION
                        )
                    )
                }
                return try {
                    syncDecodeQRCode(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            } ?: error("Unable to open selected QR image")
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                error("Selected QR image has invalid dimensions")
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateQrImageSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    MAX_IMAGE_DIMENSION
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: error("Unable to decode selected QR image")
            try {
                syncDecodeQRCode(bitmap)
            } finally {
                bitmap.recycle()
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to load QR image", e)
            null
        }
    }

    /**
     * Decodes a QR code from a bitmap. This method is time-consuming and should be called in a background thread.
     *
     * @param bitmap The bitmap to decode.
     * @return The content of the QR code, or null if decoding fails.
     */
    fun syncDecodeQRCode(bitmap: Bitmap?): String? {
        return bitmap?.let {
            runCatching {
                val pixels = IntArray(it.width * it.height).also { array ->
                    it.getPixels(array, 0, it.width, 0, 0, it.width, it.height)
                }
                val source = RGBLuminanceSource(it.width, it.height, pixels)
                val sources = listOf(source, source.invert())
                val pureHints = HINTS.toMutableMap().apply {
                    put(DecodeHintType.PURE_BARCODE, true)
                }
                val hintSets = listOf(HINTS, pureHints)
                val failures = linkedSetOf<String>()
                for (candidate in sources) {
                    val binarizers = listOf(
                        HybridBinarizer(candidate),
                        GlobalHistogramBinarizer(candidate)
                    )
                    for (binarizer in binarizers) {
                        for (hints in hintSets) {
                            try {
                                return@runCatching QRCodeReader()
                                    .decode(BinaryBitmap(binarizer), hints)
                                    .text
                            } catch (e: Exception) {
                                failures += e.javaClass.simpleName
                                // Try every binarizer, polarity, and pure-barcode mode.
                            }
                        }
                    }
                }
                LogUtil.e(
                    AppConfig.TAG,
                    "QR bitmap decode failed (${it.width}x${it.height}): ${failures.joinToString()}"
                )
                null
            }.getOrNull()
        }
    }

    /**
     * Converts a local image file to a bitmap that can be decoded as a QR code. The image is compressed to avoid being too large.
     *
     * @param picturePath The local path of the image file.
     * @return The decoded bitmap, or null if an error occurs.
     */
    private fun getDecodeAbleBitmap(picturePath: String): Bitmap? {
        return try {
            val options = BitmapFactory.Options()
            options.inJustDecodeBounds = true
            BitmapFactory.decodeFile(picturePath, options)
            var sampleSize = options.outHeight / 400
            if (sampleSize <= 0) {
                sampleSize = 1
            }
            options.inSampleSize = sampleSize
            options.inJustDecodeBounds = false
            BitmapFactory.decodeFile(picturePath, options)
        } catch (e: Exception) {
            null
        }
    }

    init {
        // Keep decoding hints focused on QR codes and enable TRY_HARDER + UTF-8 charset for better success rate.
        HINTS[DecodeHintType.TRY_HARDER] = true
        HINTS[DecodeHintType.POSSIBLE_FORMATS] = listOf(BarcodeFormat.QR_CODE)
        HINTS[DecodeHintType.CHARACTER_SET] = Charsets.UTF_8.name()
    }
}

internal fun calculateQrImageSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
    var sampleSize = 1
    while (maxOf(width, height) / sampleSize > maxDimension) {
        sampleSize *= 2
    }
    return sampleSize
}
