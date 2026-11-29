package com.termux.agent;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.termux.app.TermuxActivity;

import java.net.HttpURLConnection;
import java.net.URL;


/**
 * Mobile AgentTerm screen: hosts the local web UI in a WebView.
 */
public class AgentActivity extends android.app.Activity {

    public static final String UI_URL = "http://127.0.0.1:" + UiServer.DEFAULT_PORT + "/";

    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AgentService.start(this);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String host = request.getUrl().getHost();
                return host == null || !host.equals("127.0.0.1");
            }
        });
        setContentView(webView, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        waitForUiServer();
    }

    /** The UI server comes up on a background thread; poll /health before loading the UI. */
    private void waitForUiServer() {
        new Thread(() -> {
            for (int i = 0; i < 40; i++) {
                if (healthOk()) {
                    runOnUiThread(() -> webView.loadUrl(UI_URL));
                    return;
                }
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            runOnUiThread(() -> webView.loadData(
                "<h3>AgentTerm</h3><p>Сервер не поднялся. Откройте терминал и проверьте окружение.</p>",
                "text/html; charset=utf-8", "UTF-8"));
        }, "agentterm-health").start();
    }

    private boolean healthOk() {
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(UI_URL + "health").openConnection();
            connection.setConnectTimeout(1000);
            connection.setReadTimeout(1000);
            boolean ok = connection.getResponseCode() == 200;
            connection.disconnect();
            return ok;
        } catch (Exception e) {
            return false;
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

    /** Opens the Termux terminal screen, used by the UI menu. */
    public void openTerminal() {
        startActivity(new android.content.Intent(this, TermuxActivity.class));
    }
}
