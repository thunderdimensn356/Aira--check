package com.aira.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import java.util.Locale;
import java.util.UUID;

public class AiraTtsBridge implements TextToSpeech.OnInitListener {

    private static final String TAG = "AiraTtsBridge";

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextToSpeech tts;
    private WebView webView;
    private volatile boolean ready = false;
    private String currentUtteranceId = null;

    public AiraTtsBridge(Context context, WebView webView) {
        this.context = context.getApplicationContext();
        this.webView = webView;

        tts = new TextToSpeech(this.context, this);
    }

    private void notifyJavaScript(String callback) {
        handler.post(() -> {
            WebView view = webView;
            if (view == null) return;

            view.evaluateJavascript(
                "try {" + callback + "} catch(e) { console.error(e); }",
                null
            );
        });
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            int result = tts.setLanguage(new Locale("hi", "IN"));

            if (result == TextToSpeech.LANG_MISSING_DATA ||
                result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.US);
            }

            ready = true;
            installProgressListener();

            Log.i(TAG, "TTS ready");
        } else {
            ready = false;
            Log.e(TAG, "TTS initialization failed");
        }
    }

    private void installProgressListener() {
        if (tts == null) return;

        tts.setOnUtteranceProgressListener(
            new UtteranceProgressListener() {

                @Override
                public void onStart(String utteranceId) {
                    if (!utteranceId.equals(currentUtteranceId)) return;

                    notifyJavaScript(
                        "window.AiraVoice && AiraVoice.onNativeTtsStart()"
                    );
                }

                @Override
                public void onDone(String utteranceId) {
                    if (!utteranceId.equals(currentUtteranceId)) return;

                    currentUtteranceId = null;

                    notifyJavaScript(
                        "window.AiraVoice && AiraVoice.onNativeTtsEnd()"
                    );
                }

                @Override
                public void onError(String utteranceId) {
                    if (!utteranceId.equals(currentUtteranceId)) return;

                    currentUtteranceId = null;

                    notifyJavaScript(
                        "window.AiraVoice && AiraVoice.onNativeTtsEnd()"
                    );
                }
            }
        );
    }

    @JavascriptInterface
    public boolean isReady() {
        return ready && tts != null;
    }

    @JavascriptInterface
    public void speak(final String text) {
        if (text == null || text.trim().isEmpty()) return;

        handler.post(() -> {
            if (tts == null || !ready) {
                Log.w(TAG, "TTS not ready");
                return;
            }

            tts.stop();

            currentUtteranceId = UUID.randomUUID().toString();

            int result = tts.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                currentUtteranceId
            );

            if (result == TextToSpeech.ERROR) {
                currentUtteranceId = null;
                notifyJavaScript(
                    "window.AiraVoice && AiraVoice.onNativeTtsEnd()"
                );
            }
        });
    }

    @JavascriptInterface
    public void stop() {
        handler.post(() -> {
            if (tts != null) tts.stop();

            currentUtteranceId = null;

            notifyJavaScript(
                "window.AiraVoice && AiraVoice.onNativeTtsEnd()"
            );
        });
    }

    public void shutdown() {
        handler.post(() -> {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
                tts = null;
            }

            ready = false;
            currentUtteranceId = null;
            webView = null;
        });
    }
}
