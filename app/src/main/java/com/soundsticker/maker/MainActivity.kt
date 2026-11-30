package com.soundsticker.maker

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedUri: Uri? = if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("video/") == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        } else {
            null
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF25D366),
                    onPrimary = Color(0xFF062112),
                    secondary = Color(0xFF128C7E),
                    background = Color(0xFF0E1419),
                    surface = Color(0xFF182229),
                    onSurface = Color(0xFFECEFF1)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SoundStickerScreen(initialUri = sharedUri)
                }
            }
        }
    }
}

data class VideoMeta(
    val durationMs: Long,
    val hasAudio: Boolean,
    val width: Int,
    val height: Int
)

@OptIn(UnstableApi::class)
@Composable
fun SoundStickerScreen(initialUri: Uri?) {
    val context = LocalContext.current
    var selectedUri by remember { mutableStateOf(initialUri) }
    var videoMeta by remember { mutableStateOf<VideoMeta?>(null) }
    var startMs by remember { mutableLongStateOf(0L) }
    var centerCrop by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exportedFile by remember { mutableStateOf<File?>(null) }

    val maxClipMs = 5000L

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            exportedFile = null
            startMs = 0L
        }
    }

    LaunchedEffect(selectedUri) {
        val uri = selectedUri ?: return@LaunchedEffect
        videoMeta = readVideoMetadata(context, uri)
        startMs = 0L
    }

    val totalDurationMs = videoMeta?.durationMs ?: 0L
    val clipDurationMs = min(maxClipMs, max(500L, totalDurationMs))
    val maxStartMs = max(0L, totalDurationMs - clipDurationMs)
    val endMs = min(totalDurationMs, startMs + clipDurationMs)

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 1.0f
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    LaunchedEffect(selectedUri, startMs, endMs) {
        val uri = selectedUri ?: return@LaunchedEffect
        if (endMs > startMs) {
            val clippedItem = MediaItem.Builder()
                .setUri(uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs)
                        .setEndPositionMs(endMs)
                        .build()
                )
                .build()
            exoPlayer.setMediaItem(clippedItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = null,
                tint = Color(0xFF25D366),
                modifier = Modifier.size(30.dp)
            )
            Column {
                Text(
                    text = "WhatsApp Sound Sticker Maker",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "512x512 Square MP4 • Max 5.0s • AAC Audio",
                    fontSize = 12.sp,
                    color = Color(0xFF90A4AE)
                )
            }
        }

        Button(
            onClick = {
                videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.VideoLibrary, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (selectedUri == null) "Select 5-Sec MP4 Video" else "Choose Different Video",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        if (selectedUri != null && videoMeta != null) {
            val meta = videoMeta!!

            // 512x512 Sticker Preview Box
            Box(
                modifier = Modifier
                    .size(260.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black)
                    .border(2.dp, Color(0xFF25D366), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            resizeMode = if (centerCrop) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        }
                    },
                    update = { view ->
                        view.resizeMode = if (centerCrop) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Metadata status strip
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Clip Length: ${formatSeconds(endMs - startMs)}s",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (meta.hasAudio) "Audio: Detected" else "Audio: Silent Video",
                            color = if (meta.hasAudio) Color(0xFF25D366) else Color(0xFFFFB74D),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }

                    if (maxStartMs > 0L) {
                        Text(
                            text = "Trim Start: ${formatSeconds(startMs)}s → End: ${formatSeconds(endMs)}s",
                            fontSize = 13.sp,
                            color = Color(0xFFB0BEC5)
                        )
                        Slider(
                            value = startMs.toFloat(),
                            onValueChange = {
                                startMs = it.toLong()
                                exportedFile = null
                            },
                            valueRange = 0f..maxStartMs.toFloat(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = centerCrop,
                            onClick = {
                                centerCrop = true
                                exportedFile = null
                            },
                            label = { Text("Fill 512x512 (Crop)") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !centerCrop,
                            onClick = {
                                centerCrop = false
                                exportedFile = null
                            },
                            label = { Text("Fit Whole Frame") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (isExporting) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LinearProgressIndicator(
                        progress = { exportProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                    Text(
                        text = "Encoding 512x512 Sound Sticker... $exportProgress%",
                        fontSize = 13.sp,
                        color = Color(0xFFB0BEC5)
                    )
                }
            }

            // Convert & Save Button
            Button(
                enabled = !isExporting,
                onClick = {
                    val uri = selectedUri ?: return@Button
                    isExporting = true
                    exportProgress = 0
                    exoPlayer.pause()

                    val outDir = File(context.filesDir, "stickers").apply { mkdirs() }
                    val outFile = File(outDir, "sound_sticker_${System.currentTimeMillis()}.mp4")

                    val presentation = if (centerCrop) {
                        Presentation.createForWidthAndHeight(
                            512,
                            512,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    } else {
                        Presentation.createForWidthAndHeight(
                            512,
                            512,
                            Presentation.LAYOUT_SCALE_TO_FIT
                        )
                    }

                    val mediaItem = MediaItem.Builder()
                        .setUri(uri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(startMs)
                                .setEndPositionMs(endMs)
                                .build()
                        )
                        .build()

                    val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                        .setEffects(Effects(emptyList(), listOf(presentation)))
                        .build()

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                isExporting = false
                                exportProgress = 100
                                exportedFile = outFile
                                saveToPublicGallery(context, outFile)
                                Toast.makeText(
                                    context,
                                    "Saved to Gallery & ready for WhatsApp!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                isExporting = false
                                Toast.makeText(
                                    context,
                                    "Export failed: ${exportException.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        })
                        .build()

                    transformer.start(editedMediaItem, outFile.absolutePath)

                    // Poll progress while exporting
                    val progressHolder = ProgressHolder()
                    android.os.Handler(android.os.Looper.getMainLooper()).post(object : Runnable {
                        override fun run() {
                            if (isExporting) {
                                val state = transformer.getProgress(progressHolder)
                                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                    exportProgress = progressHolder.progress
                                }
                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this, 100)
                            }
                        }
                    })
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Create 512x512 Sound Sticker",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            if (exportedFile != null && exportedFile!!.exists()) {
                OutlinedButton(
                    onClick = { shareToWhatsApp(context, exportedFile!!) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF25D366))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Send Sound Sticker to WhatsApp",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFF25D366)
                    )
                }
            }
        }
    }
}

private fun readVideoMetadata(context: Context, uri: Uri): VideoMeta {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
        val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 512
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 512
        VideoMeta(duration, hasAudio, width, height)
    } catch (_: Exception) {
        VideoMeta(5000L, true, 512, 512)
    } finally {
        retriever.release()
    }
}

private fun saveToPublicGallery(context: Context, sourceFile: File) {
    try {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, sourceFile.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/WhatsAppSoundStickers")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val itemUri = resolver.insert(collection, values) ?: return
        resolver.openOutputStream(itemUri)?.use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
        }
    } catch (_: Exception) {
        // Ignore gallery copy errors; internal FileProvider share still works
    }
}

private fun shareToWhatsApp(context: Context, file: File) {
    val contentUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
    for (pkg in packages) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage(pkg)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            return
        }
    }
    // Fallback to standard share sheet
    val fallback = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(fallback, "Send Sound Sticker"))
}

private fun formatSeconds(ms: Long): String {
    return String.format(Locale.US, "%.1f", ms / 1000.0)
}
