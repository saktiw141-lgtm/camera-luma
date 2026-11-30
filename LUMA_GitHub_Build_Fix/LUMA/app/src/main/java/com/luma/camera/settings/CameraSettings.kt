package com.luma.camera.settings

import android.content.Context
import com.luma.camera.filters.FilterPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small SharedPreferences-backed settings store exposed as StateFlows. */
class CameraSettings(context: Context) {
    private val prefs = context.getSharedPreferences("luma_settings", Context.MODE_PRIVATE)

    private val _gridEnabled = MutableStateFlow(prefs.getBoolean(KEY_GRID, true))
    val gridEnabled: StateFlow<Boolean> = _gridEnabled.asStateFlow()

    private val _keepOriginals = MutableStateFlow(prefs.getBoolean(KEY_KEEP_ORIGINALS, true))
    val keepOriginals: StateFlow<Boolean> = _keepOriginals.asStateFlow()

    private val _filter = MutableStateFlow(
        FilterPreset.fromName(prefs.getString(KEY_FILTER, null))
    )
    val filter: StateFlow<FilterPreset> = _filter.asStateFlow()

    private val _intensity = MutableStateFlow(prefs.getFloat(KEY_INTENSITY, 1f).coerceIn(0f, 1f))
    val intensity: StateFlow<Float> = _intensity.asStateFlow()

    fun setGridEnabled(value: Boolean) {
        _gridEnabled.value = value
        prefs.edit().putBoolean(KEY_GRID, value).apply()
    }

    fun setKeepOriginals(value: Boolean) {
        _keepOriginals.value = value
        prefs.edit().putBoolean(KEY_KEEP_ORIGINALS, value).apply()
    }

    fun setFilter(value: FilterPreset) {
        _filter.value = value
        prefs.edit().putString(KEY_FILTER, value.name).apply()
    }

    fun setIntensity(value: Float) {
        val v = value.coerceIn(0f, 1f)
        _intensity.value = v
        prefs.edit().putFloat(KEY_INTENSITY, v).apply()
    }

    private companion object {
        const val KEY_GRID = "grid"
        const val KEY_KEEP_ORIGINALS = "keep_originals"
        const val KEY_FILTER = "filter"
        const val KEY_INTENSITY = "intensity"
    }
}
