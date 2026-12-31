package com.dynamicisland.app

import android.content.Context
import android.content.SharedPreferences

class IslandPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    var capsuleWidthDp: Int
        get() = prefs.getInt(KEY_WIDTH_DP, 136).coerceIn(108, 212)
        set(value) = prefs.edit().putInt(KEY_WIDTH_DP, value.coerceIn(108, 212)).apply()

    var capsuleHeightDp: Int
        get() = prefs.getInt(KEY_HEIGHT_DP, 34).coerceIn(28, 46)
        set(value) = prefs.edit().putInt(KEY_HEIGHT_DP, value.coerceIn(28, 46)).apply()

    var capsuleOffsetYDp: Int
        get() = prefs.getInt(KEY_OFFSET_Y_DP, 6).coerceIn(0, 44)
        set(value) = prefs.edit().putInt(KEY_OFFSET_Y_DP, value.coerceIn(0, 44)).apply()

    var capsulePosition: String
        get() = prefs.getString(KEY_POSITION, POS_CENTER) ?: POS_CENTER
        set(value) = prefs.edit().putString(KEY_POSITION, value).apply()

    var secondaryCallEnabled: Boolean
        get() = prefs.getBoolean(KEY_SECONDARY_CALL, true)
        set(value) = prefs.edit().putBoolean(KEY_SECONDARY_CALL, value).apply()

    var handGripMode: String
        get() = prefs.getString(KEY_HAND_GRIP, GRIP_RIGHT) ?: GRIP_RIGHT
        set(value) = prefs.edit().putString(KEY_HAND_GRIP, value).apply()

    var lastDetectedSide: String
        get() = prefs.getString(KEY_LAST_SIDE, GRIP_RIGHT) ?: GRIP_RIGHT
        set(value) = prefs.edit().putString(KEY_LAST_SIDE, value).apply()

    var edgeGlowEnabled: Boolean
        get() = prefs.getBoolean(KEY_EDGE_GLOW, true)
        set(value) = prefs.edit().putBoolean(KEY_EDGE_GLOW, value).apply()

    fun resolvedGripSide(): String {
        return if (handGripMode == GRIP_AUTO) lastDetectedSide else handGripMode
    }

    fun resetDefaults() {
        prefs.edit()
            .putInt(KEY_WIDTH_DP, 136)
            .putInt(KEY_HEIGHT_DP, 34)
            .putInt(KEY_OFFSET_Y_DP, 6)
            .putString(KEY_POSITION, POS_CENTER)
            .putBoolean(KEY_SECONDARY_CALL, true)
            .putString(KEY_HAND_GRIP, GRIP_RIGHT)
            .putBoolean(KEY_EDGE_GLOW, true)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "dynamic_island_prefs"
        private const val KEY_ENABLED = "overlay_enabled"
        private const val KEY_WIDTH_DP = "capsule_width_dp"
        private const val KEY_HEIGHT_DP = "capsule_height_dp"
        private const val KEY_OFFSET_Y_DP = "capsule_offset_y_dp"
        private const val KEY_POSITION = "capsule_position"
        private const val KEY_SECONDARY_CALL = "secondary_call_enabled"
        private const val KEY_HAND_GRIP = "hand_grip_mode"
        private const val KEY_LAST_SIDE = "last_detected_side"
        private const val KEY_EDGE_GLOW = "edge_glow_enabled"

        const val POS_RIGHT = "right"
        const val POS_CENTER = "center"
        const val POS_LEFT = "left"

        const val GRIP_RIGHT = "right"
        const val GRIP_LEFT = "left"
        const val GRIP_AUTO = "auto"
    }
}
