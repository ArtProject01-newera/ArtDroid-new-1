package com.alfadesk.artdroid.utils;

import android.content.Context;
import android.net.Uri;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class BackupHelper {

    public static boolean exportToUri(Context context, Uri uri, ConfigManager config) {
        if (context == null || uri == null || config == null) return false;
        try {
            JSONObject payload = config.exportAllToJson();
            try (OutputStream out = context.getContentResolver().openOutputStream(uri)) {
                if (out == null) return false;
                out.write(payload.toString(2).getBytes(StandardCharsets.UTF_8));
                out.flush();
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean importFromUri(Context context, Uri uri, ConfigManager config) {
        if (context == null || uri == null || config == null) return false;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) return false;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            JSONObject obj = new JSONObject(sb.toString());
            return config.importAllFromJson(obj);
        } catch (Exception e) {
            return false;
        }
    }
}
