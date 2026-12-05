package com.alfadesk.artdroid.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class DesktopItem {
    public static final String TYPE_APP = "app";
    public static final String TYPE_BUILTIN = "builtin";
    public static final String TYPE_FOLDER = "folder";
    public static final String TYPE_WEB = "web";
    public static final String TYPE_WIDGET_SYSTEM = "widget_system";
    public static final String TYPE_WIDGET_NOTE = "widget_note";
    public static final String TYPE_WIDGET_TOOLS = "widget_tools";

    public String id;
    public String type;
    public String title;
    public String packageName;
    public String activityName;
    public String builtinKey;
    public String url;
    public String customIconUri;
    public String noteText;
    public boolean openFloating = true;
    public int gridCol;
    public int gridRow;
    public int workspaceIndex;
    public List<DesktopItem> children = new ArrayList<>();

    public DesktopItem() {
        this.id = UUID.randomUUID().toString();
    }

    public static DesktopItem createBuiltin(String title, String builtinKey, int col, int row, int workspace) {
        DesktopItem item = new DesktopItem();
        item.type = TYPE_BUILTIN;
        item.title = title;
        item.builtinKey = builtinKey;
        item.gridCol = col;
        item.gridRow = row;
        item.workspaceIndex = workspace;
        return item;
    }

    public static DesktopItem createApp(String title, String packageName, String activityName, int col, int row, int workspace) {
        DesktopItem item = new DesktopItem();
        item.type = TYPE_APP;
        item.title = title;
        item.packageName = packageName;
        item.activityName = activityName;
        item.gridCol = col;
        item.gridRow = row;
        item.workspaceIndex = workspace;
        return item;
    }

    public static DesktopItem createWeb(String title, String url, int col, int row, int workspace) {
        DesktopItem item = new DesktopItem();
        item.type = TYPE_WEB;
        item.title = title;
        item.url = url;
        item.gridCol = col;
        item.gridRow = row;
        item.workspaceIndex = workspace;
        return item;
    }

    public static DesktopItem createFolder(String title, int col, int row, int workspace) {
        DesktopItem item = new DesktopItem();
        item.type = TYPE_FOLDER;
        item.title = title;
        item.gridCol = col;
        item.gridRow = row;
        item.workspaceIndex = workspace;
        return item;
    }

    public static DesktopItem createSystemWidget(int col, int row, int workspace) {
        DesktopItem item = new DesktopItem();
        item.type = TYPE_WIDGET_SYSTEM;
        item.title = "System Monitor";
        item.gridCol = col;
        item.gridRow = row;
        item.workspaceIndex = workspace;
        return item;
    }

    public static DesktopItem createNoteWidget(String noteText, int col, int row, int workspace) {
        DesktopItem item = new DesktopItem();
        item.type = TYPE_WIDGET_NOTE;
        item.title = "Sticky Note";
        item.noteText = noteText != null ? noteText : "";
        item.gridCol = col;
        item.gridRow = row;
        item.workspaceIndex = workspace;
        return item;
    }

    public static DesktopItem createToolsWidget(int col, int row, int workspace) {
        DesktopItem item = new DesktopItem();
        item.type = TYPE_WIDGET_TOOLS;
        item.title = "Quick Tools";
        item.gridCol = col;
        item.gridRow = row;
        item.workspaceIndex = workspace;
        return item;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("type", type);
        obj.put("title", title);
        obj.put("packageName", packageName != null ? packageName : "");
        obj.put("activityName", activityName != null ? activityName : "");
        obj.put("builtinKey", builtinKey != null ? builtinKey : "");
        obj.put("url", url != null ? url : "");
        obj.put("customIconUri", customIconUri != null ? customIconUri : "");
        obj.put("noteText", noteText != null ? noteText : "");
        obj.put("openFloating", openFloating);
        obj.put("gridCol", gridCol);
        obj.put("gridRow", gridRow);
        obj.put("workspaceIndex", workspaceIndex);

        JSONArray childArr = new JSONArray();
        for (DesktopItem child : children) {
            childArr.put(child.toJson());
        }
        obj.put("children", childArr);
        return obj;
    }

    public static DesktopItem fromJson(JSONObject obj) throws JSONException {
        DesktopItem item = new DesktopItem();
        item.id = obj.optString("id", UUID.randomUUID().toString());
        item.type = obj.optString("type", TYPE_APP);
        item.title = obj.optString("title", "Shortcut");
        item.packageName = obj.optString("packageName", "");
        item.activityName = obj.optString("activityName", "");
        item.builtinKey = obj.optString("builtinKey", "");
        item.url = obj.optString("url", "");
        item.customIconUri = obj.optString("customIconUri", "");
        item.noteText = obj.optString("noteText", "");
        item.openFloating = obj.optBoolean("openFloating", true);
        item.gridCol = obj.optInt("gridCol", 0);
        item.gridRow = obj.optInt("gridRow", 0);
        item.workspaceIndex = obj.optInt("workspaceIndex", 0);

        JSONArray arr = obj.optJSONArray("children");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject c = arr.optJSONObject(i);
                if (c != null) {
                    item.children.add(fromJson(c));
                }
            }
        }
        return item;
    }
}
