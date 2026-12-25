package com.nix7.tiktok;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * TikTok 套壳：全屏 WebView 直载 www.tiktok.com 移动版。
 * Cookie 持久化（装一次登一次）、视频免手势播放、外链交系统、返回键走页面历史。
 */
public class MainActivity extends Activity {
    private static final String HOME = "https://www.tiktok.com/";
    private static final String MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Xiaomi phone) AppleWebKit/537.36 "
        + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#f5f5f5"));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // 登录态 / 偏好存 localStorage
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);  // 视频自动播，不用点一下
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setUserAgentString(MOBILE_UA);       // 要移动版页面，别给桌面版
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setSupportZoom(false);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String u) {
                // 站内跳转留在 App；其它协议（intent://、market://…）交系统处理
                if (u.startsWith("http://") || u.startsWith("https://")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
                catch (Exception ignored) { }
                return true;
            }
            @Override
            public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();   // 落盘，杀进程不掉登录
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        setContentView(web);

        if (savedInstanceState == null) web.loadUrl(HOME);
        else web.restoreState(savedInstanceState);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
