package com.maverick.remote

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors

/**
 * Skener: cela kamera, zatamnjena osim kvadrata u sredini, sa diskretno "disucim" uglovima.
 * Cim prepozna Maverick QR kod sa TV-a, zavibrira i javlja [onTv].
 */
@Composable
fun ScanScreen(onTv: (Tv) -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    Box(Modifier.fillMaxSize()) {
        if (granted) Camera(onTv) else {
            Box(Modifier.fillMaxSize().remoteBackground())
            androidx.compose.runtime.LaunchedEffect(Unit) { ask.launch(Manifest.permission.CAMERA) }
        }
        Overlay(granted) { ask.launch(Manifest.permission.CAMERA) }
    }
}

@Composable
private fun Camera(onTv: (Tv) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var done by remember { mutableStateOf(false) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        val reader = QRCodeReader()
        val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(com.google.zxing.BarcodeFormat.QR_CODE))
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build(),
                )
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(executor) { img ->
                try {
                    if (!done) {
                        val plane = img.planes[0]
                        val buf = plane.buffer
                        val data = ByteArray(buf.remaining()).also { buf.get(it) }
                        val src = PlanarYUVLuminanceSource(data, plane.rowStride, img.height, 0, 0, img.width, img.height, false)
                        val text = runCatching { reader.decode(BinaryBitmap(HybridBinarizer(src)), hints).text }.getOrNull()
                        reader.reset()
                        val tv = text?.let { Tv.parse(it) }
                        if (tv != null && !done) {
                            done = true
                            view.post {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                onTv(tv)
                            }
                        }
                    }
                } finally {
                    img.close()
                }
            }
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { future.get().unbindAll() }
            executor.shutdown()
        }
    }
    AndroidView({ previewView }, Modifier.fillMaxSize())
}

@Composable
private fun Overlay(granted: Boolean, onAsk: () -> Unit) {
    val breathe = rememberInfiniteTransition(label = "b").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "v")
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                val side = size.width * 0.66f
                val tl = Offset((size.width - side) / 2, size.height * 0.42f - side / 2)
                drawRect(Color(0xCC0F1215))
                drawRoundRect(Color.Black, tl, GSize(side, side), CornerRadius(34.dp.toPx()), blendMode = BlendMode.Clear)
                // Uglovi okvira
                val b = breathe.value
                val g = 6.dp.toPx() + 4.dp.toPx() * b
                val l = 34.dp.toPx()
                val r = 30.dp.toPx()
                val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                val c = Color.White.copy(alpha = 0.75f + 0.25f * b)
                val x0 = tl.x - g; val y0 = tl.y - g
                val x1 = tl.x + side + g; val y1 = tl.y + side + g
                for ((cx, cy, sx, sy) in listOf(
                    floatArrayOf(x0, y0, 1f, 1f), floatArrayOf(x1, y0, -1f, 1f),
                    floatArrayOf(x0, y1, 1f, -1f), floatArrayOf(x1, y1, -1f, -1f),
                ).map { listOf(it[0], it[1], it[2], it[3]) }) {
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(cx, cy + sy * l)
                        lineTo(cx, cy + sy * r)
                        quadraticTo(cx, cy, cx + sx * r, cy)
                        lineTo(cx + sx * l, cy)
                    }
                    drawPath(path, c, style = stroke)
                }
                drawContent()
            },
    ) {
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(top = 40.dp, start = 32.dp, end = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText("SKENIRAJ QR KOD", style = TextStyle(Color.White, 20.sp, FontWeight.Bold, letterSpacing = 1.2.sp))
            Spacer(Modifier.height(8.dp))
            BasicText(
                "Na TV-u otvori dock i izaberi Daljinski (QR). Ako ga nema, uključi ga u Podešavanja → Izgled → Dock. Telefon i TV moraju biti na istoj Wi-Fi mreži.",
                style = TextStyle(Color.White.copy(alpha = 0.62f), 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center),
            )
        }
        if (!granted) {
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BasicText("Potrebna je kamera za skeniranje.", style = TextStyle(Color.White.copy(alpha = 0.7f), 14.sp))
                RemoteKey(RoundedCornerShape(50), onDown = {}, onUp = onAsk, modifier = Modifier.size(220.dp, 60.dp)) {
                    BasicText("DOZVOLI KAMERU", style = TextStyle(Color.White, 15.sp, FontWeight.SemiBold, letterSpacing = 1.sp))
                }
            }
        }
    }
}
