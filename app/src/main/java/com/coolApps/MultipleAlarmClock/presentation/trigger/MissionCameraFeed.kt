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
import com.coolApps.MultipleAlarmClock.util.Result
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
		CameraSession(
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
		).run(
			context = context,
			lifecycleOwner = lifecycleOwner,
			isFrontCamera = isFrontCamera,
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

private class CameraSession(
	private val createAnalyzer: (isFrontCamera: Boolean) -> CameraAnalyzerSession,
	private val onCameraBound: (Camera?, Boolean) -> Unit,
	private val onSurfaceRequest: (SurfaceRequest?) -> Unit,
	private val onFailed: () -> Unit,
) {
	private data class BoundCamera(
		val camera: Camera,
		val canSwitchCamera: Boolean,
	)

	private var provider: ProcessCameraProvider? = null
	private var analyzerSession: CameraAnalyzerSession? = null
	private var preview: Preview? = null
	private var imageAnalysis: ImageAnalysis? = null

	suspend fun run(
		context: Context,
		lifecycleOwner: LifecycleOwner,
		isFrontCamera: Boolean,
		analyzerDispatcher: CoroutineDispatcher = Dispatchers.Default,
	) {
		val analysisExecutor = Executors.newSingleThreadExecutor()
		try {
			val startResult = startCameraSession(
				context = context,
				lifecycleOwner = lifecycleOwner,
				isFrontCamera = isFrontCamera,
				analyzerDispatcher = analyzerDispatcher,
				analysisExecutor = analysisExecutor,
			)
			when (startResult) {
				is Result.Success -> {
					onCameraBound(startResult.value.camera, startResult.value.canSwitchCamera)
					awaitCancellation()
				}
				is Result.Failure -> reportFailure(startResult.errorClass)
			}
		} finally {
			cleanup(analysisExecutor)
		}
	}

	private suspend fun startCameraSession(
		context: Context,
		lifecycleOwner: LifecycleOwner,
		isFrontCamera: Boolean,
		analyzerDispatcher: CoroutineDispatcher,
		analysisExecutor: ExecutorService,
	): Result<BoundCamera, CameraSessionError> = try {
		bindResolvedCamera(
			context = context,
			lifecycleOwner = lifecycleOwner,
			isFrontCamera = isFrontCamera,
			analyzerDispatcher = analyzerDispatcher,
			analysisExecutor = analysisExecutor,
		)
	} catch (e: CancellationException) {
		throw e
	} catch (e: SecurityException) {
		Result.Failure(CameraSessionError.PermissionDenied(e))
	} catch (e: CameraUnavailableException) {
		Result.Failure(CameraSessionError.CameraUnavailable(e))
	} catch (e: InitializationException) {
		Result.Failure(CameraSessionError.InitializationFailed(e))
	} catch (e: ExecutionException) {
		Result.Failure(CameraSessionError.ExecutionFailed(e))
	} catch (e: IllegalStateException) {
		Result.Failure(CameraSessionError.InvalidState(e))
	} catch (e: IllegalArgumentException) {
		Result.Failure(CameraSessionError.InvalidArgument(e))
	} catch (e: MlKitException) {
		Result.Failure(CameraSessionError.MlKitFailed(e))
	} catch (e: UnsatisfiedLinkError) {
		Result.Failure(CameraSessionError.NativeLibraryMissing(e))
	}

	private suspend fun bindResolvedCamera(
		context: Context,
		lifecycleOwner: LifecycleOwner,
		isFrontCamera: Boolean,
		analyzerDispatcher: CoroutineDispatcher,
		analysisExecutor: ExecutorService,
	): Result<BoundCamera, CameraSessionError> {
		val cameraProvider = ProcessCameraProvider.awaitInstance(context)
		provider = cameraProvider
		val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
		val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
		return when (val resolved = resolveFrontCamera(preferFront = isFrontCamera, hasFront = hasFront, hasBack = hasBack)) {
			is Result.Failure -> resolved
			is Result.Success -> {
				val createdAnalyzer = withContext(analyzerDispatcher) { createAnalyzer(resolved.value) }
				analyzerSession = createdAnalyzer
				val camera = bindUseCases(
					cameraProvider = cameraProvider,
					lifecycleOwner = lifecycleOwner,
					isFrontCamera = resolved.value,
					analyzer = createdAnalyzer.analyzer,
					executor = analysisExecutor,
				)
				Result.Success(BoundCamera(camera = camera, canSwitchCamera = hasFront && hasBack))
			}
		}
	}

	private fun bindUseCases(
		cameraProvider: ProcessCameraProvider,
		lifecycleOwner: LifecycleOwner,
		isFrontCamera: Boolean,
		analyzer: ImageAnalysis.Analyzer,
		executor: ExecutorService,
	): Camera {
		val selector = if (isFrontCamera) {
			CameraSelector.DEFAULT_FRONT_CAMERA
		} else {
			CameraSelector.DEFAULT_BACK_CAMERA
		}
		val resolutionSelector = ResolutionSelector.Builder()
			.setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
			.build()
		val previewUseCase = Preview.Builder()
			.setResolutionSelector(resolutionSelector)
			.build()
			.apply { setSurfaceProvider { request -> onSurfaceRequest(request) } }
		preview = previewUseCase
		val analysisUseCase = ImageAnalysis.Builder()
			.setResolutionSelector(resolutionSelector)
			.setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
			.build()
			.apply { setAnalyzer(executor, analyzer) }
		imageAnalysis = analysisUseCase
		cameraProvider.unbindAll()
		return cameraProvider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, analysisUseCase)
	}

	private fun cleanup(analysisExecutor: ExecutorService) {
		onCameraBound(null, false)
		onSurfaceRequest(null)
		preview?.setSurfaceProvider(null)
		imageAnalysis?.clearAnalyzer()
		provider?.unbindAll()
		analyzerSession?.let { activeSession -> analysisExecutor.execute(activeSession.release) }
		analysisExecutor.shutdown()
	}

	private fun reportFailure(error: CameraSessionError) {
		val detail = error.cause?.let { "${it.javaClass.simpleName}: ${it.message.orEmpty()}" }
			?: error.javaClass.simpleName
		logD("[MissionCameraFeed] Camera failure ($detail)")
		onFailed()
	}
}

private fun resolveFrontCamera(
	preferFront: Boolean,
	hasFront: Boolean,
	hasBack: Boolean,
): Result<Boolean, CameraSessionError> = when {
	preferFront && hasFront -> Result.Success(true)
	!preferFront && hasBack -> Result.Success(false)
	hasFront -> Result.Success(true)
	hasBack -> Result.Success(false)
	else -> Result.Failure(CameraSessionError.NoCameraAvailable)
}
