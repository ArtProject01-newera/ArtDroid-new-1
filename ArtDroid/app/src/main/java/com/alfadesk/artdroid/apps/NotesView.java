package com.alfadesk.artdroid.apps;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import com.alfadesk.artdroid.R;
import com.alfadesk.artdroid.utils.ConfigManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class NotesView {

    public static View create(Context context) {
        View root = LayoutInflater.from(context).inflate(R.layout.view_notes, null, false);
        ConfigManager config = new ConfigManager(context);

        ListView lv = root.findViewById(R.id.lvNotesList);
        EditText etTitle = root.findViewById(R.id.etNoteTitle);
        EditText etBody = root.findViewById(R.id.etNoteBody);
        Button btnNew = root.findViewById(R.id.btnNoteNew);
        Button btnSave = root.findViewById(R.id.btnNoteSave);
        Button btnDelete = root.findViewById(R.id.btnNoteDelete);

        final List<JSONObject> notes = new ArrayList<>();
        final List<String> titles = new ArrayList<>();
        final int[] activeIndex = new int[]{-1};

        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_list_item_1, titles);
        lv.setAdapter(adapter);

        Runnable loadNotes = () -> {
            notes.clear();
            titles.clear();
            try {
                JSONArray arr = new JSONArray(config.getNotesJson());
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    notes.add(o);
                    titles.add(o.optString("title", "Untitled"));
                }
            } catch (Exception ignored) {
            }
            adapter.notifyDataSetChanged();
        };

        Runnable persistNotes = () -> {
            JSONArray arr = new JSONArray();
            for (JSONObject o : notes) arr.put(o);
            config.saveNotesJson(arr.toString());
        };

        loadNotes.run();
        if (!notes.isEmpty()) {
            activeIndex[0] = 0;
            etTitle.setText(notes.get(0).optString("title"));
            etBody.setText(notes.get(0).optString("body"));
        }

        lv.setOnItemClickListener((parent, view, pos, id) -> {
            activeIndex[0] = pos;
            etTitle.setText(notes.get(pos).optString("title"));
            etBody.setText(notes.get(pos).optString("body"));
        });

        btnNew.setOnClickListener(v -> {
            activeIndex[0] = -1;
            etTitle.setText("");
            etBody.setText("");
            etTitle.requestFocus();
        });

        btnSave.setOnClickListener(v -> {
            String t = etTitle.getText().toString().trim();
            String b = etBody.getText().toString();
            if (t.isEmpty()) t = "Untitled Note";
            try {
                JSONObject o = new JSONObject();
                o.put("title", t);
                o.put("body", b);
                o.put("updated", System.currentTimeMillis());
                if (activeIndex[0] >= 0 && activeIndex[0] < notes.size()) {
                    notes.set(activeIndex[0], o);
                    titles.set(activeIndex[0], t);
                } else {
                    notes.add(0, o);
                    titles.add(0, t);
                    activeIndex[0] = 0;
                }
                persistNotes.run();
                adapter.notifyDataSetChanged();
                Toast.makeText(context, "Note saved", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {
            }
        });

        btnDelete.setOnClickListener(v -> {
            if (activeIndex[0] >= 0 && activeIndex[0] < notes.size()) {
                notes.remove(activeIndex[0]);
                titles.remove(activeIndex[0]);
                persistNotes.run();
                adapter.notifyDataSetChanged();
                activeIndex[0] = -1;
                etTitle.setText("");
                etBody.setText("");
            }
        });

        return root;
    }
}
