package com.cleanmyvr.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * In-app browser for a manual captcha check (APKMirror / Cloudflare). The user solves the check
 * here; the cookies stay in WebView's CookieManager and Http uses them for its next try.
 */
public class CaptchaActivity extends Activity {
    static final String EXTRA_URL = "url";

    private WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String url = getIntent().getStringExtra(EXTRA_URL);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(16, 18, 24));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(12), dp(20), dp(12));
        TextView hint = new TextView(this);
        hint.setText("Solve the check on the page, then press Done.");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(16);
        bar.addView(hint, new LinearLayout.LayoutParams(0, -2, 1));
        Button done = new Button(this);
        done.setText("Done");
        done.setOnClickListener(v -> finish());
        bar.addView(done);
        root.addView(bar);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        if (Http.webUserAgent != null) s.setUserAgentString(Http.webUserAgent);
        final CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                return !u.startsWith("http://") && !u.startsWith("https://");
            }

            @Override
            public void onPageFinished(WebView v, String u) {
                try { cm.flush(); } catch (Throwable ignored) { }
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        if (url != null) web.loadUrl(url);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override
    public void onBackPressed() { finish(); }

    @Override
    protected void onDestroy() {
        if (web != null) {
            try { CookieManager.getInstance().flush(); } catch (Throwable ignored) { }
            web.destroy();
        }
        super.onDestroy();
    }
}
