package com.alfadesk.artdroid.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

public class WebAppEntry {
    public String id;
    public String name;
    public String url;
    public boolean desktopMode;
    public boolean openFloating;

    public WebAppEntry() {
        this.id = UUID.randomUUID().toString();
        this.desktopMode = true;
        this.openFloating = true;
    }

    public WebAppEntry(String name, String url, boolean desktopMode, boolean openFloating) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.url = url;
        this.desktopMode = desktopMode;
        this.openFloating = openFloating;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id != null ? id : UUID.randomUUID().toString());
        obj.put("name", name != null ? name : "Web App");
        obj.put("url", url != null ? url : "https://www.google.com");
        obj.put("desktopMode", desktopMode);
        obj.put("openFloating", openFloating);
        return obj;
    }

    public static WebAppEntry fromJson(JSONObject obj) {
        WebAppEntry entry = new WebAppEntry();
        if (obj == null) return entry;
        entry.id = obj.optString("id", UUID.randomUUID().toString());
        entry.name = obj.optString("name", "Web App");
        entry.url = obj.optString("url", "https://www.google.com");
        entry.desktopMode = obj.optBoolean("desktopMode", true);
        entry.openFloating = obj.optBoolean("openFloating", true);
        return entry;
    }
}
