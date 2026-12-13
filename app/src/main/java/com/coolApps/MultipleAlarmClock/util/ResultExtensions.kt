package com.coolApps.MultipleAlarmClock.util

inline fun <S, E : Any, R> Result<S, E>.map(transform: (S) -> R): Result<R, E> = when (this) {
	is Result.Success -> Result.Success(transform(value))
	is Result.Failure -> this
}

inline fun <S, E : Any, F : Any> Result<S, E>.mapError(transform: (E) -> F): Result<S, F> = when (this) {
	is Result.Success -> this
	is Result.Failure -> Result.Failure(transform(errorClass))
}

inline fun <S, E : Any, R> Result<S, E>.flatMap(transform: (S) -> Result<R, E>): Result<R, E> = when (this) {
	is Result.Success -> transform(value)
	is Result.Failure -> this
}

inline fun <S, E : Any> Result<S, E>.onSuccess(action: (S) -> Unit): Result<S, E> {
	if (this is Result.Success) action(value)
	return this
}

inline fun <S, E : Any> Result<S, E>.onFailure(action: (E) -> Unit): Result<S, E> {
	if (this is Result.Failure) action(errorClass)
	return this
}

fun <S, E : Any> Result<S, E>.getOrNull(): S? = when (this) {
	is Result.Success -> value
	is Result.Failure -> null
}

fun <S, E : Any> Result<S, E>.errorOrNull(): E? = when (this) {
	is Result.Success -> null
	is Result.Failure -> errorClass
}

inline fun <S, E : Any> Result<S, E>.getOrElse(defaultValue: (E) -> S): S = when (this) {
	is Result.Success -> value
	is Result.Failure -> defaultValue(errorClass)
}
