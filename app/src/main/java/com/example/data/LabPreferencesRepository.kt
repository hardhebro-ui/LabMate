package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.PtInrCalculator
import com.example.domain.PtInputSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.labDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lab_metric_preferences"
)

data class PersistedLabState(
    val controlPt: String = PtInrCalculator.DEFAULT_CONTROL_PT_TEXT,
    val isiValue: String = PtInrCalculator.DEFAULT_ISI_TEXT,
    val patientPt: String = "",
    val ptInputSource: PtInputSource = PtInputSource.NONE,
    val timerIsRunning: Boolean = false,
    val timerStartNanos: Long = 0L,
    val timerCapturedMillis: Long = 0L,
    val darkThemeOverride: Boolean? = null,
)

interface LabPreferencesStore {
    val stateFlow: Flow<PersistedLabState>
    suspend fun readInitial(): PersistedLabState
    suspend fun saveControlPt(value: String)
    suspend fun saveIsiValue(value: String)
    suspend fun savePatientPt(value: String, source: PtInputSource)
    suspend fun saveTimerRunning(startNanos: Long)
    suspend fun saveTimerStopped(capturedMillis: Long, patientPtText: String)
    suspend fun saveTimerReset(clearPatientPt: Boolean)
    suspend fun saveDarkThemeOverride(darkTheme: Boolean?)
    suspend fun restoreDefaultCalibration()
}

class LabPreferencesRepository(
    private val context: Context,
) : LabPreferencesStore {

    private object Keys {
        val CONTROL_PT = stringPreferencesKey("control_pt")
        val ISI_VALUE = stringPreferencesKey("isi_value")
        val PATIENT_PT = stringPreferencesKey("patient_pt")
        val PT_SOURCE = stringPreferencesKey("pt_input_source")
        val TIMER_IS_RUNNING = booleanPreferencesKey("timer_is_running")
        val TIMER_START_NANOS = longPreferencesKey("timer_start_nanos")
        val TIMER_CAPTURED_MILLIS = longPreferencesKey("timer_captured_millis")
        val DARK_THEME_OVERRIDE = stringPreferencesKey("dark_theme_override")
    }

    override val stateFlow: Flow<PersistedLabState> = context.labDataStore.data.map { prefs ->
        val sourceName = prefs[Keys.PT_SOURCE]
        val parsedSource = PtInputSource.entries.firstOrNull { it.name == sourceName }
            ?: PtInputSource.NONE
        val darkOverride = when (prefs[Keys.DARK_THEME_OVERRIDE]) {
            "DARK" -> true
            "LIGHT" -> false
            else -> null
        }

        PersistedLabState(
            controlPt = prefs[Keys.CONTROL_PT] ?: PtInrCalculator.DEFAULT_CONTROL_PT_TEXT,
            isiValue = prefs[Keys.ISI_VALUE] ?: PtInrCalculator.DEFAULT_ISI_TEXT,
            patientPt = prefs[Keys.PATIENT_PT] ?: "",
            ptInputSource = parsedSource,
            timerIsRunning = prefs[Keys.TIMER_IS_RUNNING] ?: false,
            timerStartNanos = prefs[Keys.TIMER_START_NANOS] ?: 0L,
            timerCapturedMillis = prefs[Keys.TIMER_CAPTURED_MILLIS] ?: 0L,
            darkThemeOverride = darkOverride,
        )
    }

    override suspend fun readInitial(): PersistedLabState = stateFlow.first()

    override suspend fun saveControlPt(value: String) {
        context.labDataStore.edit { it[Keys.CONTROL_PT] = value }
    }

    override suspend fun saveIsiValue(value: String) {
        context.labDataStore.edit { it[Keys.ISI_VALUE] = value }
    }

    override suspend fun savePatientPt(value: String, source: PtInputSource) {
        context.labDataStore.edit { prefs ->
            prefs[Keys.PATIENT_PT] = value
            prefs[Keys.PT_SOURCE] = source.name
        }
    }

    override suspend fun saveTimerRunning(startNanos: Long) {
        context.labDataStore.edit { prefs ->
            prefs[Keys.TIMER_IS_RUNNING] = true
            prefs[Keys.TIMER_START_NANOS] = startNanos
            prefs[Keys.TIMER_CAPTURED_MILLIS] = 0L
        }
    }

    override suspend fun saveTimerStopped(capturedMillis: Long, patientPtText: String) {
        context.labDataStore.edit { prefs ->
            prefs[Keys.TIMER_IS_RUNNING] = false
            prefs[Keys.TIMER_START_NANOS] = 0L
            prefs[Keys.TIMER_CAPTURED_MILLIS] = capturedMillis
            prefs[Keys.PATIENT_PT] = patientPtText
            prefs[Keys.PT_SOURCE] = PtInputSource.STOPWATCH.name
        }
    }

    override suspend fun saveTimerReset(clearPatientPt: Boolean) {
        context.labDataStore.edit { prefs ->
            prefs[Keys.TIMER_IS_RUNNING] = false
            prefs[Keys.TIMER_START_NANOS] = 0L
            prefs[Keys.TIMER_CAPTURED_MILLIS] = 0L
            if (clearPatientPt) {
                prefs[Keys.PATIENT_PT] = ""
                prefs[Keys.PT_SOURCE] = PtInputSource.NONE.name
            }
        }
    }

    override suspend fun saveDarkThemeOverride(darkTheme: Boolean?) {
        context.labDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME_OVERRIDE] = when (darkTheme) {
                true -> "DARK"
                false -> "LIGHT"
                null -> "SYSTEM"
            }
        }
    }

    override suspend fun restoreDefaultCalibration() {
        context.labDataStore.edit { prefs ->
            prefs[Keys.CONTROL_PT] = PtInrCalculator.DEFAULT_CONTROL_PT_TEXT
            prefs[Keys.ISI_VALUE] = PtInrCalculator.DEFAULT_ISI_TEXT
        }
    }
}
