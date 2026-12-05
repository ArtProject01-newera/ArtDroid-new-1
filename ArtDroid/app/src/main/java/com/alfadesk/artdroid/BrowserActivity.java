package com.alfadesk.artdroid;

import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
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
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.alfadesk.artdroid.model.DesktopItem;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.LocaleHelper;
import com.alfadesk.artdroid.utils.ThemeHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class BrowserActivity extends AppCompatActivity {

    private static class BrowserTab {
        WebView webView;
        String title = "New Tab";
        String url = "https://www.google.com";
        boolean desktopMode = false;
    }

    private static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    private ConfigManager config;
    private LinearLayout tabsContainer;
    private FrameLayout webViewHost;
    private EditText etUrl;
    private ProgressBar progressBar;
    private Button btnDesktopMode;

    private final List<BrowserTab> tabs = new ArrayList<>();
    private int activeTabIndex = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        config = new ConfigManager(this);
        LocaleHelper.applyLanguage(config);
        ThemeHelper.applyNightMode(config);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_browser);

        tabsContainer = findViewById(R.id.browserTabsContainer);
        webViewHost = findViewById(R.id.browserWebViewContainer);
        etUrl = findViewById(R.id.etBrowserUrl);
        progressBar = findViewById(R.id.browserProgress);
        btnDesktopMode = findViewById(R.id.btnBrowserDesktopMode);

        ImageButton btnNewTab = findViewById(R.id.btnBrowserNewTab);
        ImageButton btnClose = findViewById(R.id.btnBrowserCloseActivity);
        ImageButton btnBack = findViewById(R.id.btnBrowserBack);
        ImageButton btnForward = findViewById(R.id.btnBrowserForward);
        ImageButton btnRefresh = findViewById(R.id.btnBrowserRefresh);
        ImageButton btnBookmark = findViewById(R.id.btnBrowserBookmark);
        Button btnMenu = findViewById(R.id.btnBrowserMenu);

        btnNewTab.setOnClickListener(v -> openNewTab("https://www.google.com"));
        btnClose.setOnClickListener(v -> finish());
        btnBack.setOnClickListener(v -> {
            WebView wv = getActiveWebView();
            if (wv != null && wv.canGoBack()) wv.goBack();
        });
        btnForward.setOnClickListener(v -> {
            WebView wv = getActiveWebView();
            if (wv != null && wv.canGoForward()) wv.goForward();
        });
        btnRefresh.setOnClickListener(v -> {
            WebView wv = getActiveWebView();
            if (wv != null) wv.reload();
        });
        btnBookmark.setOnClickListener(v -> toggleCurrentBookmark());
        btnDesktopMode.setOnClickListener(v -> toggleDesktopMode());
        btnMenu.setOnClickListener(this::showBrowserMenu);

        findViewById(R.id.btnQuickGoogle).setOnClickListener(v -> loadInActiveTab("https://www.google.com"));
        findViewById(R.id.btnQuickYoutube).setOnClickListener(v -> loadInActiveTab("https://www.youtube.com"));
        findViewById(R.id.btnQuickGmail).setOnClickListener(v -> loadInActiveTab("https://mail.google.com"));
        findViewById(R.id.btnQuickDrive).setOnClickListener(v -> loadInActiveTab("https://drive.google.com"));

        etUrl.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadInActiveTab(etUrl.getText().toString().trim());
                return true;
            }
            return false;
        });

        String initialUrl = getIntent().getStringExtra("url");
        if (initialUrl == null || initialUrl.trim().isEmpty()) {
            initialUrl = "https://www.google.com";
        }
        openNewTab(initialUrl);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                WebView wv = getActiveWebView();
                if (wv != null && wv.canGoBack()) {
                    wv.goBack();
                } else {
                    finish();
                }
            }
        });
    }

    private void openNewTab(String url) {
        BrowserTab tab = new BrowserTab();
        tab.url = normalizeUrl(url);
        WebView wv = new WebView(this);
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        CookieManager.getInstance().setAcceptCookie(true);

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String loadedUrl) {
                tab.url = loadedUrl;
                tab.title = view.getTitle() != null && !view.getTitle().isEmpty() ? view.getTitle() : loadedUrl;
                if (getActiveTab() == tab) {
                    etUrl.setText(loadedUrl);
                }
                config.addBrowserHistory(tab.title, loadedUrl);
                renderTabs();
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (getActiveTab() == tab) {
                    progressBar.setVisibility(newProgress < 100 ? View.VISIBLE : View.GONE);
                    progressBar.setProgress(newProgress);
                }
            }
        });

        wv.setDownloadListener((dlUrl, userAgent, contentDisposition, mimeType, contentLength) -> {
            try {
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(dlUrl));
                req.setMimeType(mimeType);
                req.addRequestHeader("User-Agent", userAgent);
                String fileName = URLUtil.guessFileName(dlUrl, contentDisposition, mimeType);
                req.setTitle(fileName);
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) dm.enqueue(req);
                Toast.makeText(BrowserActivity.this, "Downloading " + fileName, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(BrowserActivity.this, "Download failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        tab.webView = wv;
        tabs.add(tab);
        webViewHost.addView(wv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        switchToTab(tabs.size() - 1);
        wv.loadUrl(tab.url);
    }

    private void switchToTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        activeTabIndex = index;
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).webView.setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        BrowserTab active = tabs.get(index);
        etUrl.setText(active.url);
        btnDesktopMode.setText(active.desktopMode ? "PC: ON" : "PC");
        renderTabs();
    }

    private void closeTab(int index) {
        if (tabs.size() <= 1) {
            finish();
            return;
        }
        BrowserTab removed = tabs.remove(index);
        webViewHost.removeView(removed.webView);
        removed.webView.destroy();
        if (activeTabIndex >= tabs.size()) activeTabIndex = tabs.size() - 1;
        switchToTab(activeTabIndex);
    }

    private void renderTabs() {
        tabsContainer.removeAllViews();
        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            BrowserTab t = tabs.get(i);
            LinearLayout pill = new LinearLayout(this);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(android.view.Gravity.CENTER_VERTICAL);
            pill.setBackgroundResource(i == activeTabIndex ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
            pill.setPadding(20, 4, 12, 4);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            lp.setMarginEnd(dp(6));
            pill.setLayoutParams(lp);

            Button titleBtn = new Button(this);
            String label = t.title.length() > 14 ? t.title.substring(0, 14) + "…" : t.title;
            titleBtn.setText(label);
            titleBtn.setAllCaps(false);
            titleBtn.setTextSize(11f);
            titleBtn.setBackground(null);
            titleBtn.setPadding(0, 0, 8, 0);
            titleBtn.setMinimumWidth(0);
            titleBtn.setMinWidth(0);
            titleBtn.setTextColor(i == activeTabIndex ? 0xFFFFFFFF : getResources().getColor(R.color.art_text_primary));
            titleBtn.setOnClickListener(v -> switchToTab(idx));

            Button closeBtn = new Button(this);
            closeBtn.setText("×");
            closeBtn.setTextSize(13f);
            closeBtn.setBackground(null);
            closeBtn.setPadding(6, 0, 6, 0);
            closeBtn.setMinimumWidth(0);
            closeBtn.setMinWidth(0);
            closeBtn.setTextColor(i == activeTabIndex ? 0xFFFFFFFF : getResources().getColor(R.color.art_text_secondary));
            closeBtn.setOnClickListener(v -> closeTab(idx));

            pill.addView(titleBtn);
            pill.addView(closeBtn);
            tabsContainer.addView(pill);
        }
    }

    private void loadInActiveTab(String raw) {
        WebView wv = getActiveWebView();
        if (wv == null) return;
        wv.loadUrl(normalizeUrl(raw));
    }

    private String normalizeUrl(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "https://www.google.com";
        String trimmed = raw.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed;
        if (trimmed.contains(".") && !trimmed.contains(" ")) return "https://" + trimmed;
        return "https://www.google.com/search?q=" + Uri.encode(trimmed);
    }

    private void toggleDesktopMode() {
        BrowserTab tab = getActiveTab();
        if (tab == null) return;
        tab.desktopMode = !tab.desktopMode;
        WebSettings ws = tab.webView.getSettings();
        ws.setUserAgentString(tab.desktopMode ? DESKTOP_UA : null);
        btnDesktopMode.setText(tab.desktopMode ? "PC: ON" : "PC");
        tab.webView.reload();
    }

    private void toggleCurrentBookmark() {
        BrowserTab tab = getActiveTab();
        if (tab == null) return;
        JSONArray arr = config.getBookmarks();
        try {
            JSONArray next = new JSONArray();
            boolean removed = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (tab.url.equals(o.optString("url"))) {
                    removed = true;
                } else {
                    next.put(o);
                }
            }
            if (!removed) {
                JSONObject bm = new JSONObject();
                bm.put("title", tab.title);
                bm.put("url", tab.url);
                next.put(bm);
                Toast.makeText(this, "Bookmarked " + tab.title, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Bookmark removed", Toast.LENGTH_SHORT).show();
            }
            config.saveBookmarks(next);
        } catch (Exception ignored) {
        }
    }

    private void showBrowserMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, "Bookmarks");
        menu.getMenu().add(0, 2, 1, "History");
        menu.getMenu().add(0, 3, 2, "Add Website Shortcut to Desktop");
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) showBookmarksDialog();
            else if (item.getItemId() == 2) showHistoryDialog();
            else if (item.getItemId() == 3) addCurrentSiteToDesktop();
            return true;
        });
        menu.show();
    }

    private void showBookmarksDialog() {
        JSONArray arr = config.getBookmarks();
        if (arr.length() == 0) {
            Toast.makeText(this, "No bookmarks yet", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[arr.length()];
        String[] urls = new String[arr.length()];
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            labels[i] = o != null ? o.optString("title") : "";
            urls[i] = o != null ? o.optString("url") : "";
        }
        new AlertDialog.Builder(this)
                .setTitle("Bookmarks")
                .setItems(labels, (d, which) -> loadInActiveTab(urls[which]))
                .setNegativeButton("Close", null)
                .show();
    }

    private void showHistoryDialog() {
        JSONArray arr = config.getBrowserHistory();
        if (arr.length() == 0) {
            Toast.makeText(this, "History is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[arr.length()];
        String[] urls = new String[arr.length()];
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            labels[i] = o != null ? o.optString("title") + "\n" + o.optString("url") : "";
            urls[i] = o != null ? o.optString("url") : "";
        }
        new AlertDialog.Builder(this)
                .setTitle("Browsing History")
                .setItems(labels, (d, which) -> loadInActiveTab(urls[which]))
                .setNegativeButton("Close", null)
                .show();
    }

    private void addCurrentSiteToDesktop() {
        BrowserTab tab = getActiveTab();
        if (tab == null) return;
        List<DesktopItem> items = config.loadDesktopItems();
        int ws = config.getActiveWorkspace();
        int col = 3, row = 0;
        for (int c = 0; c < 10; c++) {
            boolean used = false;
            for (DesktopItem it : items) {
                if (it.workspaceIndex == ws && it.gridCol == c && it.gridRow == 0) {
                    used = true;
                    break;
                }
            }
            if (!used) { col = c; break; }
        }
        items.add(DesktopItem.createWeb(tab.title, tab.url, col, row, ws));
        config.saveDesktopItems(items);
        Toast.makeText(this, "Added website shortcut to Desktop", Toast.LENGTH_SHORT).show();
    }

    private BrowserTab getActiveTab() {
        return (activeTabIndex >= 0 && activeTabIndex < tabs.size()) ? tabs.get(activeTabIndex) : null;
    }

    private WebView getActiveWebView() {
        BrowserTab t = getActiveTab();
        return t != null ? t.webView : null;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        for (BrowserTab t : tabs) {
            t.webView.destroy();
        }
        super.onDestroy();
    }
}
