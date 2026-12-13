package com.coolApps.MultipleAlarmClock.util

import android.app.Activity
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewException
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.model.ReviewErrorCode
import kotlinx.coroutines.CancellationException

sealed interface InAppReviewError {
	val errorCode: Int?
	val statusCode: Int?
	val status: String?
	val message: String
	val cause: Throwable

	data class Transient(
		override val errorCode: Int,
		override val statusCode: Int,
		override val status: String,
		override val message: String,
		override val cause: Throwable,
	) : InAppReviewError

	data class ReviewFailed(
		override val errorCode: Int,
		override val statusCode: Int,
		override val status: String,
		override val message: String,
		override val cause: Throwable,
	) : InAppReviewError

	data class InvalidState(
		override val message: String,
		override val cause: Throwable,
	) : InAppReviewError {
		override val errorCode: Int? = null
		override val statusCode: Int? = null
		override val status: String? = null
	}
}

suspend fun ReviewManager.requestReviewResult(): Result<ReviewInfo, InAppReviewError> =
	executeReviewBoundary { requestReview() }

suspend fun ReviewManager.launchReviewResult(
	activity: Activity,
	reviewInfo: ReviewInfo,
): Result<Unit, InAppReviewError> = executeReviewBoundary {
	launchReview(activity, reviewInfo)
}

private inline fun <T> executeReviewBoundary(block: () -> T): Result<T, InAppReviewError> = try {
	Result.Success(block())
} catch (e: CancellationException) {
	throw e
} catch (e: ReviewException) {
	Result.Failure(e.toInAppReviewError())
} catch (e: IllegalStateException) {
	Result.Failure(
		InAppReviewError.InvalidState(
			message = e.message.orEmpty(),
			cause = e,
		),
	)
}

private fun ReviewException.toInAppReviewError(): InAppReviewError =
	if (errorCode == ReviewErrorCode.INTERNAL_ERROR) {
		InAppReviewError.Transient(
			errorCode = errorCode,
			statusCode = statusCode,
			status = status.toString(),
			message = message.orEmpty(),
			cause = this,
		)
	} else {
		InAppReviewError.ReviewFailed(
			errorCode = errorCode,
			statusCode = statusCode,
			status = status.toString(),
			message = message.orEmpty(),
			cause = this,
		)
	}
