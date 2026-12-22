package com.example.delilka.data.remote

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("delilka_session_prefs", Context.MODE_PRIVATE)

    private val _sessionExpiredEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpiredEvents: SharedFlow<Unit> = _sessionExpiredEvents.asSharedFlow()

    fun saveSession(session: AuthSessionDto) {
        prefs.edit()
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_USER_NAME, session.userName)
            .putString(KEY_INITIALS, session.initials)
            .putString(KEY_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .apply()
    }

    fun clearSession(emitExpiredEvent: Boolean = true) {
        prefs.edit().clear().apply()
        if (emitExpiredEvent) {
            _sessionExpiredEvents.tryEmit(Unit)
        }
    }

    fun getSession(): AuthSessionDto? {
        val access = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, null) ?: return null
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        return AuthSessionDto(
            userId = userId,
            userName = prefs.getString(KEY_USER_NAME, "") ?: "",
            initials = prefs.getString(KEY_INITIALS, "") ?: "",
            accessToken = access,
            refreshToken = refresh
        )
    }

    companion object {
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_INITIALS = "initials"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
    }
}