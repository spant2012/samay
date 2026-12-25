package com.rabbitsolutions.samay;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

import java.util.Locale;

public class MainActivity extends Activity {
    static volatile boolean foreground = false;
    private static final String HOST = "https://appassets.androidplatform.net/www/index.html";
    private WebView web;
    private boolean loaded = false;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean askedNotify = false;
    private boolean dark = true;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        splash.setKeepOnScreenCondition(() -> !loaded);
        new Handler(Looper.getMainLooper()).postDelayed(() -> loaded = true, 2500);

        Alerts.channel(this);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(this)).build();

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setHapticFeedbackEnabled(true);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setTextZoom(100);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
            @Override public void onPageFinished(WebView v, String url) { loaded = true; }
        });
        web.addJavascriptInterface(new Bridge(), "SamayNative");
        setContentView(web);

        tts = new TextToSpeech(this, st -> ttsReady = st == TextToSpeech.SUCCESS);

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl(HOST + "#" + viewFrom(getIntent(), "clock"));
    }

    private static String viewFrom(Intent i, String def) {
        if (i != null && i.getData() != null && "samay".equals(i.getData().getScheme())) {
            String p = i.getData().getLastPathSegment();
            if (p != null && p.matches("[a-z]+")) return p;
        }
        return def;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String v = viewFrom(intent, null);
        if (v != null && web != null) web.evaluateJavascript("location.hash='" + v + "'", null);
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }
    @Override protected void onResume() { super.onResume(); foreground = true; web.onResume(); Alerts.clearShown(this); }
    @Override protected void onPause() { foreground = false; super.onPause(); }
    @Override protected void onDestroy() { if (tts != null) tts.shutdown(); web.destroy(); super.onDestroy(); }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        web.evaluateJavascript("window.__samayBack?window.__samayBack():false", v -> {
            if (!"true".equals(v)) moveTaskToBack(true);
        });
    }

    private void bars(boolean immersive) {
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        if (immersive) c.hide(WindowInsetsCompat.Type.systemBars()); else c.show(WindowInsetsCompat.Type.systemBars());
    }

    class Bridge {
        @JavascriptInterface public void setImmersive(boolean on) { runOnUiThread(() -> bars(on)); }
        @JavascriptInterface public void keepAwake(boolean on) {
            runOnUiThread(() -> { if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                                  else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); });
        }
        @JavascriptInterface public void setDark(boolean d) {
            runOnUiThread(() -> {
                dark = d; int c = d ? Color.BLACK : Color.WHITE;
                getWindow().setStatusBarColor(c); getWindow().setNavigationBarColor(c); web.setBackgroundColor(c);
                WindowInsetsControllerCompat w = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
                w.setAppearanceLightStatusBars(!d); w.setAppearanceLightNavigationBars(!d);
            });
        }
        @JavascriptInterface public void setBars(String hex, boolean d) {
            runOnUiThread(() -> {
                int c; try { c = Color.parseColor(hex); } catch (Exception e) { c = d ? Color.BLACK : Color.WHITE; }
                dark = d; getWindow().setStatusBarColor(c); getWindow().setNavigationBarColor(c); web.setBackgroundColor(c);
                WindowInsetsControllerCompat w = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
                w.setAppearanceLightStatusBars(!d); w.setAppearanceLightNavigationBars(!d);
            });
        }
        @JavascriptInterface public void tap() { runOnUiThread(() -> web.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)); }
        @JavascriptInterface public boolean hasNepali() {
            if (!ttsReady) return false;
            try { return tts.isLanguageAvailable(new Locale("ne", "NP")) >= TextToSpeech.LANG_AVAILABLE; } catch (Exception e) { return false; }
        }
        @JavascriptInterface public void speak(String text, String lang, double vol) {
            if (!ttsReady || text == null) return;
            Locale l = "ne".equals(lang) ? new Locale("ne", "NP") : Locale.UK;
            if (tts.isLanguageAvailable(l) < TextToSpeech.LANG_AVAILABLE) l = Locale.US;
            tts.setLanguage(l);
            tts.setSpeechRate("ne".equals(lang) ? 0.95f : 1f);
            Bundle p = new Bundle(); p.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, (float) Math.max(0.1, Math.min(1, vol)));
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, p, "samay");
        }
        @JavascriptInterface public void setAlerts(String json) {
            Alerts.set(MainActivity.this, json);
            if (Build.VERSION.SDK_INT >= 33 && !askedNotify && json != null && json.length() > 4
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                askedNotify = true;
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7));
            }
        }
    }
}
