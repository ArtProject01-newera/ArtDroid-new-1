package com.alfadesk.artdroid.utils;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import com.alfadesk.artdroid.model.DesktopItem;

import java.util.ArrayList;
import java.util.List;

public class ClipboardHelper {
    private static ClipboardHelper instance;
    private final List<String> textHistory = new ArrayList<>();
    private DesktopItem copiedDesktopItem;
    private String copiedFilePath;
    private boolean isMoveOperation = false;

    private ClipboardHelper() {}

    public static synchronized ClipboardHelper getInstance() {
        if (instance == null) {
            instance = new ClipboardHelper();
        }
        return instance;
    }

    public void copyText(Context context, String text) {
        if (text == null || text.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("ArtDroid", text));
        }
        addHistoryEntry(text);
    }

    public String getCurrentClipboardText(Context context) {
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence seq = cm.getPrimaryClip().getItemAt(0).coerceToText(context);
            if (seq != null) {
                String txt = seq.toString();
                addHistoryEntry(txt);
                return txt;
            }
        }
        return textHistory.isEmpty() ? "" : textHistory.get(0);
    }

    public void addHistoryEntry(String text) {
        if (text == null || text.trim().isEmpty()) return;
        textHistory.remove(text);
        textHistory.add(0, text);
        if (textHistory.size() > 20) {
            textHistory.remove(textHistory.size() - 1);
        }
    }

    public List<String> getTextHistory() {
        return new ArrayList<>(textHistory);
    }

    public void setCopiedDesktopItem(DesktopItem item) {
        this.copiedDesktopItem = item;
    }

    public DesktopItem getCopiedDesktopItem() {
        return copiedDesktopItem;
    }

    public void setFileClipboard(String path, boolean move) {
        this.copiedFilePath = path;
        this.isMoveOperation = move;
    }

    public String getCopiedFilePath() {
        return copiedFilePath;
    }

    public boolean isMoveOperation() {
        return isMoveOperation;
    }

    public void clearFileClipboard() {
        this.copiedFilePath = null;
        this.isMoveOperation = false;
    }
}
