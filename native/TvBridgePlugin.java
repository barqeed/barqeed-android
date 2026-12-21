package com.barqeed.app;

import android.Manifest;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import java.util.ArrayList;

/**
 * جسر التلفاز: كشف جهاز التلفاز، والإملاء الصوتي عبر مايك الريموت (SpeechRecognizer).
 * يُستدعى من الموقع: Capacitor.Plugins.TvBridge.isTv() و listen({lang}).
 */
@CapacitorPlugin(
    name = "TvBridge",
    permissions = {@Permission(strings = {Manifest.permission.RECORD_AUDIO}, alias = "mic")}
)
public class TvBridgePlugin extends Plugin {
    private SpeechRecognizer sr;

    @PluginMethod
    public void isTv(PluginCall call) {
        UiModeManager um = (UiModeManager) getContext().getSystemService(Context.UI_MODE_SERVICE);
        boolean tv = um != null && um.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
        JSObject r = new JSObject();
        r.put("tv", tv);
        call.resolve(r);
    }

    @PluginMethod
    public void listen(PluginCall call) {
        if (getPermissionState("mic") != PermissionState.GRANTED) {
            requestPermissionForAlias("mic", call, "micCb");
            return;
        }
        start(call);
    }

    @PermissionCallback
    private void micCb(PluginCall call) {
        if (getPermissionState("mic") == PermissionState.GRANTED) start(call);
        else call.reject("denied", "9");
    }

    @PluginMethod
    public void stop(PluginCall call) {
        getActivity().runOnUiThread(() -> { destroy(); call.resolve(); });
    }

    private void destroy() {
        if (sr != null) {
            try { sr.cancel(); sr.destroy(); } catch (Exception ignored) {}
            sr = null;
        }
    }

    private void start(PluginCall call) {
        final String lang = call.getString("lang", "ar-SA");
        getActivity().runOnUiThread(() -> {
            Context ctx = getContext();
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
                call.reject("unavailable", "unavailable");
                return;
            }
            destroy();
            sr = SpeechRecognizer.createSpeechRecognizer(ctx);
            sr.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String t = (list != null && !list.isEmpty()) ? list.get(0) : "";
                    destroy();
                    if (t.isEmpty()) { call.reject("nomatch", "7"); return; }
                    JSObject r = new JSObject();
                    r.put("text", t);
                    call.resolve(r);
                }

                @Override
                public void onError(int error) {
                    destroy();
                    call.reject("error " + error, String.valueOf(error));
                }
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            sr.startListening(i);
        });
    }

    @Override
    protected void handleOnDestroy() {
        destroy();
        super.handleOnDestroy();
    }
}
