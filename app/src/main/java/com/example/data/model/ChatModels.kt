package com.example.data.model

enum class MessageRole {
    USER,
    MODEL
}

sealed interface UserSession {
    data object Guest : UserSession
    data class SignedIn(
        val uid: String,
        val displayName: String,
        val email: String,
        val photoUrl: String?
    ) : UserSession
}

data class UiConversation(
    val id: String,
    val title: String,
    val updatedAtMillis: Long,
    val createdAtMillis: Long,
    val isCloudSynced: Boolean
)

data class UiMessage(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val text: String,
    val localImagePath: String? = null,
    val hasImage: Boolean = false,
    val imageCaption: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val isGeneratingImage: Boolean = false,
    val isError: Boolean = false,
    val isRefusal: Boolean = false,
    val weatherSnapshot: WeatherSnapshot? = null
)

data class WeatherSnapshot(
    val cityName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val conditionAr: String,
    val weatherCode: Int,
    val latitude: Double,
    val longitude: Double,
    val isDay: Boolean
)

sealed interface WeatherUiState {
    data object Idle : WeatherUiState
    data object PermissionRequired : WeatherUiState
    data object Loading : WeatherUiState
    data class Success(val snapshot: WeatherSnapshot) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}
