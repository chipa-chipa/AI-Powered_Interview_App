package com.example.hitechsquadapp

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.example.hitechsquadapp.util.dataStore

class UserPreferences(private val context: Context) {

    companion object {
        private val EMAIL_KEY = stringPreferencesKey("user_email")
    }

    suspend fun saveEmail(email: String) {
        context.dataStore.edit { preferences ->
            preferences[EMAIL_KEY] = email
        }
    }

    suspend fun getEmail(): String? {
        return context.dataStore.data
            .map { preferences -> preferences[EMAIL_KEY] }
            .first()
    }

    fun clear() {
        TODO("Not yet implemented")
    }
}
