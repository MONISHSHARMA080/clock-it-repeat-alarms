package com.coolApps.MultipleAlarmClock.presentation.trigger

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset

private const val PENDING_ALPHA_ACTIVE = 0.36f
private const val PENDING_ALPHA_IDLE = 0.52f
private const val PHRASE_SLIDE_DIVISOR = 3

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TypingPhraseFlow(
	targetPhrase: String,
	input: String,
	isActive: Boolean,
	modifier: Modifier = Modifier,
) {
	val slideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
	val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

	AnimatedContent(
		targetState = targetPhrase,
		transitionSpec = {
			val enter = slideInHorizontally(slideSpec) { w -> w / PHRASE_SLIDE_DIVISOR } + fadeIn(fadeSpec)
			val exit = slideOutHorizontally(slideSpec) { w -> -w / PHRASE_SLIDE_DIVISOR } + fadeOut(fadeSpec)
			enter togetherWith exit
		},
		label = "typingTargetPhrase",
		modifier = modifier.fillMaxWidth(),
	) { phrase ->
		val styledPhrase = buildStyledPhrase(phrase = phrase, input = input, isActive = isActive)
		Text(
			text = styledPhrase,
			style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
			textAlign = TextAlign.Center,
			modifier = Modifier
				.fillMaxWidth()
				.semantics(mergeDescendants = true) { contentDescription = phrase },
		)
	}
}

@Composable
private fun buildStyledPhrase(
	phrase: String,
	input: String,
	isActive: Boolean,
): AnnotatedString {
	val scheme = MaterialTheme.colorScheme
	val matchedStyle = SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)
	val mismatchStyle = SpanStyle(
		color = scheme.onErrorContainer,
		background = scheme.errorContainer,
		fontWeight = FontWeight.Medium,
	)
	val activeStyle = SpanStyle(
		color = scheme.onSurface,
		fontWeight = FontWeight.SemiBold,
		textDecoration = TextDecoration.Underline,
	)
	val pendingStyle = SpanStyle(
		color = scheme.onSurfaceVariant.copy(
			alpha = if (isActive) PENDING_ALPHA_ACTIVE else PENDING_ALPHA_IDLE,
		),
	)

	return buildAnnotatedString {
		phrase.forEachIndexed { index, targetChar ->
			val typedChar = input.getOrNull(index)
			val style = when {
				typedChar != null && typedChar.equals(targetChar, ignoreCase = true) -> matchedStyle
				typedChar != null -> mismatchStyle
				isActive && index == input.length -> activeStyle
				else -> pendingStyle
			}
			withStyle(style) { append(targetChar) }
		}
		if (input.length > phrase.length) {
			withStyle(mismatchStyle) { append(input.substring(phrase.length)) }
		}
	}
}

internal fun matchedPrefixLength(
	target: String,
	input: String,
): Int {
	val limit = minOf(a = target.length, b = input.length)
	var count = 0
	while (count < limit && input[count].equals(target[count], ignoreCase = true)) {
		count++
	}
	return count
}

internal fun hasTypingError(
	target: String,
	input: String,
): Boolean = input.length > target.length ||
	input.indices.any { index -> !input[index].equals(target[index], ignoreCase = true) }

internal fun AlarmRingingUiState.TypingMission.withUpdatedTypingInput(
	capped: String,
): AlarmRingingUiState.TypingMission {
	if (capped == input) return this
	val prevTrimmed = input.trimStart()
	val newTrimmed = capped.trimStart()
	val prevMatched = matchedPrefixLength(target = targetPhrase, input = prevTrimmed)
	val newMatched = matchedPrefixLength(target = targetPhrase, input = newTrimmed)
	val hasPreviousError = hasTypingError(target = targetPhrase, input = prevTrimmed)
	val hasNewError = hasTypingError(target = targetPhrase, input = newTrimmed)
	val isNewError = hasNewError && (!hasPreviousError || newTrimmed.length > prevTrimmed.length)
	return copy(
		input = capped,
		matchedTick = matchedTick + if (newMatched > prevMatched) 1 else 0,
		errorAttemptCount = errorAttemptCount + if (isNewError) 1 else 0,
	)
}
