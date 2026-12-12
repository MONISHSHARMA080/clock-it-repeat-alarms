package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.content.Context
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraUnavailableException
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.InitializationException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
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
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.coolApps.MultipleAlarmClock.util.logD
import com.google.mlkit.common.MlKitException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private data class CameraSessionCallbacks(
	val createAnalyzer: (isFrontCamera: Boolean) -> CameraAnalyzerSession,
	val onCameraBound: (Camera?, Boolean) -> Unit,
	val onSurfaceRequest: (SurfaceRequest?) -> Unit,
	val onFailed: () -> Unit,
)

@Composable
internal fun MissionCameraFeed(
	isFrontCamera: Boolean,
	createAnalyzer: (isFrontCamera: Boolean) -> CameraAnalyzerSession,
	onCameraFailure: () -> Unit,
	modifier: Modifier = Modifier,
	isTorchEnabled: Boolean = false,
	onHasFlashUnitChange: (Boolean) -> Unit = {},
	onCanSwitchCameraChange: (Boolean) -> Unit = {},
) {
	val context = LocalContext.current
	val lifecycleOwner = LocalLifecycleOwner.current
	val latestCreateAnalyzer by rememberUpdatedState(createAnalyzer)
	val latestOnHasFlashUnit by rememberUpdatedState(onHasFlashUnitChange)
	val latestOnCanSwitchCamera by rememberUpdatedState(onCanSwitchCameraChange)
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

	LaunchedEffect(key1 = context, key2 = lifecycleOwner, key3 = isFrontCamera) {
		runCameraSession(
			context = context,
			lifecycleOwner = lifecycleOwner,
			isFrontCamera = isFrontCamera,
			callbacks = CameraSessionCallbacks(
				createAnalyzer = { isActualFront -> latestCreateAnalyzer(isActualFront) },
				onCameraBound = { camera, canSwitch ->
					boundCamera = camera
					if (camera != null) {
						latestOnHasFlashUnit(camera.cameraInfo.hasFlashUnit())
						latestOnCanSwitchCamera(canSwitch)
					}
				},
				onSurfaceRequest = { request -> surfaceRequest = request },
				onFailed = { latestOnFailed() },
			),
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
	isFrontCamera: Boolean,
	callbacks: CameraSessionCallbacks,
	analyzerDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
	val analysisExecutor = Executors.newSingleThreadExecutor()
	var provider: ProcessCameraProvider? = null
	var session: CameraAnalyzerSession? = null
	var bound: Triple<Camera, Preview, ImageAnalysis>? = null
	try {
		val cameraProvider = ProcessCameraProvider.awaitInstance(context)
		provider = cameraProvider
		val started = startCameraSession(
			cameraProvider = cameraProvider,
			lifecycleOwner = lifecycleOwner,
			isFrontCamera = isFrontCamera,
			callbacks = callbacks,
			analysisExecutor = analysisExecutor,
			analyzerDispatcher = analyzerDispatcher,
		)
		session = started.first
		bound = started.second
		awaitCancellation()
	} catch (e: CancellationException) {
		throw e
	} catch (e: SecurityException) {
		reportCameraFailure(e, callbacks.onFailed)
	} catch (e: CameraUnavailableException) {
		reportCameraFailure(e, callbacks.onFailed)
	} catch (e: InitializationException) {
		reportCameraFailure(e, callbacks.onFailed)
	} catch (e: ExecutionException) {
		reportCameraFailure(e, callbacks.onFailed)
	} catch (e: IllegalStateException) {
		reportCameraFailure(e, callbacks.onFailed)
	} catch (e: IllegalArgumentException) {
		reportCameraFailure(e, callbacks.onFailed)
	} catch (e: MlKitException) {
		reportCameraFailure(e, callbacks.onFailed)
	} catch (e: UnsatisfiedLinkError) {
		reportCameraFailure(e, callbacks.onFailed)
	} finally {
		cleanupCameraSession(
			callbacks = callbacks,
			provider = provider,
			bound = bound,
			session = session,
			analysisExecutor = analysisExecutor,
		)
	}
}

private suspend fun startCameraSession(
	cameraProvider: ProcessCameraProvider,
	lifecycleOwner: LifecycleOwner,
	isFrontCamera: Boolean,
	callbacks: CameraSessionCallbacks,
	analysisExecutor: ExecutorService,
	analyzerDispatcher: CoroutineDispatcher,
): Pair<CameraAnalyzerSession, Triple<Camera, Preview, ImageAnalysis>> {
	val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
	val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
	val isActualFront = resolveFrontCamera(preferFront = isFrontCamera, hasFront = hasFront, hasBack = hasBack)
	val analyzerSession = withContext(analyzerDispatcher) {
		callbacks.createAnalyzer(isActualFront)
	}
	val boundUseCases = bindCameraUseCases(
		cameraProvider = cameraProvider,
		lifecycleOwner = lifecycleOwner,
		selector = cameraSelectorFor(isFrontCamera = isActualFront),
		analyzer = analyzerSession.analyzer,
		executor = analysisExecutor,
		onSurfaceRequest = callbacks.onSurfaceRequest,
	)
	callbacks.onCameraBound(boundUseCases.first, hasFront && hasBack)
	return analyzerSession to boundUseCases
}

private fun cleanupCameraSession(
	callbacks: CameraSessionCallbacks,
	provider: ProcessCameraProvider?,
	bound: Triple<Camera, Preview, ImageAnalysis>?,
	session: CameraAnalyzerSession?,
	analysisExecutor: ExecutorService,
) {
	callbacks.onCameraBound(null, false)
	callbacks.onSurfaceRequest(null)
	bound?.let { (_, preview, imageAnalysis) ->
		preview.setSurfaceProvider(null)
		imageAnalysis.clearAnalyzer()
	}
	provider?.unbindAll()
	if (session != null) {
		analysisExecutor.execute(session.release)
	}
	analysisExecutor.shutdown()
}

private fun resolveFrontCamera(
	preferFront: Boolean,
	hasFront: Boolean,
	hasBack: Boolean,
): Boolean = when {
	preferFront && hasFront -> true
	!preferFront && hasBack -> false
	hasFront -> true
	hasBack -> false
	else -> throw IllegalArgumentException("No camera available on this device")
}

private fun cameraSelectorFor(isFrontCamera: Boolean): CameraSelector =
	if (isFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA

private fun reportCameraFailure(
	error: Throwable,
	onFailed: () -> Unit,
) {
	logD("[MissionCameraFeed] Camera failure (${error.javaClass.simpleName}): ${error.message.orEmpty()}")
	onFailed()
}

private fun bindCameraUseCases(
	cameraProvider: ProcessCameraProvider,
	lifecycleOwner: LifecycleOwner,
	selector: CameraSelector,
	analyzer: ImageAnalysis.Analyzer,
	executor: ExecutorService,
	onSurfaceRequest: (SurfaceRequest) -> Unit,
): Triple<Camera, Preview, ImageAnalysis> {
	val resolutionSelector = ResolutionSelector.Builder()
		.setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
		.build()
	val preview = Preview.Builder()
		.setResolutionSelector(resolutionSelector)
		.build()
		.apply {
			setSurfaceProvider { request -> onSurfaceRequest(request) }
		}
	val imageAnalysis = ImageAnalysis.Builder()
		.setResolutionSelector(resolutionSelector)
		.setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
		.build()
		.apply { setAnalyzer(executor, analyzer) }
	cameraProvider.unbindAll()
	val camera = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
	return Triple(camera, preview, imageAnalysis)
}
