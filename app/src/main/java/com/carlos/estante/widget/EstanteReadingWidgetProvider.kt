package com.carlos.estante.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.carlos.estante.EstanteApplication
import com.carlos.estante.MainActivity
import com.carlos.estante.R
import com.carlos.estante.data.local.model.ReadingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Home screen widget showing the user's most recently updated book in "Lendo agora"
 * with progress bar, percentage, and page/audio summary.
 */
class EstanteReadingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? EstanteApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        app.applicationScope.launch(Dispatchers.IO) {
            try {
                val books = app.bookRepository.observeAllBooks().first()
                val current = books
                    .filter { it.status == ReadingStatus.READING }
                    .maxByOrNull { it.updatedAt }

                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_reading_now)
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        if (current != null) {
                            putExtra(EXTRA_OPEN_BOOK_ID, current.id)
                        }
                    }
                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        widgetId,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

                    if (current == null) {
                        views.setTextViewText(R.id.widget_badge, "ESTANTE")
                        views.setTextViewText(R.id.widget_percent, "")
                        views.setTextViewText(R.id.widget_title, "Nenhuma leitura em andamento")
                        views.setTextViewText(R.id.widget_author, "Toque para abrir sua estante")
                        views.setProgressBar(R.id.widget_progress, 100, 0, false)
                        views.setTextViewText(R.id.widget_detail, "${books.size} livros no acervo")
                    } else {
                        val pct = current.progressPercent
                        views.setTextViewText(
                            R.id.widget_badge,
                            current.formattedSeriesLabel?.uppercase()?.let { "LENDO · $it" } ?: "LENDO AGORA"
                        )
                        views.setTextViewText(R.id.widget_percent, "$pct%")
                        views.setTextViewText(R.id.widget_title, current.title)
                        views.setTextViewText(R.id.widget_author, current.authors)
                        views.setProgressBar(R.id.widget_progress, 100, pct, false)
                        val detail = if (current.isAudiobook) {
                            val curH = current.currentDurationMinutes / 60
                            val curM = current.currentDurationMinutes % 60
                            if (current.totalDurationMinutes > 0) {
                                val totH = current.totalDurationMinutes / 60
                                val totM = current.totalDurationMinutes % 60
                                "Ouvido ${curH}h${"%02d".format(curM)} de ${totH}h${"%02d".format(totM)}"
                            } else {
                                "Ouvido ${curH}h${"%02d".format(curM)}"
                            }
                        } else {
                            if (current.totalPages > 0) {
                                "Página ${current.currentPage} de ${current.totalPages} · Toque para atualizar"
                            } else {
                                "Página ${current.currentPage} · Toque para atualizar"
                            }
                        }
                        views.setTextViewText(R.id.widget_detail, detail)
                    }

                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_BOOK_ID = "extra_open_book_id"

        fun requestUpdate(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, EstanteReadingWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, EstanteReadingWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
