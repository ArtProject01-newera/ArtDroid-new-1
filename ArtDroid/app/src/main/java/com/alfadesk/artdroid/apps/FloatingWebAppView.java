package com.alfadesk.artdroid.apps;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import com.alfadesk.artdroid.BrowserActivity;
import com.alfadesk.artdroid.R;

public class FloatingWebAppView {

    private static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    public static View create(Context context, String initialUrl, boolean initialDesktopMode) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int pad = dp(context, 6);
        LinearLayout toolbar = new LinearLayout(context);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(pad, pad, pad, pad);
        toolbar.setBackgroundColor(context.getResources().getColor(R.color.art_surface_card));

        ImageButton btnBack = makeIconBtn(context, R.drawable.ic_back, "Back");
        ImageButton btnForward = makeIconBtn(context, R.drawable.ic_forward, "Forward");
        ImageButton btnRefresh = makeIconBtn(context, R.drawable.ic_refresh, "Refresh");

        EditText etUrl = new EditText(context);
        etUrl.setSingleLine(true);
        etUrl.setImeOptions(EditorInfo.IME_ACTION_GO);
        etUrl.setTextSize(12f);
        etUrl.setTextColor(context.getResources().getColor(R.color.art_text_primary));
        etUrl.setBackgroundResource(R.drawable.bg_search_box);
        etUrl.setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4));
        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(0, dp(context, 32), 1f);
        urlLp.setMarginStart(dp(context, 4));
        urlLp.setMarginEnd(dp(context, 4));
        etUrl.setLayoutParams(urlLp);

        Button btnDesktop = new Button(context);
        btnDesktop.setAllCaps(false);
        btnDesktop.setTextSize(11f);
        btnDesktop.setMinimumWidth(0);
        btnDesktop.setMinWidth(0);
        btnDesktop.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        btnDesktop.setBackgroundResource(R.drawable.bg_button_subtle);
        btnDesktop.setTextColor(context.getResources().getColor(R.color.art_text_primary));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 30));
        dLp.setMarginEnd(dp(context, 4));
        btnDesktop.setLayoutParams(dLp);

        Button btnPopOut = new Button(context);
        btnPopOut.setText("Full");
        btnPopOut.setAllCaps(false);
        btnPopOut.setTextSize(11f);
        btnPopOut.setMinimumWidth(0);
        btnPopOut.setMinWidth(0);
        btnPopOut.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        btnPopOut.setBackgroundResource(R.drawable.bg_button_primary);
        btnPopOut.setTextColor(0xFFFFFFFF);
        btnPopOut.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 30)));

        toolbar.addView(btnBack);
        toolbar.addView(btnForward);
        toolbar.addView(btnRefresh);
        toolbar.addView(etUrl);
        toolbar.addView(btnDesktop);
        toolbar.addView(btnPopOut);

        ProgressBar progress = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        progress.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 3)));

        WebView webView = new WebView(context);
        webView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final boolean[] desktopMode = new boolean[]{initialDesktopMode};
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setUserAgentString(desktopMode[0] ? DESKTOP_UA : null);
        btnDesktop.setText(desktopMode[0] ? "PC: ON" : "PC");
        CookieManager.getInstance().setAcceptCookie(true);

        String startUrl = normalizeUrl(initialUrl);
        etUrl.setText(startUrl);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                etUrl.setText(url);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setVisibility(newProgress < 100 ? View.VISIBLE : View.GONE);
                progress.setProgress(newProgress);
            }
        });

        webView.setDownloadListener((dlUrl, ua, cd, mime, len) -> {
            try {
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(dlUrl));
                req.setMimeType(mime);
                req.addRequestHeader("User-Agent", ua);
                String fileName = URLUtil.guessFileName(dlUrl, cd, mime);
                req.setTitle(fileName);
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                DownloadManager dm = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) dm.enqueue(req);
                Toast.makeText(context, "Downloading " + fileName, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(context, "Download failed", Toast.LENGTH_SHORT).show();
            }
        });

        btnBack.setOnClickListener(v -> {
            if (webView.canGoBack()) webView.goBack();
        });
        btnForward.setOnClickListener(v -> {
            if (webView.canGoForward()) webView.goForward();
        });
        btnRefresh.setOnClickListener(v -> webView.reload());

        etUrl.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH) {
                webView.loadUrl(normalizeUrl(etUrl.getText().toString()));
                return true;
            }
            return false;
        });

        btnDesktop.setOnClickListener(v -> {
            desktopMode[0] = !desktopMode[0];
            ws.setUserAgentString(desktopMode[0] ? DESKTOP_UA : null);
            btnDesktop.setText(desktopMode[0] ? "PC: ON" : "PC");
            webView.reload();
        });

        btnPopOut.setOnClickListener(v -> {
            Intent intent = new Intent(context, BrowserActivity.class);
            intent.putExtra("url", webView.getUrl() != null ? webView.getUrl() : startUrl);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        });

        root.addView(toolbar);
        root.addView(progress);
        root.addView(webView);
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                webView.destroy();
            }
        });

        webView.loadUrl(startUrl);
        return root;
    }

    private static ImageButton makeIconBtn(Context context, int resId, String desc) {
        ImageButton btn = new ImageButton(context);
        btn.setImageResource(resId);
        btn.setContentDescription(desc);
        btn.setBackgroundResource(R.drawable.bg_button_subtle);
        int sz = dp(context, 30);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
        lp.setMarginEnd(dp(context, 4));
        btn.setLayoutParams(lp);
        btn.setPadding(dp(context, 6), dp(context, 6), dp(context, 6), dp(context, 6));
        return btn;
    }

    private static String normalizeUrl(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "https://www.google.com";
        String trimmed = raw.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed;
        if (trimmed.contains(".") && !trimmed.contains(" ")) return "https://" + trimmed;
        return "https://www.google.com/search?q=" + Uri.encode(trimmed);
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
