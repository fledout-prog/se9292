package com.example.capturetrigger.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.counterDataStore by preferencesDataStore(name = "counter_store")

class CounterRepository(private val context: Context) {

    companion object {
        private val PHOTO_COUNTER = longPreferencesKey("photo_counter")
    }

    suspend fun getCurrentCounter(): Long {
        val prefs = context.counterDataStore.data.first()
        return prefs[PHOTO_COUNTER] ?: 0L
    }

    suspend fun getNextCounterValueForCommittedCapture(): Long {
        return getCurrentCounter() + 1
    }

    suspend fun commitCounter(value: Long) {
        context.counterDataStore.edit { prefs ->
            prefs[PHOTO_COUNTER] = value
        }
    }
}