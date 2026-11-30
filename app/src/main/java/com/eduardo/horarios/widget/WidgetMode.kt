package com.eduardo.horarios.widget

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.eduardo.horarios.pro.Pro

/**
 * Modo de visualización del widget:
 * - TODAY: solo las actividades de hoy (gratis)
 * - TODAY_TOMORROW: hoy + mañana (Pro)
 * - WEEK: semana completa resumida (Pro)
 */
enum class WidgetMode {
    TODAY, TODAY_TOMORROW, WEEK;

    fun next(): WidgetMode = when (this) {
        TODAY -> TODAY_TOMORROW
        TODAY_TOMORROW -> WEEK
        WEEK -> TODAY
    }

    fun label(context: Context): String = when (this) {
        TODAY -> "Hoy"
        TODAY_TOMORROW -> "Hoy+Mañana"
        WEEK -> "Semana"
    }

    companion object {
        val KEY = stringPreferencesKey("widget_mode")

        fun fromString(s: String?): WidgetMode = when (s) {
            "TODAY_TOMORROW" -> TODAY_TOMORROW
            "WEEK" -> WEEK
            else -> TODAY
        }
    }
}

/**
 * Callback para Glance: al pulsar el botón de modo en el widget,
 * cambia al siguiente modo (si tiene Pro; si no, vuelve a TODAY).
 */
class ToggleWidgetModeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        updateAppWidgetState(context, glanceId) { prefs ->
            val current = WidgetMode.fromString(prefs[WidgetMode.KEY])
            val next = current.next()
            // Sin Pro, solo se permite TODAY
            val effective = if (!Pro.isActive && next != WidgetMode.TODAY) WidgetMode.TODAY else next
            prefs[WidgetMode.KEY] = effective.name
        }
        HorariosWidget().update(context, glanceId)
    }
}
