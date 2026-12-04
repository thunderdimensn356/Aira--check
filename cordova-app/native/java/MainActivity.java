package com.aira.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.webkit.WebView;

import org.apache.cordova.*;
import org.json.JSONObject;

public class MainActivity extends CordovaActivity {

    private WebView cordovaWebView;
    private BroadcastReceiver liveReceiver;

    private boolean pendingChatOpen = false;
    private int chatOpenAttempts = 0;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent launchIntent = getIntent();

        pendingChatOpen = launchIntent != null
                && launchIntent.getBooleanExtra("aira_open_chat", false);

        if (launchIntent != null) {
            Bundle extras = launchIntent.getExtras();

            if (extras != null &&
                    extras.getBoolean("cdvStartInBackground", false)) {
                moveTaskToBack(true);
            }
        }

        // Register native bridges before loading the web application.
        if (appView != null && appView.getView() instanceof WebView) {
            cordovaWebView = (WebView) appView.getView();

            cordovaWebView.getSettings().setJavaScriptEnabled(true);

            cordovaWebView.addJavascriptInterface(
                    new AiraNativeBridge(cordovaWebView),
                    "AiraNative"
            );

            cordovaWebView.addJavascriptInterface(
                    new TermuxBridge(this, cordovaWebView),
                    "AiraTermux"
            );

            cordovaWebView.addJavascriptInterface(
                    new AiraTtsBridge(this, cordovaWebView),
                    "AiraTts"
            );

            cordovaWebView.addJavascriptInterface(
                    new AiraSttBridge(this, cordovaWebView),
                    "AiraStt"
            );
        }

        registerLiveReceiver();

        // Load only after native bridge registration.
        loadUrl(launchUrl);

        if (pendingChatOpen) {
            dispatchChatOpen();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        if (intent != null &&
                intent.getBooleanExtra("aira_open_chat", false)) {

            pendingChatOpen = true;
            chatOpenAttempts = 0;

            dispatchChatOpen();
        }
    }

    private void dispatchChatOpen() {
        if (!pendingChatOpen || cordovaWebView == null) {
            return;
        }

        cordovaWebView.postDelayed(() -> {
            if (!pendingChatOpen || cordovaWebView == null) {
                return;
            }

            cordovaWebView.evaluateJavascript(
                    "(function() {" +
                    " if (window.AiraUI && " +
                    " typeof AiraUI.openChatFromBubble === 'function') {" +
                    "   AiraUI.openChatFromBubble();" +
                    "   return true;" +
                    " }" +
                    " return false;" +
                    "})()",

                    result -> {
                        if ("true".equals(result)) {
                            pendingChatOpen = false;
                            chatOpenAttempts = 0;

                            Intent currentIntent = getIntent();
                            if (currentIntent != null) {
                                currentIntent.removeExtra("aira_open_chat");
                            }

                        } else if (++chatOpenAttempts < 40) {
                            dispatchChatOpen();

                        } else {
                            pendingChatOpen = false;

                            android.util.Log.w(
                                    "AIRA",
                                    "Chat UI did not become ready."
                            );
                        }
                    }
            );

        }, 250);
    }

    private void registerLiveReceiver() {

        liveReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {

                if (intent == null || cordovaWebView == null) {
                    return;
                }

                String event = intent.getStringExtra(
                        AiraLiveService.EXTRA_EVENT
                );

                String text = intent.getStringExtra(
                        AiraLiveService.EXTRA_TEXT
                );

                final String jsEvent = JSONObject.quote(
                        event != null ? event : ""
                );

                final String jsText = JSONObject.quote(
                        text != null ? text : ""
                );

                cordovaWebView.post(() -> {
                    if (cordovaWebView == null) {
                        return;
                    }

                    cordovaWebView.evaluateJavascript(
                            "if (window.AiraAccess && " +
                            "typeof AiraAccess.onLiveStt === 'function') {" +
                            " AiraAccess.onLiveStt(" +
                            jsEvent + "," + jsText +
                            ");" +
                            "}",
                            null
                    );
                });
            }
        };

        IntentFilter filter = new IntentFilter(
                AiraLiveService.ACTION_RESULT
        );

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                    liveReceiver,
                    filter,
                    Context.RECEIVER_NOT_EXPORTED
            );
        } else {
            registerReceiver(liveReceiver, filter);
        }
    }

    @Override
    public void onDestroy() {

        if (liveReceiver != null) {
            try {
                unregisterReceiver(liveReceiver);
            } catch (IllegalArgumentException ignored) {
            }

            liveReceiver = null;
        }

        pendingChatOpen = false;
        cordovaWebView = null;

        super.onDestroy();
    }
}
