package voice.features.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class NotesWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val intent =
      PendingIntent.getActivity(
        context,
        0,
        widgetGraph.widgetActions.notesIntent(),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val views =
      RemoteViews(context.packageName, R.layout.widget_notes).apply {
        setOnClickPendingIntent(R.id.widget_notes, intent)
      }
    appWidgetManager.updateAppWidget(appWidgetIds, views)
  }
}
