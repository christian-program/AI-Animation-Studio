package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.model.MotionPreset
import com.example.data.model.StudioStylePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class Particle(
    var x: Float,
    var y: Float,
    var size: Float,
    var speedX: Float,
    var speedY: Float,
    var alpha: Float,
    val color: Int
)

class VideoAnimationEngine(private val context: Context) {

    private val videoWidth = 720
    private val videoHeight = 720
    private val frameRate = 30
    private val bitRate = 4_000_000 // 4 Mbps

    suspend fun generateAnimationVideo(
        sourceBitmap: Bitmap,
        durationSeconds: Int = 5,
        motionPreset: MotionPreset = MotionPreset.CINEMATIC_ZOOM,
        stylePreset: StudioStylePreset = StudioStylePreset.CINEMATIC,
        includeWatermark: Boolean = true,
        onProgress: (Float, String) -> Unit
    ): File = withContext(Dispatchers.Default) {
        val totalFrames = durationSeconds * frameRate
        val outputDir = File(context.cacheDir, "videos").apply { mkdirs() }
        val outputFile = File(outputDir, "anim_${System.currentTimeMillis()}.mp4")

        onProgress(0.05f, "Preparing rendering canvas & motion vectors...")

        // Normalize source bitmap to 720x720 keeping aspect ratio with crop/fill
        val baseBitmap = prepareBaseBitmap(sourceBitmap, videoWidth, videoHeight)

        // Initialize particles
        val particles = generateParticles(80, videoWidth, videoHeight, stylePreset)

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, videoWidth, videoHeight).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = codec.createInputSurface()
        codec.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false

