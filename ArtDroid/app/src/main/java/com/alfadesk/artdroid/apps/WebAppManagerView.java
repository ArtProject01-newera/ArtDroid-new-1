package com.alfadesk.artdroid.apps;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alfadesk.artdroid.BrowserActivity;
import com.alfadesk.artdroid.R;
import com.alfadesk.artdroid.model.WebAppEntry;
import com.alfadesk.artdroid.utils.ConfigManager;

import java.util.List;

public class WebAppManagerView {

    public static View create(Context context, BuiltInAppFactory.AppHostBridge bridge) {
        ConfigManager config = new ConfigManager(context);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(context.getResources().getColor(R.color.art_window_bg));
        root.setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 12));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText("Web Apps Manager");
        tvTitle.setTextSize(14.5f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.art_text_primary));
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnAdd = new Button(context);
        btnAdd.setText("+ Add Web App");
        btnAdd.setAllCaps(false);
        btnAdd.setTextSize(11.5f);
        btnAdd.setMinWidth(0);
        btnAdd.setMinimumWidth(0);
        btnAdd.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        btnAdd.setBackgroundResource(R.drawable.bg_button_primary);
        btnAdd.setTextColor(0xFFFFFFFF);
        btnAdd.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 32)));
        header.addView(tvTitle);
        header.addView(btnAdd);
        root.addView(header);

        ScrollView scroll = new ScrollView(context);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = dp(context, 10);
        scroll.setLayoutParams(scrollLp);

        LinearLayout listLayout = new LinearLayout(context);
        listLayout.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listLayout);
        root.addView(scroll);

        final Runnable[] renderHolder = new Runnable[1];
        renderHolder[0] = () -> {
            listLayout.removeAllViews();
            List<WebAppEntry> apps = config.getWebApps();
            if (apps.isEmpty()) {
                TextView empty = new TextView(context);
                empty.setText("No saved Web Apps yet. Tap '+ Add Web App' to add one.");
                empty.setTextColor(context.getResources().getColor(R.color.art_text_secondary));
                empty.setPadding(0, dp(context, 16), 0, dp(context, 16));
                listLayout.addView(empty);
                return;
            }

            for (int i = 0; i < apps.size(); i++) {
                final int idx = i;
                WebAppEntry entry = apps.get(i);

                LinearLayout card = new LinearLayout(context);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackgroundResource(R.drawable.bg_button_subtle);
                card.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cLp.bottomMargin = dp(context, 8);
                card.setLayoutParams(cLp);

                TextView tvName = new TextView(context);
                tvName.setText(entry.name);
                tvName.setTextSize(13.5f);
                tvName.setTypeface(null, android.graphics.Typeface.BOLD);
                tvName.setTextColor(context.getResources().getColor(R.color.art_text_primary));

                TextView tvUrl = new TextView(context);
                tvUrl.setText(entry.url + " · " + (entry.openFloating ? "Floating Window" : "Full Browser")
                        + (entry.desktopMode ? " · PC UA" : ""));
                tvUrl.setTextSize(11f);
                tvUrl.setTextColor(context.getResources().getColor(R.color.art_text_secondary));

                LinearLayout actions = new LinearLayout(context);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                aLp.topMargin = dp(context, 8);
                actions.setLayoutParams(aLp);

                Button btnOpen = makeSmallBtn(context, "Open", true);
                btnOpen.setOnClickListener(v -> {
                    if (entry.openFloating && bridge != null) {
                        bridge.openWebAppFloating(entry.name, entry.url, entry.desktopMode);
                    } else {
                        Intent intent = new Intent(context, BrowserActivity.class);
                        intent.putExtra("url", entry.url);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(intent);
                    }
                });

                Button btnDesktop = makeSmallBtn(context, "Desktop", false);
                btnDesktop.setOnClickListener(v -> {
                    if (bridge != null) {
                        bridge.addWebAppToDesktop(entry);
                        Toast.makeText(context, "Pinned " + entry.name + " to Desktop", Toast.LENGTH_SHORT).show();
                    }
                });

                Button btnDelete = makeSmallBtn(context, "Remove", false);
                btnDelete.setOnClickListener(v -> {
                    apps.remove(idx);
                    config.saveWebApps(apps);
                    renderHolder[0].run();
                });

                actions.addView(btnOpen);
                actions.addView(btnDesktop);
                actions.addView(btnDelete);

                card.addView(tvName);
                card.addView(tvUrl);
                card.addView(actions);
                listLayout.addView(card);
            }
        };

        btnAdd.setOnClickListener(v -> {
            LinearLayout form = new LinearLayout(context);
            form.setOrientation(LinearLayout.VERTICAL);
            form.setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 4));

            EditText etName = new EditText(context);
            etName.setHint("App Name (e.g. GitHub)");
            EditText etUrl = new EditText(context);
            etUrl.setHint("URL (e.g. https://github.com)");
            CheckBox cbDesktop = new CheckBox(context);
            cbDesktop.setText("Use Desktop Browser Mode");
            cbDesktop.setChecked(true);
            CheckBox cbFloating = new CheckBox(context);
            cbFloating.setText("Open in Floating Window");
            cbFloating.setChecked(true);

            form.addView(etName);
            form.addView(etUrl);
            form.addView(cbDesktop);
            form.addView(cbFloating);

            new AlertDialog.Builder(context)
                    .setTitle("New Web App")
                    .setView(form)
                    .setPositiveButton(R.string.save, (d, w) -> {
                        String url = etUrl.getText().toString().trim();
                        if (url.isEmpty()) return;
                        if (!url.startsWith("http://") && !url.startsWith("https://")) {
                            url = "https://" + url;
                        }
                        String name = etName.getText().toString().trim();
                        if (name.isEmpty()) name = url;
                        List<WebAppEntry> list = config.getWebApps();
                        list.add(new WebAppEntry(name, url, cbDesktop.isChecked(), cbFloating.isChecked()));
                        config.saveWebApps(list);
                        renderHolder[0].run();
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        });

        renderHolder[0].run();
        return root;
    }

    private static Button makeSmallBtn(Context context, String text, boolean primary) {
        Button b = new Button(context);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(11f);
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        b.setPadding(dp(context, 10), 0, dp(context, 10), 0);
        b.setBackgroundResource(primary ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
        b.setTextColor(primary ? 0xFFFFFFFF : context.getResources().getColor(R.color.art_text_primary));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 30));
        lp.setMarginEnd(dp(context, 6));
        b.setLayoutParams(lp);
        return b;
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
