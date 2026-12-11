package de.theunknown.client;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

/**
 * Huelle um den WASM-Client: laedt assets/web/client_web.html ueber
 * WebViewAssetLoader (https-Ursprung, damit .wasm/.data per fetch/XHR laden
 * und localStorage den PixelLab-Schluessel des Spielers halten kann).
 */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }
        });
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.addJavascriptInterface(new Tastatur(), "AndroidTastatur");
        setContentView(web);
        vollbild();
        if (savedInstanceState == null) {
            web.loadUrl("https://appassets.androidplatform.net/assets/web/client_web.html");
        } else {
            web.restoreState(savedInstanceState);
        }
    }

    /**
     * Bruecke fuer src/web/shell.html: der WASM-Client fokussiert sein
     * verstecktes Eingabefeld aus der Bildschleife heraus, nicht aus einer
     * Beruehrung; die WebView zeigt dann keine Tastatur.  Die Seite ruft
     * deshalb zeigen()/verbergen(), und zwischenablage() liefert den Text
     * fuers Einfuegen (lange druecken), z. B. den PixelLab-Schluessel.
     */
    private class Tastatur {
        @JavascriptInterface
        public void zeigen() {
            runOnUiThread(() -> {
                web.requestFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(web, InputMethodManager.SHOW_IMPLICIT);
                }
            });
        }

        @JavascriptInterface
        public void verbergen() {
            runOnUiThread(() -> {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(web.getWindowToken(), 0);
                }
                vollbild();
            });
        }

        @JavascriptInterface
        public String zwischenablage() {
            ClipboardManager clip = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clip == null || !clip.hasPrimaryClip()) {
                return "";
            }
            ClipData daten = clip.getPrimaryClip();
            if (daten == null || daten.getItemCount() == 0) {
                return "";
            }
            CharSequence text = daten.getItemAt(0).coerceToText(MainActivity.this);
            return text == null ? "" : text.toString();
        }
    }

    private void vollbild() {
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            vollbild();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }
}
