package com.example.ui.screens

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.LocalNavSpace
import java.io.File

private fun granted(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

private fun mediaValues(name: String, mime: String, folder: String) = ContentValues().apply {
    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
    put(MediaStore.MediaColumns.MIME_TYPE, mime)
    if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/ZyeGram")
}

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(granted(context, Manifest.permission.CAMERA)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        allowed = granted(context, Manifest.permission.CAMERA)
    }
    LaunchedEffect(Unit) {
        if (!allowed) ask.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
    }
    if (allowed) {
        CameraContent()
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Button({ ask.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }) {
                Text("Izinkan Kamera")
            }
        }
    }
}

@Composable
private fun CameraContent() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val executor = remember { ContextCompat.getMainExecutor(context) }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    var front by remember { mutableStateOf(false) }
    var video by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var info by remember { mutableStateOf("") }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var photo by remember { mutableStateOf<ImageCapture?>(null) }
    var recorder by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }

    fun setZoom(value: Float) {
        val state = camera?.cameraInfo?.zoomState?.value ?: return
        zoom = value.coerceIn(state.minZoomRatio, state.maxZoomRatio)
        camera?.cameraControl?.setZoomRatio(zoom)
    }

    DisposableEffect(front, video) {
        var provider: ProcessCameraProvider? = null
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val cameras = future.get()
            val extensionsFuture = ExtensionsManager.getInstanceAsync(context, cameras)
            extensionsFuture.addListener({
                if (disposed) return@addListener
                provider = cameras
                val base = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                try {
                    cameras.unbindAll()
                    val cameraInfo = base.filter(cameras.availableCameraInfos).first()
                    val preview = Preview.Builder()
                    if (video) {
                        val videoStable = Recorder.getVideoCapabilities(cameraInfo).isStabilizationSupported
                        val previewStable = Preview.getPreviewCapabilities(cameraInfo).isStabilizationSupported
                        if (previewStable) preview.setPreviewStabilizationEnabled(true)
                        val output = Recorder.Builder()
                            .setQualitySelector(
                                QualitySelector.fromOrderedList(
                                    listOf(Quality.FHD, Quality.HD),
                                    FallbackStrategy.lowerQualityOrHigherThan(Quality.HD),
                                ),
                            )
                            .build()
                        val builder = VideoCapture.Builder(output)
                        if (videoStable) builder.setVideoStabilizationEnabled(true)
                        val capture = builder.build()
                        val use = preview.build().also { it.surfaceProvider = previewView.surfaceProvider }
                        camera = cameras.bindToLifecycle(owner, base, use, capture)
                        recorder = capture
                        photo = null
                        info = if (videoStable || previewStable) "Stabilisasi aktif" else "HP ini tidak mendukung stabilisasi"
                    } else {
                        // HDR / night otomatis bila disediakan pabrikan HP
                        val extensions = runCatching { extensionsFuture.get() }.getOrNull()
                        val enhanced = extensions?.isExtensionAvailable(base, ExtensionMode.AUTO) == true
                        val selector = if (enhanced) {
                            extensions!!.getExtensionEnabledCameraSelector(base, ExtensionMode.AUTO)
                        } else {
                            base
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                            .setJpegQuality(100)
                            .setResolutionSelector(
                                ResolutionSelector.Builder()
                                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                                    .build(),
                            )
                            .build()
                        val use = preview.build().also { it.surfaceProvider = previewView.surfaceProvider }
                        camera = cameras.bindToLifecycle(owner, selector, use, capture)
                        photo = capture
                        recorder = null
                        info = if (enhanced) "HDR / Night otomatis aktif" else "Kualitas maksimal"
                    }
                    zoom = 1f
                } catch (e: Exception) {
                    info = "Kamera gagal dibuka: ${e.message}"
                }
            }, executor)
        }, executor)
        onDispose {
            disposed = true
            recording?.stop()
            recording = null
            provider?.unbindAll()
        }
    }

    fun takePhoto() {
        val capture = photo ?: return
        capture.flashMode = if (flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        val name = "zyegram_${System.currentTimeMillis()}.jpg"
        val options = if (Build.VERSION.SDK_INT >= 29) {
            ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                mediaValues(name, "image/jpeg", "DCIM"),
            ).build()
        } else {
            ImageCapture.OutputFileOptions.Builder(File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), name)).build()
        }
        capture.takePicture(options, executor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) = toast(context, "Foto tersimpan")
            override fun onError(exception: ImageCaptureException) = toast(context, "Gagal memotret")
        })
    }

    fun toggleRecording() {
        recording?.let {
            it.stop()
            recording = null
            return
        }
        val capture = recorder ?: return
        if (Build.VERSION.SDK_INT < 29) {
            toast(context, "Rekam video butuh Android 10 ke atas")
            return
        }
        val options = MediaStoreOutputOptions.Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(mediaValues("zyegram_${System.currentTimeMillis()}.mp4", "video/mp4", "DCIM"))
            .build()
        camera?.cameraControl?.enableTorch(flash)
        var pending = capture.output.prepareRecording(context, options)
        if (granted(context, Manifest.permission.RECORD_AUDIO)) pending = pending.withAudioEnabled()
        recording = pending.start(executor) { event ->
            if (event is VideoRecordEvent.Finalize) {
                camera?.cameraControl?.enableTorch(false)
                toast(context, if (event.hasError()) "Rekaman bermasalah" else "Video tersimpan")
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .padding(bottom = LocalNavSpace.current),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ flash = !flash }) {
                Icon(if (flash) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, "Flash", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            Text(info, color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView({ previewView }, Modifier.fillMaxSize())
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { tap ->
                            val point = previewView.meteringPointFactory.createPoint(tap.x, tap.y)
                            camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
                        }
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, factor, _ -> setZoom(zoom * factor) }
                    },
            )
        }
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1f, 2f, 5f).forEach { value ->
                FilterChip(selected = zoom == value, onClick = { setZoom(value) }, label = { Text("${value.toInt()}x") })
            }
        }
        Row {
            listOf(false to "FOTO", true to "VIDEO").forEach { (mode, label) ->
                TextButton(enabled = recording == null, onClick = { video = mode }) {
                    Text(label, color = if (video == mode) Color(0xFFFFD60A) else Color.White)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.size(48.dp))
            Box(
                Modifier
                    .size(74.dp)
                    .border(4.dp, Color.White, CircleShape)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(if (video) Color.Red else Color.White)
                    .clickable { if (video) toggleRecording() else takePhoto() },
                contentAlignment = Alignment.Center,
            ) {
                if (recording != null) Box(Modifier.size(22.dp).background(Color.White))
            }
            IconButton({ front = !front }, enabled = recording == null) {
                Icon(Icons.Rounded.Cameraswitch, "Ganti kamera", tint = Color.White)
            }
        }
    }
}
