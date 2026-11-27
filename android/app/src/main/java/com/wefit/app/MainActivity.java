package com.wefit.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView webView;

    /** Bridge the web app calls after every data change so the home screen
     * widget always shows today's numbers. Guarded in JS: the app checks
     * window.Android exists before calling. */
    public class WidgetBridge {
        @JavascriptInterface
        public void saveWidgetData(int kcal, int protein, int kcalGoal, int proteinGoal, int streak) {
            SharedPreferences p = getSharedPreferences(WeFitWidgetProvider.PREFS, MODE_PRIVATE);
            p.edit()
                    .putInt("kcal", kcal)
                    .putInt("protein", protein)
                    .putInt("kcalGoal", kcalGoal)
                    .putInt("proteinGoal", proteinGoal)
                    .putInt("streak", streak)
                    .apply();
            WeFitWidgetProvider.refreshAll(MainActivity.this);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Color.parseColor("#0B0E08"));
        webView = new WebView(this);
        setContentView(webView);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        webView.addJavascriptInterface(new WidgetBridge(), "Android");
        webView.setWebViewClient(new WebViewClient());
        webView.setBackgroundColor(Color.parseColor("#0B0E08"));
        if (savedInstanceState == null) {
            webView.loadUrl("file:///android_asset/wefit.html");
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
