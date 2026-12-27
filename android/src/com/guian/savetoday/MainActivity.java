package com.guian.savetoday;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class MainActivity extends Activity {
    private WebView webView;
    private File dataFile;
    private FrameLayout rootContainer;
    private final Object fileLock = new Object();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dataFile = new File(getFilesDir(), "savings_v1.json");

        Window window = getWindow();
        window.setStatusBarColor(Color.parseColor("#059669"));
        window.setNavigationBarColor(Color.parseColor("#F4FBF7"));
        rootContainer = new FrameLayout(this);
        rootContainer.setFitsSystemWindows(true);
        rootContainer.setBackgroundColor(Color.parseColor("#F4FBF7"));

        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("今日省钱")
                        .setMessage(message)
                        .setPositiveButton("确定", (d, w) -> result.confirm())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("今日省钱")
                        .setMessage(message)
                        .setPositiveButton("确定", (d, w) -> result.confirm())
                        .setNegativeButton("取消", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
                EditText input = new EditText(MainActivity.this);
                input.setText(defaultValue == null ? "" : defaultValue);
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(message)
                        .setView(input)
                        .setPositiveButton("确定", (d, w) -> result.confirm(input.getText().toString()))
                        .setNegativeButton("取消", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }
        });

        webView.addJavascriptInterface(new SaveBridge(), "SaveBridge");
        rootContainer.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(rootContainer);
        applySystemBarAppearance(window, false, true);
        webView.loadUrl("file:///android_asset/index.html");
    }

    /** 系统栏外观改到 setContentView 之后再做：onCreate 里 decor 还没建好，window.getInsetsController() 会抛 NPE 闪退。 */
    private void applySystemBarAppearance(Window window, boolean lightStatus, boolean lightNav) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsetsController ctrl = window.getInsetsController();
                if (ctrl != null) {
                    ctrl.setSystemBarsAppearance(
                            lightStatus ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                    ctrl.setSystemBarsAppearance(
                            lightNav ? WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS : 0,
                            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                View decor = window.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (lightNav) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                if (lightStatus) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                decor.setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) { }
    }

    @Override
    public void onBackPressed() {
        if (webView == null) {
            super.onBackPressed();
            return;
        }
        webView.evaluateJavascript(
                "(function(){return !!(window.SaveTodayApp && window.SaveTodayApp.closeTopOverlay && window.SaveTodayApp.closeTopOverlay());})()",
                value -> {
                    if ("true".equals(value)) {
                        return;
                    }
                    if (webView.canGoBack()) {
                        webView.goBack();
                    } else {
                        MainActivity.super.onBackPressed();
                    }
                });
    }

    public class SaveBridge {
        @JavascriptInterface
        public String loadData() {
            synchronized (fileLock) {
                if (!dataFile.exists()) return "";
                try (FileInputStream fis = new FileInputStream(dataFile);
                     ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = fis.read(buf)) != -1) {
                        bos.write(buf, 0, n);
                    }
                    return new String(bos.toByteArray(), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    return "";
                }
            }
        }

        @JavascriptInterface
        public boolean saveData(String json) {
            if (json == null) return false;
            synchronized (fileLock) {
                File tmp = new File(getFilesDir(), "savings_v1.json.tmp");
                try {
                    try (FileOutputStream fos = new FileOutputStream(tmp)) {
                        fos.write(json.getBytes(StandardCharsets.UTF_8));
                        fos.getFD().sync();
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        try {
                            Files.move(tmp.toPath(), dataFile.toPath(),
                                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                        } catch (Exception ignored) {
                            Files.move(tmp.toPath(), dataFile.toPath(),
                                    StandardCopyOption.REPLACE_EXISTING);
                        }
                        return true;
                    }
                    File bak = new File(getFilesDir(), "savings_v1.json.bak");
                    if (dataFile.exists()) {
                        if (bak.exists()) bak.delete();
                        if (!dataFile.renameTo(bak)) return false;
                    }
                    if (tmp.renameTo(dataFile)) {
                        if (bak.exists()) bak.delete();
                        return true;
                    }
                    if (bak.exists()) bak.renameTo(dataFile);
                    return false;
                } catch (Exception e) {
                    return false;
                }
            }
        }

        @JavascriptInterface
        public void copyText(String text) {
            runOnUiThread(() -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("今日省钱备份", text == null ? "" : text));
                    Toast.makeText(MainActivity.this, "已复制备份到剪贴板", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void toast(String msg) {
            if (msg == null) return;
            runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
        }

        @JavascriptInterface
        public void setSystemBarTheme(String statusHex, String navHex, boolean lightStatus, boolean lightNav) {
            runOnUiThread(() -> {
                try {
                    Window w = getWindow();
                    if (statusHex != null && !statusHex.isEmpty()) {
                        w.setStatusBarColor(Color.parseColor(statusHex));
                    }
                    if (navHex != null && !navHex.isEmpty()) {
                        int navColor = Color.parseColor(navHex);
                        w.setNavigationBarColor(navColor);
                        if (rootContainer != null) rootContainer.setBackgroundColor(navColor);
                    }
                    applySystemBarAppearance(w, lightStatus, lightNav);
                } catch (Throwable ignored) { }
            });
        }
    }
}
