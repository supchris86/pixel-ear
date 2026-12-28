/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.MainActivity
import com.williamsfyi.pixelear.R
import com.williamsfyi.pixelear.Saved
import com.williamsfyi.pixelear.protocol.Battery

/** A home screen widget with the earbuds' battery: left, right and case. Tapping it opens Pixel Ear. */
class BatteryWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Ear.init(context)
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        fun updateAll(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, BatteryWidget::class.java))
            if (ids.isNotEmpty()) ids.forEach { m.updateAppWidget(it, views(c)) }
        }

        private fun views(c: Context): RemoteViews {
            val live = Ear.state.value
            val s = if (live.connected) live else Saved.load(c) ?: live
            val v = RemoteViews(c.packageName, R.layout.widget_battery)
            v.setTextViewText(R.id.name, s.model?.shortName ?: s.deviceName ?: "Earbuds")
            v.setTextViewText(R.id.status, if (live.connected) "Connected" else "Last seen")
            fun put(text: Int, bar: Int, b: Battery?) {
                v.setTextViewText(text, b?.let { (if (it.charging) "⚡" else "") + "${it.level}%" } ?: "–")
                v.setProgressBar(bar, 100, b?.level ?: 0, false)
            }
            put(R.id.left, R.id.leftBar, s.left); put(R.id.right, R.id.rightBar, s.right); put(R.id.case_, R.id.caseBar, s.case)
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            return v
        }
    }
}
