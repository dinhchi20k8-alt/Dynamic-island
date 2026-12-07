package com.chizzz.dynamicisland.data

import android.content.Context

class IslandPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("dynamic_island_prefs", Context.MODE_PRIVATE)

    var offsetX: Int
        get() = prefs.getInt("offset_x", 0)
        set(value) = prefs.edit().putInt("offset_x", value).apply()

    var offsetY: Int
        get() = prefs.getInt("offset_y", 12)
        set(value) = prefs.edit().putInt("offset_y", value).apply()

    var pillWidthDp: Int
        get() = prefs.getInt("pill_width_dp", 126)
        set(value) = prefs.edit().putInt("pill_width_dp", value).apply()

    var pillHeightDp: Int
        get() = prefs.getInt("pill_height_dp", 34)
        set(value) = prefs.edit().putInt("pill_height_dp", value).apply()
}
