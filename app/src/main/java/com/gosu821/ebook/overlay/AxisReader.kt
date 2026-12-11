package com.gosu821.ebook.overlay

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Reads the price column on the right of a screenshot with on-device OCR (no network). */
class AxisReader {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun read(shot: Bitmap, axisFraction: Float = 0.2f): PriceMapper? {
        val x0 = (shot.width * (1 - axisFraction)).toInt()
        val crop = Bitmap.createBitmap(shot, x0, 0, shot.width - x0, shot.height)
        val labels = suspendCancellableCoroutine<List<AxisLabel>> { cont ->
            recognizer.process(InputImage.fromBitmap(crop, 0))
                .addOnSuccessListener { text ->
                    val out = text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                        val b = line.boundingBox ?: return@mapNotNull null
                        AxisLabel(line.text, (x0 + b.exactCenterX()), b.exactCenterY())
                    }
                    if (cont.isActive) cont.resume(out)
                }
                .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
        }
        crop.recycle()
        return PriceAxis.fit(labels, shot.width, axisFraction)
    }

    fun close() = recognizer.close()
}
