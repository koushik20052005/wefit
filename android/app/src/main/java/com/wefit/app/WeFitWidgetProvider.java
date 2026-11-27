package com.wefit.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/**
 * WeFit home screen widget — shows today's calories, protein and streak,
 * like the Duolingo widget. Data comes from SharedPreferences, written by
 * the web app through the Android JS bridge in MainActivity.
 * Tap the widget to open the app.
 */
public class WeFitWidgetProvider extends AppWidgetProvider {

    public static final String PREFS = "wefit_widget";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int kcal = p.getInt("kcal", 0);
        int protein = p.getInt("protein", 0);
        int kcalGoal = p.getInt("kcalGoal", 2200);
        int proteinGoal = p.getInt("proteinGoal", 140);
        int streak = p.getInt("streak", 0);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_wefit);
        views.setTextViewText(R.id.widget_kcal, String.valueOf(kcal));
        views.setTextViewText(R.id.widget_kcal_goal, "of " + kcalGoal + " kcal");
        views.setTextViewText(R.id.widget_protein, "Protein " + protein + "g / " + proteinGoal + "g");
        views.setProgressBar(R.id.widget_protein_bar, Math.max(proteinGoal, 1), protein, false);
        views.setTextViewText(R.id.widget_streak, "\uD83D\uDD25 " + streak + " day streak");

        Intent openApp = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                context, 0, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pi);

        appWidgetManager.updateAppWidget(appWidgetIds, views);
    }

    /** Called by MainActivity's JS bridge after the web app saves new data. */
    public static void refreshAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        ComponentName cn = new ComponentName(context, WeFitWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        if (ids.length > 0) {
            Intent intent = new Intent(context, WeFitWidgetProvider.class);
            intent.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            context.sendBroadcast(intent);
        }
    }
}
