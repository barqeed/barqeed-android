package com.barqeed.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SecureScreenPlugin.class);
        registerPlugin(TvBridgePlugin.class);
        super.onCreate(savedInstanceState);
        takeDeepLink(getIntent());

        // زر الرجوع: اسأل الموقع أولًا (إغلاق نافذة أو لوحة مفاتيح أو محادثة)، وإن لم يعالجه نفّذ السلوك المعتاد.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (getBridge() == null || getBridge().getWebView() == null) { fallback(); return; }
                getBridge().getWebView().evaluateJavascript(
                    "(function(){try{return window.__tvBack&&window.__tvBack()?1:0}catch(e){return 0}})()",
                    value -> { if (!"1".equals(value)) fallback(); });
            }

            private void fallback() {
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        takeDeepLink(intent);
    }

    /** barqeed://auth?i=..&a=..&n=.. : اعتماد دخول Google قادم من المتصفح. */
    private void takeDeepLink(Intent intent) {
        try {
            Uri u = intent == null ? null : intent.getData();
            if (u == null || !"barqeed".equals(u.getScheme()) || !"auth".equals(u.getHost())) return;
            String i = u.getQueryParameter("i");
            if (i == null || i.isEmpty() || i.length() > 4000) return;
            synchronized (TvBridgePlugin.class) {
                TvBridgePlugin.pendI = i;
                TvBridgePlugin.pendA = u.getQueryParameter("a");
                TvBridgePlugin.pendN = u.getQueryParameter("n");
            }
            intent.setData(null);
            if (getBridge() != null && getBridge().getWebView() != null) {
                getBridge().getWebView().post(() -> getBridge().getWebView().evaluateJavascript(
                    "try{window.__gauth&&window.__gauth()}catch(e){}", null));
            }
        } catch (Exception e) { /* تجاهل */ }
    }
}
