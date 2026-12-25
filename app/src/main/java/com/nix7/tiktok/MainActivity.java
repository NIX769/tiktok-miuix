package com.nix7.tiktok;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 双版合一 · 刷视频版：
 * 抖音（国内）+ TikTok（国际），右上角「切换」单选，选择持久化。
 * 入口直进竖屏 feed；注入脚本持续清掉页头 / "打开 App" 横幅 / 登录引导；
 * 视频全屏、沉浸式、自动播放、禁长按、消过度滚动。Cookie 两站独立持久化。
 */
public class MainActivity extends Activity {
    private static final String[] NAMES = {"抖音（国内版）", "TikTok（国际版）"};
    /* 入口直进刷视频流，不落网页首页 */
    private static final String[] URLS = {
        "https://www.douyin.com/?recommend=1",
        "https://www.tiktok.com/foryou"
    };
    private static final String PREF = "site_cfg";
    private static final String K_SITE = "site";
    private static final String MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Xiaomi 2211133C) AppleWebKit/537.36 "
        + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private WebView web;
    private FrameLayout root;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private int site;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        site = getSharedPreferences(PREF, MODE_PRIVATE).getInt(K_SITE, 0);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setUserAgentString(MOBILE_UA);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setSupportZoom(false);
        s.setTextZoom(100);

        web.setLongClickable(false);
        web.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { return true; }
        });
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String u) {
                if (u.startsWith("http://") || u.startsWith("https://")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
                catch (Exception ignored) { }
                return true;
            }
            @Override
            public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();
                injectAppMode();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) { callback.onCustomViewHidden(); return; }
                customView = view;
                customCb = callback;
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
                hideSystemUi();
            }
            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                root.removeView(customView);
                customView = null;
                if (customCb != null) { customCb.onCustomViewHidden(); customCb = null; }
                web.setVisibility(View.VISIBLE);
                hideSystemUi();
            }
        });

        float dp = getResources().getDisplayMetrics().density;
        TextView switchBtn = new TextView(this);
        switchBtn.setText("切换");
        switchBtn.setTextColor(Color.WHITE);
        switchBtn.setTextSize(12);
        int padH = (int) (12 * dp), padV = (int) (6 * dp);
        switchBtn.setPadding(padH, padV, padH, padV);
        switchBtn.setBackgroundColor(Color.parseColor("#99000000"));
        switchBtn.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.topMargin = (int) (24 * dp);
        lp.rightMargin = (int) (10 * dp);
        switchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSwitchDialog(); }
        });

        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(switchBtn, lp);
        setContentView(root);
        hideSystemUi();

        if (savedInstanceState == null) web.loadUrl(URLS[site]);
        else web.restoreState(savedInstanceState);
    }

    /* ── App 化注入：持续删页头 / 下载横幅 / 登录引导，让网页只剩视频流 ──
       选择器不用引号包裹属性值（CSS 合法），整个 JS 零反斜杠，不会踩 Java 转义。 */
    private void injectAppMode() {
        if (web == null) return;
        String js =
            "(function(){" +
            "if(window.__appClean)return;window.__appClean=1;" +
            "var st=document.createElement('style');" +
            "st.textContent='html,body{background:#000!important;}" +
            "header,nav,.download-guide,[data-e2e=top-login-banner]," +
            "[data-e2e=browse-login],[class*=DownloadGuide],[class*=download-guide]," +
            "[class*=open-app],[class*=OpenApp]{display:none!important;}';" +
            "(document.head||document.documentElement).appendChild(st);" +
            "function clean(){try{document.querySelectorAll(" +
            "'header,nav,.download-guide,[data-e2e=top-login-banner]," +
            "[data-e2e=browse-login],[class*=DownloadGuide],[class*=download-guide]," +
            "[class*=open-app],[class*=OpenApp]'" +
            ").forEach(function(e){e.remove();})}catch(x){}}" +
            "clean();" +
            "new MutationObserver(clean).observe(document.documentElement,{childList:true,subtree:true});" +
            "})()";
        web.evaluateJavascript(js, null);
    }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void showSwitchDialog() {
        new AlertDialog.Builder(this)
            .setTitle("切换站点")
            .setSingleChoiceItems(NAMES, site, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    if (which != site) {
                        site = which;
                        getSharedPreferences(PREF, MODE_PRIVATE)
                            .edit().putInt(K_SITE, which).apply();
                        web.loadUrl(URLS[which]);
                    }
                    d.dismiss();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            if (customCb != null) customCb.onCustomViewHidden();
            customCb = null;
            customView = null;
            web.setVisibility(View.VISIBLE);
            hideSystemUi();
            return;
        }
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
