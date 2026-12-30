package com.barqeed.app;

import android.Manifest;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebView;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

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
 * جسر التلفاز: كشف جهاز التلفاز، فتح لوحة مفاتيح النظام، والإملاء الصوتي عبر مايك الريموت.
 * يُستدعى من الموقع: Capacitor.Plugins.TvBridge.isTv() و showKeyboard() و listen({lang}).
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

    /** يفتح لوحة مفاتيح النظام للحقل المُركَّز عليه في الصفحة (للريموت). */
    @PluginMethod
    public void showKeyboard(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            try {
                WebView wv = getBridge().getWebView();
                wv.requestFocus();
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    boolean ok = imm.showSoftInput((View) wv, InputMethodManager.SHOW_IMPLICIT);
                    if (!ok) imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0);
                }
                call.resolve();
            } catch (Exception e) {
                call.reject("keyboard", "keyboard");
            }
        });
    }

    /** ملء شاشة حقيقي للفيديو: يخفي شريط الحالة وأزرار التنقل ويبقي الشاشة مضاءة. */
    @PluginMethod
    public void immersive(PluginCall call) {
        final boolean on = Boolean.TRUE.equals(call.getBoolean("on", false));
        final boolean land = Boolean.TRUE.equals(call.getBoolean("land", false));
        getActivity().runOnUiThread(() -> {
            try {
                Window w = getActivity().getWindow();
                WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
                if (Build.VERSION.SDK_INT >= 28) {
                    WindowManager.LayoutParams lp = w.getAttributes();
                    lp.layoutInDisplayCutoutMode = on
                        ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
                    w.setAttributes(lp);
                }
                if (on) {
                    c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsetsCompat.Type.systemBars());
                    w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    if (land) getActivity().setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                } else {
                    c.show(WindowInsetsCompat.Type.systemBars());
                    w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    getActivity().setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                }
                call.resolve();
            } catch (Exception e) {
                call.reject("immersive", "immersive");
            }
        });
    }

    /** اعتماد Google العائد من المتصفح عبر الرابط العميق barqeed://auth (تضعه MainActivity). */
    public static volatile String pendI, pendA, pendN;

    /** يفتح رابطًا في متصفح النظام (لدخول Google خارج الـ WebView). */
    @PluginMethod
    public void openExternal(PluginCall call) {
        String url = call.getString("url", "");
        if (url == null || !url.startsWith("https://barqeed.web.app/")) { call.reject("url", "url"); return; }
        try {
            Intent it = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(it);
            call.resolve();
        } catch (Exception e) {
            call.reject("nobrowser", "nobrowser");
        }
    }

    /** يُرجع الاعتماد المنتظر مرة واحدة ثم يمسحه. */
    @PluginMethod
    public void takeAuth(PluginCall call) {
        JSObject r = new JSObject();
        synchronized (TvBridgePlugin.class) {
            if (pendI != null) {
                r.put("i", pendI);
                r.put("a", pendA == null ? "" : pendA);
                r.put("n", pendN == null ? "" : pendN);
                pendI = null; pendA = null; pendN = null;
            }
        }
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
