package com.wefit.app;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Parcelable;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private Uri cameraPhotoUri;
    private static final int FILE_REQ = 100;
    private static final String BACKUP_NAME = "wefit-backup.json";

    /** Bridge the web app calls after every data change so the home screen
     * widget always shows today's numbers, and so a backup copy of all
     * data survives an uninstall. Guarded in JS: the app checks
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

        /** Best-effort backup: writes the full app data as wefit-backup.json
         * in the phone's Downloads folder, so it survives uninstalling the
         * app. Any failure is swallowed — a backup must never break the app. */
        @JavascriptInterface
        public void saveBackup(String json) {
            if (json == null) return;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentResolver cr = MainActivity.this.getContentResolver();
                    Uri col = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
                    Cursor c = cr.query(col, new String[]{MediaStore.Downloads._ID},
                            MediaStore.Downloads.DISPLAY_NAME + "=?", new String[]{BACKUP_NAME}, null);
                    if (c != null) {
                        while (c.moveToNext()) {
                            cr.delete(ContentUris.withAppendedId(col, c.getLong(0)), null, null);
                        }
                        c.close();
                    }
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Downloads.DISPLAY_NAME, BACKUP_NAME);
                    v.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                    v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = cr.insert(col, v);
                    if (uri != null) {
                        OutputStream os = cr.openOutputStream(uri);
                        os.write(json.getBytes("UTF-8"));
                        os.close();
                    }
                } else {
                    File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    File f = new File(dir, BACKUP_NAME);
                    FileOutputStream fos = new FileOutputStream(f);
                    fos.write(json.getBytes("UTF-8"));
                    fos.close();
                }
            } catch (Exception e) { /* best-effort only */ }
        }

        /** Returns the backup JSON from Downloads, or "" when there is none. */
        @JavascriptInterface
        public String readBackup() {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentResolver cr = MainActivity.this.getContentResolver();
                    Uri col = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
                    Cursor c = cr.query(col, new String[]{MediaStore.Downloads._ID},
                            MediaStore.Downloads.DISPLAY_NAME + "=?", new String[]{BACKUP_NAME}, null);
                    if (c != null && c.moveToFirst()) {
                        long id = c.getLong(0);
                        c.close();
                        InputStream is = cr.openInputStream(ContentUris.withAppendedId(col, id));
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
                        is.close();
                        return bos.toString("UTF-8");
                    }
                    if (c != null) c.close();
                } else {
                    File f = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), BACKUP_NAME);
                    if (f.exists()) {
                        FileInputStream fis = new FileInputStream(f);
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = fis.read(buf)) != -1) bos.write(buf, 0, n);
                        fis.close();
                        return bos.toString("UTF-8");
                    }
                }
            } catch (Exception e) { /* best-effort only */ }
            return "";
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
        webView.setWebChromeClient(new WebChromeClient() {
            // File inputs (photo scan, backup import) do nothing in a plain
            // WebView — this opens the camera or the file picker for them.
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                cameraPhotoUri = null;
                Intent takePicture = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                boolean cameraReady = false;
                if (takePicture.resolveActivity(getPackageManager()) != null) {
                    try {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Images.Media.DISPLAY_NAME, "wefit_" + System.currentTimeMillis() + ".jpg");
                        v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                        cameraPhotoUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                        takePicture.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
                        takePicture.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        cameraReady = true;
                    } catch (Exception e) { cameraPhotoUri = null; }
                }
                String type = "*/*";
                if (params.getAcceptTypes() != null) {
                    for (String t : params.getAcceptTypes()) {
                        if (t != null && t.contains("/")) { type = t; break; }
                    }
                }
                Intent content = new Intent(Intent.ACTION_GET_CONTENT);
                content.addCategory(Intent.CATEGORY_OPENABLE);
                content.setType(type);
                Intent chooser = new Intent(Intent.ACTION_CHOOSER);
                chooser.putExtra(Intent.EXTRA_INTENT, content);
                chooser.putExtra(Intent.EXTRA_TITLE, "Choose a file");
                if (cameraReady) chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Parcelable[]{takePicture});
                startActivityForResult(chooser, FILE_REQ);
                return true;
            }
        });
        webView.setBackgroundColor(Color.parseColor("#0B0E08"));
        if (savedInstanceState == null) {
            webView.loadUrl("file:///android_asset/wefit.html");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_REQ) {
            Uri[] results = null;
            if (resultCode == Activity.RESULT_OK) {
                if (data != null && data.getData() != null) {
                    results = new Uri[]{ data.getData() };
                } else if (cameraPhotoUri != null) {
                    results = new Uri[]{ cameraPhotoUri };
                }
            } else if (cameraPhotoUri != null) {
                // Camera was cancelled — remove the empty photo entry.
                try { getContentResolver().delete(cameraPhotoUri, null, null); } catch (Exception e) {}
            }
            if (fileCallback != null) { fileCallback.onReceiveValue(results); fileCallback = null; }
            cameraPhotoUri = null;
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
