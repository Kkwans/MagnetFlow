package com.magnetflow.core.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaMetadataRetriever
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class SpriteFrameUpdate(
    val index: Int,
    val timestampMs: Long,
    val bitmap: Bitmap?,
    val completedSheetPath: String? = null,
)

@Singleton
class SpriteSheetGenerator @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val singleThreadIo = Dispatchers.IO.limitedParallelism(1)

    fun generateProgressively(
        infoHash: String,
        streamUrl: String,
        durationMs: Long,
        isUserSeeking: () -> Boolean,
    ): Flow<SpriteFrameUpdate> = flow {
        if (durationMs <= 10_000L || streamUrl.isBlank()) return@flow
        val frames = arrayOfNulls<Bitmap>(FRAME_COUNT)
        val timestamps = (0 until FRAME_COUNT).map { idx ->
            val ratio = 0.05 + (0.90 * idx / (FRAME_COUNT - 1).coerceAtLeast(1))
            (durationMs * ratio).toLong()
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(streamUrl, emptyMap())
            for (i in 0 until FRAME_COUNT) {
                while (isUserSeeking()) delay(250L)
                val tsMs = timestamps[i]
                val raw = runCatching {
                    retriever.getFrameAtTime(tsMs * 1_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }.getOrNull()
                val scaled = raw?.let {
                    Bitmap.createScaledBitmap(it, TILE_WIDTH, TILE_HEIGHT, true)
                }
                frames[i] = scaled
                emit(SpriteFrameUpdate(index = i, timestampMs = tsMs, bitmap = scaled))
            }

            // Stitch 4x4 WebP sprite sheet to cache directory
            val sheet = Bitmap.createBitmap(TILE_WIDTH * COLS, TILE_HEIGHT * ROWS, Bitmap.Config.RGB_565)
            val canvas = Canvas(sheet)
            for (i in 0 until FRAME_COUNT) {
                val bmp = frames[i] ?: continue
                val col = i % COLS
                val row = i / COLS
                canvas.drawBitmap(bmp, (col * TILE_WIDTH).toFloat(), (row * TILE_HEIGHT).toFloat(), null)
            }
            val dir = File(context.cacheDir, "sprites").apply { mkdirs() }
            val outFile = File(dir, "${infoHash.lowercase()}.webp")
            FileOutputStream(outFile).use { fos ->
                val format = if (Build.VERSION.SDK_INT >= 30) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                sheet.compress(format, 72, fos)
            }
            emit(
                SpriteFrameUpdate(
                    index = FRAME_COUNT - 1,
                    timestampMs = timestamps.last(),
                    bitmap = frames.last(),
                    completedSheetPath = outFile.absolutePath,
                ),
            )
        } catch (_: Throwable) {
            // Non-fatal: sprite sheet is progressive enhancement
        } finally {
            runCatching { retriever.release() }
        }
    }.flowOn(singleThreadIo)

    companion object {
        const val FRAME_COUNT = 16
        const val COLS = 4
        const val ROWS = 4
        const val TILE_WIDTH = 320
        const val TILE_HEIGHT = 180
    }
}
