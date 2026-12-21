package com.barqeed.app;

import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SecureScreenPlugin.class);
        registerPlugin(TvBridgePlugin.class);
        super.onCreate(savedInstanceState);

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
}
