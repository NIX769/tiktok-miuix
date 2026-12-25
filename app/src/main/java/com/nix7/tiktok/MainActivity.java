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
 * 抖音（国内 www.douyin.com）+ TikTok（国际 www.tiktok.com），右上角「切换」单选。
 * 体验对齐刷视频 App：移动版视频流、自动播放、HTML5 视频全屏、沉浸式全屏、
 * 禁长按弹菜单、消过度滚动回弹，Cookie 两站独立持久化。
 */
public class MainActivity extends Activity {
    private static final String[] NAMES = {"抖音（国内版）", "TikTok（国际版）"};
    private static final String[] URLS  = {"https://www.douyin.com/", "https://www.tiktok.com/"};
    private static final String PREF = "site_cfg";
    private static final String K_SITE = "site";
    /* 移动版 UA：两站都给竖屏视频流（网页默认可上下滑刷） */
    private static final String MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Xiaomi 2211133C) AppleWebKit/537.36 "
        + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private WebView web;
    private FrameLayout root;
    private View customView;                 // HTML5 视频全屏视图
    private WebChromeClient.CustomViewCallback customCb;
    private int site;                        // 0=抖音 1=TikTok

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        site = getSharedPreferences(PREF, MODE_PRIVATE).getInt(K_SITE, 0);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);   // 刷视频黑底，不闪白

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);  // 刷视频自动播，不点一下
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setUserAgentString(MOBILE_UA);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setSupportZoom(false);
        s.setTextZoom(100);                    // 别跟系统字体放大

        /* 长按视频/图不弹复制菜单，别打断刷视频 */
        web.setLongClickable(false);
        web.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { return true; }
        });

        /* 消掉上下拉的过度滚动回弹 —— 竖屏 feed 手感更接近原生 */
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
            }
        });

        /* HTML5 视频全屏：点全屏按钮铺满整个屏幕，返回键退出全屏 */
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

        // 右上角悬浮「切换」（半透明胶囊，不碍刷视频）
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

    /** 沉浸式全屏：状态栏/导航栏隐藏，滑出后自动缩回 —— 全屏刷视频的底子 */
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
        if (customView != null) {                    // 全屏视频中：返回=退出全屏
            web.setWebChromeClient(null);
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
