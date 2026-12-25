package com.nix7.tiktok;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 双版合一：抖音（国内 www.douyin.com）+ TikTok（国际 www.tiktok.com）。
 * 右上角「切换」按钮弹单选框，选择持久化到 SharedPreferences，
 * Cookie 两站独立域名互不干扰，装一次各登各的。
 */
public class MainActivity extends Activity {
    private static final String[] KEYS  = {"douyin", "tiktok"};
    private static final String[] NAMES = {"抖音（国内版）", "TikTok（国际版）"};
    private static final String[] URLS  = {"https://www.douyin.com/", "https://www.tiktok.com/"};
    private static final String PREF = "site_cfg";
    private static final String K_SITE = "site";
    // 电脑版 UA：抖音 / TikTok 给桌面版网页（用户要求电脑版）
    private static final String MOBILE_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private WebView web;
    private TextView switchBtn;
    private int site;   // 0=抖音 1=TikTok

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        site = getSharedPreferences(PREF, MODE_PRIVATE).getInt(K_SITE, 0);

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#f5f5f5"));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);  // 视频自动播
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setUserAgentString(MOBILE_UA);              // 移动版页面
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setSupportZoom(false);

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
        web.setWebChromeClient(new WebChromeClient());

        // 右上角悬浮「切换」按钮
        float dp = getResources().getDisplayMetrics().density;
        switchBtn = new TextView(this);
        switchBtn.setText("切换");
        switchBtn.setTextColor(Color.WHITE);
        switchBtn.setTextSize(13);
        int padH = (int) (14 * dp), padV = (int) (7 * dp);
        switchBtn.setPadding(padH, padV, padH, padV);
        switchBtn.setBackgroundColor(Color.parseColor("#CC1c1c1e"));
        switchBtn.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.topMargin = (int) (28 * dp);   // 避开状态栏
        lp.rightMargin = (int) (12 * dp);
        switchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSwitchDialog(); }
        });

        FrameLayout root = new FrameLayout(this);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(switchBtn, lp);
        setContentView(root);

        if (savedInstanceState == null) web.loadUrl(URLS[site]);
        else web.restoreState(savedInstanceState);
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
                        web.loadUrl(URLS[which]);   // 换站即载，Cookie 各自独立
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
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
