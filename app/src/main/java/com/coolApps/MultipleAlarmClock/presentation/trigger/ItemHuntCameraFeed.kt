package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.content.Context
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.coolApps.MultipleAlarmClock.data.mission.ItemHuntFrameAnalyzer
import com.coolApps.MultipleAlarmClock.domain.mission.DetectedLabel
import com.coolApps.MultipleAlarmClock.presentation.logD
import androidx.camera.core.CameraUnavailableException
import androidx.camera.core.InitializationException
import kotlinx.coroutines.CancellationException
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.awaitCancellation
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@Composable
internal fun ItemHuntCameraFeed(
	isTorchEnabled: Boolean,
	onHasFlashUnitChange: (Boolean) -> Unit,
	onLabelsDetect: (List<DetectedLabel>) -> Unit,
	onCameraFailure: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val context = LocalContext.current
	val lifecycleOwner = LocalLifecycleOwner.current
	val latestOnHasFlashUnit by rememberUpdatedState(onHasFlashUnitChange)
	val latestOnLabels by rememberUpdatedState(onLabelsDetect)
	val latestOnFailed by rememberUpdatedState(onCameraFailure)

	var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
	var boundCamera by remember { mutableStateOf<Camera?>(null) }

	DisposableEffect(key1 = boundCamera, key2 = isTorchEnabled) {
		val camera = boundCamera
		if (camera != null && camera.cameraInfo.hasFlashUnit()) {
			camera.cameraControl.enableTorch(isTorchEnabled)
		}
		onDispose {}
	}

	LaunchedEffect(key1 = context, key2 = lifecycleOwner) {
		runCameraSession(
			context = context,
			lifecycleOwner = lifecycleOwner,
			onCameraBound = { camera ->
				boundCamera = camera
				if (camera != null) latestOnHasFlashUnit(camera.cameraInfo.hasFlashUnit())
			},
			onSurfaceRequest = { request -> surfaceRequest = request },
			onLabels = { labels -> latestOnLabels(labels) },
			onFailed = { latestOnFailed() },
		)
	}

	Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
		surfaceRequest?.let { request ->
			CameraXViewfinder(
				surfaceRequest = request,
				contentScale = ContentScale.Crop,
				modifier = Modifier.fillMaxSize(),
			)
		}
	}
}

private suspend fun runCameraSession(
	context: Context,
	lifecycleOwner: LifecycleOwner,
	onCameraBound: (Camera?) -> Unit,
	onSurfaceRequest: (SurfaceRequest?) -> Unit,
	onLabels: (List<DetectedLabel>) -> Unit,
	onFailed: () -> Unit,
) {
	val mainExecutor = ContextCompat.getMainExecutor(context)
	val analysisExecutor = Executors.newSingleThreadExecutor()
	val analyzer = ItemHuntFrameAnalyzer(
		onLabelsDetected = { labels -> mainExecutor.execute { onLabels(labels) } },
		onLabelerFailure = { mainExecutor.execute { onFailed() } },
	)
	var provider: ProcessCameraProvider? = null
	try {
		val cameraProvider = ProcessCameraProvider.awaitInstance(context)
		provider = cameraProvider
		val camera = bindCameraUseCases(
			cameraProvider = cameraProvider,
			lifecycleOwner = lifecycleOwner,
			analyzer = analyzer,
			executor = analysisExecutor,
			onSurfaceRequest = onSurfaceRequest,
		)
		onCameraBound(camera)
		awaitCancellation()
	} catch (e: CancellationException) {
		throw e
	} catch (e: SecurityException) {
		reportCameraFailure(e, onFailed)
	} catch (e: CameraUnavailableException) {
		reportCameraFailure(e, onFailed)
	} catch (e: InitializationException) {
		reportCameraFailure(e, onFailed)
	} catch (e: ExecutionException) {
		reportCameraFailure(e, onFailed)
	} catch (e: IllegalStateException) {
		reportCameraFailure(e, onFailed)
	} catch (e: IllegalArgumentException) {
		reportCameraFailure(e, onFailed)
	} finally {
		onCameraBound(null)
		onSurfaceRequest(null)
		provider?.unbindAll()
		analysisExecutor.execute(analyzer::release)
		analysisExecutor.shutdown()
	}
}

private fun reportCameraFailure(
	error: Throwable,
	onFailed: () -> Unit,
) {
	logD("[ItemHuntCameraFeed] Camera failure (${error.javaClass.simpleName}): ${error.message.orEmpty()}")
	onFailed()
}

private fun bindCameraUseCases(
	cameraProvider: ProcessCameraProvider,
	lifecycleOwner: LifecycleOwner,
	analyzer: ImageAnalysis.Analyzer,
	executor: ExecutorService,
	onSurfaceRequest: (SurfaceRequest) -> Unit,
): Camera {
	val preview = Preview.Builder().build().apply {
		setSurfaceProvider { request -> onSurfaceRequest(request) }
	}
	val imageAnalysis = ImageAnalysis.Builder()
		.setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
		.build()
		.apply { setAnalyzer(executor, analyzer) }
	val selector = when {
		cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
		cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
		else -> throw IllegalArgumentException("No camera available on this device")
	}
	cameraProvider.unbindAll()
	return cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
}