        val bufferInfo = MediaCodec.BufferInfo()
        val frameDurationUs = 1_000_000L / frameRate

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            alpha = 180
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }

        try {
            for (frame in 0 until totalFrames) {
                val progress = frame.toFloat() / totalFrames
                val timeSec = frame.toFloat() / frameRate

                // Draw frame to codec surface
                val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    inputSurface.lockHardwareCanvas()
                } else {
                    inputSurface.lockCanvas(null)
                }

                // Render current animation frame
                renderFrame(
                    canvas = canvas,
                    baseBitmap = baseBitmap,
                    frame = frame,
                    totalFrames = totalFrames,
                    timeSec = timeSec,
                    progress = progress,
                    motionPreset = motionPreset,
                    stylePreset = stylePreset,
                    particles = particles,
                    includeWatermark = includeWatermark,
                    paint = paint,
                    particlePaint = particlePaint,
                    overlayPaint = overlayPaint,
                    watermarkPaint = watermarkPaint
                )

                inputSurface.unlockCanvasAndPost(canvas)

                // Drain encoder
                drainEncoder(codec, muxer, bufferInfo, false, { trackIndex = it }, { muxerStarted = it })

                if (frame % 15 == 0 || frame == totalFrames - 1) {
                    val displayProgress = 0.1f + (progress * 0.85f)
                    val action = when {
                        progress < 0.3f -> "Calculating camera physics & depth motion..."
                        progress < 0.6f -> "Synthesizing lighting rays & particle dynamics..."
                        progress < 0.9f -> "Encoding H.264 video stream..."
                        else -> "Finalizing MP4 container..."
                    }
                    onProgress(displayProgress, action)
                }
            }

            // Signal end of stream
            codec.signalEndOfInputStream()
            drainEncoder(codec, muxer, bufferInfo, true, { trackIndex = it }, { muxerStarted = it })

            onProgress(1.0f, "Video generation complete!")
        } finally {
            try {
                codec.stop()
                codec.release()
                inputSurface.release()
                if (muxerStarted) {
                    muxer.stop()
                    muxer.release()
                }
            } catch (e: Exception) {
                Log.e("VideoAnimationEngine", "Error finalizing encoder", e)
            }
        }

        return@withContext outputFile
    }

    private fun renderFrame(
        canvas: Canvas,
        baseBitmap: Bitmap,
        frame: Int,
        totalFrames: Int,
        timeSec: Float,
        progress: Float,
        motionPreset: MotionPreset,
        stylePreset: StudioStylePreset,
        particles: List<Particle>,
        includeWatermark: Boolean,
        paint: Paint,
        particlePaint: Paint,
        overlayPaint: Paint,
        watermarkPaint: Paint
    ) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()

        // Clear canvas
        canvas.drawColor(Color.BLACK)

        // 1. Calculate transformation matrix based on motion preset
        val matrix = Matrix()
        val loopPhase = sin(progress * Math.PI.toFloat() * 2f - Math.PI.toFloat() / 2f) * 0.5f + 0.5f

        var scale = 1.0f
        var transX = 0f
        var transY = 0f
        var rotation = 0f

        when (motionPreset) {
            MotionPreset.CINEMATIC_ZOOM -> {
                // Smooth continuous zoom in
                scale = 1.0f + 0.22f * loopPhase
                transX = -(scale - 1f) * w * 0.5f
                transY = -(scale - 1f) * h * 0.5f
            }
            MotionPreset.PARALLAX_3D -> {
                // Orbital 3D tilt + zoom
                scale = 1.08f + 0.08f * sin(progress * Math.PI.toFloat() * 2f)
                transX = sin(progress * Math.PI.toFloat() * 2f) * (w * 0.05f) - (scale - 1f) * w * 0.5f
                transY = cos(progress * Math.PI.toFloat() * 2f) * (h * 0.03f) - (scale - 1f) * h * 0.5f
                rotation = sin(progress * Math.PI.toFloat() * 2f) * 1.5f
            }
            MotionPreset.PAN_HORIZONTAL -> {
                // Horizontal cinematic tracking pan
                scale = 1.15f
                transX = -w * 0.15f * (1f - loopPhase * 2f).coerceIn(-1f, 1f) * 0.5f - (scale - 1f) * w * 0.5f
                transY = -(scale - 1f) * h * 0.5f
            }
            MotionPreset.BREATHING_LIFE -> {
                // Subtle breathing expansion & gentle sway
                val breath = sin(progress * Math.PI.toFloat() * 4f) * 0.04f
                scale = 1.04f + breath
                transX = -(scale - 1f) * w * 0.5f + sin(progress * Math.PI.toFloat() * 2f) * 6f
                transY = -(scale - 1f) * h * 0.5f + cos(progress * Math.PI.toFloat() * 2f) * 4f
            }
            MotionPreset.PARTICLE_MAGIC -> {
                // Slow dramatic push-in
                scale = 1.05f + 0.12f * loopPhase
                transX = -(scale - 1f) * w * 0.5f
                transY = -(scale - 1f) * h * 0.5f
            }
            MotionPreset.NEON_PULSE -> {
                // Dynamic pulsing scale with beat
                val pulse = (sin(progress * Math.PI.toFloat() * 6f) * 0.03f).coerceAtLeast(0f)
                scale = 1.03f + pulse + 0.08f * loopPhase
                transX = -(scale - 1f) * w * 0.5f
                transY = -(scale - 1f) * h * 0.5f
            }
        }

        matrix.postScale(scale, scale)
        if (rotation != 0f) {
            matrix.postRotate(rotation, w / 2f, h / 2f)
        }
        matrix.postTranslate(transX, transY)

        // Draw transformed base image
        canvas.drawBitmap(baseBitmap, matrix, paint)

        // 2. Render dynamic style lighting & overlay
        when (stylePreset) {
            StudioStylePreset.CYBERPUNK -> {
                // Neon glow pulse + cyan/magenta gradient sweep
                val neonAlpha = (sin(timeSec * 4f) * 0.5f + 0.5f) * 70f
                val sweepX = ((timeSec * 0.3f) % 1f) * (w * 2f) - w * 0.5f
                overlayPaint.shader = LinearGradient(
                    sweepX, 0f, sweepX + w, h,
                    intArrayOf(Color.argb(0, 0, 240, 255), Color.argb(neonAlpha.toInt(), 255, 0, 128), Color.argb(0, 0, 240, 255)),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, overlayPaint)
            }
            StudioStylePreset.ANIME -> {
                // Ethereal golden light ray sweep
                val rayX = sin(timeSec * 1.5f) * (w * 0.3f) + (w * 0.5f)
                overlayPaint.shader = RadialGradient(
                    rayX, 0f, w * 0.8f,
                    intArrayOf(Color.argb(70, 255, 240, 180), Color.argb(30, 255, 200, 100), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, overlayPaint)
            }
            StudioStylePreset.FANTASY -> {
                // Magical pulsing aura
                val pulse = (sin(timeSec * 2f) * 0.5f + 0.5f) * 60f
                overlayPaint.shader = RadialGradient(
                    w / 2f, h / 2f, w * 0.7f,
                    intArrayOf(Color.argb(pulse.toInt(), 180, 100, 255), Color.argb(20, 100, 240, 255), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, overlayPaint)
            }
            StudioStylePreset.CINEMATIC -> {
                // Subtle moving lens flare
                val flareX = w * 0.3f + sin(timeSec * 1.2f) * (w * 0.2f)
                val flareY = h * 0.3f + cos(timeSec * 1.2f) * (h * 0.15f)
                overlayPaint.shader = RadialGradient(
                    flareX, flareY, w * 0.5f,
                    intArrayOf(Color.argb(45, 255, 220, 160), Color.argb(15, 100, 180, 255), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, overlayPaint)
            }
            StudioStylePreset.REALISTIC -> {
                // Natural soft volumetric illumination
                val sunX = w * 0.8f
                overlayPaint.shader = RadialGradient(
                    sunX, 0f, w * 0.9f,
                    intArrayOf(Color.argb(40, 255, 250, 240), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, overlayPaint)
            }
        }

        // 3. Render animated particles (floating dust, sparkles, embers)
        for (p in particles) {
            p.x += p.speedX
            p.y += p.speedY

            // Wrap around edges
            if (p.x < 0) p.x = w
            if (p.x > w) p.x = 0f
            if (p.y < 0) p.y = h
            if (p.y > h) p.y = 0f

            val particleAlpha = (p.alpha * (sin(timeSec * 3f + p.x) * 0.3f + 0.7f)).coerceIn(0.1f, 1f)
            particlePaint.color = p.color
            particlePaint.alpha = (particleAlpha * 255).toInt()
            canvas.drawCircle(p.x, p.y, p.size, particlePaint)
        }

        // 4. Cinematic Vignette
        overlayPaint.shader = RadialGradient(
            w / 2f, h / 2f, w * 0.75f,
            intArrayOf(Color.TRANSPARENT, Color.argb(120, 0, 0, 0)),
            floatArrayOf(0.6f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, overlayPaint)

        // 5. Watermark if enabled
        if (includeWatermark) {
            val wmText = "✨ AI Animation Studio"
            canvas.drawText(wmText, 32f, h - 36f, watermarkPaint)
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onTrackAdded: (Int) -> Unit,
        onMuxerStarted: (Boolean) -> Unit
    ) {
        val timeoutUs = 10000L
        var localMuxerStarted = false

        while (true) {
            val encoderStatus = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
            if (encoderStatus == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
            } else if (encoderStatus == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val newFormat = codec.outputFormat
                val track = muxer.addTrack(newFormat)
                onTrackAdded(track)
                muxer.start()
                localMuxerStarted = true
                onMuxerStarted(true)
            } else if (encoderStatus >= 0) {
                val encodedData = codec.getOutputBuffer(encoderStatus) ?: continue

                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                    bufferInfo.size = 0
                }

                if (bufferInfo.size != 0) {
                    encodedData.position(bufferInfo.offset)
                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                    muxer.writeSampleData(0, encodedData, bufferInfo)
                }

                codec.releaseOutputBuffer(encoderStatus, false)

                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break
                }
            }
        }
    }

    private fun prepareBaseBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val result = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val scale = maxOf(targetW / srcW, targetH / srcH)
        val scaledW = srcW * scale
        val scaledH = srcH * scale
        val dx = (targetW - scaledW) / 2f
        val dy = (targetH - scaledH) / 2f

        val destRect = RectF(dx, dy, dx + scaledW, dy + scaledH)
        canvas.drawBitmap(source, null, destRect, paint)
        return result
    }

    private fun generateParticles(count: Int, width: Int, height: Int, style: StudioStylePreset): List<Particle> {
        val list = mutableListOf<Particle>()
        val rnd = Random(42)

        val colors = when (style) {
            StudioStylePreset.CYBERPUNK -> listOf(Color.CYAN, Color.MAGENTA, Color.WHITE, Color.YELLOW)
            StudioStylePreset.ANIME -> listOf(Color.WHITE, Color.rgb(255, 240, 200), Color.rgb(180, 220, 255))
            StudioStylePreset.FANTASY -> listOf(Color.rgb(200, 150, 255), Color.rgb(100, 255, 220), Color.WHITE)
            StudioStylePreset.CINEMATIC -> listOf(Color.rgb(255, 230, 180), Color.rgb(200, 200, 200), Color.WHITE)
            StudioStylePreset.REALISTIC -> listOf(Color.WHITE, Color.rgb(250, 250, 240))
        }

        for (i in 0 until count) {
            list.add(
                Particle(
                    x = rnd.nextFloat() * width,
                    y = rnd.nextFloat() * height,
                    size = rnd.nextFloat() * 4f + 1.5f,
                    speedX = (rnd.nextFloat() - 0.5f) * 1.2f,
                    speedY = -(rnd.nextFloat() * 1.5f + 0.4f), // gently floating upwards
                    alpha = rnd.nextFloat() * 0.7f + 0.3f,
                    color = colors[rnd.nextInt(colors.size)]
                )
            )
        }
        return list
    }

    fun exportVideoToGallery(videoFile: File): Uri? {
        val filename = "AI_Animation_${System.currentTimeMillis()}.mp4"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/AIAnimationStudio")
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { output ->
                    FileInputStream(videoFile).use { input ->
                        input.copyTo(output)
                    }
                }
            }
            uri
        } else {
            val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val appDir = File(moviesDir, "AIAnimationStudio").apply { mkdirs() }
            val destFile = File(appDir, filename)
            FileInputStream(videoFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            Uri.fromFile(destFile)
        }
    }

    fun getShareableUri(videoFile: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            videoFile
        )
    }
}
