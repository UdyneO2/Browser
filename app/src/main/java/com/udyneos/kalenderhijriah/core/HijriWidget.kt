package com.udyneos.kalenderhijriah.core

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.udyneos.kalenderhijriah.App
import com.udyneos.kalenderhijriah.MainActivity
import com.udyneos.kalenderhijriah.R
import com.udyneos.kalenderhijriah.domain.HijriCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class HijriWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as App
                val offset = app.settings.flow.first().offset
                val today = LocalDate.now()
                val date = HijriCalculator(app.hijri.days.first()).dual(today, offset)
                val views = RemoteViews(context.packageName, R.layout.widget_hijri)
                views.setTextViewText(R.id.widget_hijri, date.active.toString())
                views.setTextViewText(
                    R.id.widget_gregorian,
                    today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("id", "ID"))),
                )
                val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(ids, views)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HijriWidget::class.java))
            if (ids.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(context, HijriWidget::class.java)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                )
            }
        }
    }
}
