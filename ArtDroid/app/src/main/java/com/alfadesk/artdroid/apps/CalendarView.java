package com.alfadesk.artdroid.apps;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.TextView;

import com.alfadesk.artdroid.R;
import com.alfadesk.artdroid.utils.ConfigManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class CalendarView {

    public static View create(Context context) {
        View root = LayoutInflater.from(context).inflate(R.layout.view_calendar, null, false);
        ConfigManager config = new ConfigManager(context);

        TextView tvMonthYear = root.findViewById(R.id.tvCalMonthYear);
        GridLayout grid = root.findViewById(R.id.calGrid);
        EditText etEvent = root.findViewById(R.id.etCalEvent);
        Button btnAdd = root.findViewById(R.id.btnCalAddEvent);
        TextView tvEvents = root.findViewById(R.id.tvCalEvents);
        Button btnPrev = root.findViewById(R.id.btnCalPrev);
        Button btnNext = root.findViewById(R.id.btnCalNext);

        final Calendar cursor = Calendar.getInstance();
        final String[] selectedKey = new String[]{
                new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cursor.getTime())
        };

        Runnable refreshEventsText = () -> {
            JSONObject all = config.getCalendarEvents();
            JSONArray arr = all.optJSONArray(selectedKey[0]);
            if (arr == null || arr.length() == 0) {
                tvEvents.setText(selectedKey[0] + ": No events");
            } else {
                StringBuilder sb = new StringBuilder(selectedKey[0]).append(": ");
                for (int i = 0; i < arr.length(); i++) {
                    if (i > 0) sb.append(" · ");
                    sb.append(arr.optString(i));
                }
                tvEvents.setText(sb.toString());
            }
        };

        final Runnable[] renderGrid = new Runnable[1];
        renderGrid[0] = () -> {
            grid.removeAllViews();
            tvMonthYear.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cursor.getTime()));

            String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
            for (String d : days) {
                TextView hd = new TextView(context);
                hd.setText(d);
                hd.setGravity(Gravity.CENTER);
                hd.setTextSize(11f);
                hd.setTextColor(context.getResources().getColor(R.color.art_text_secondary));
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = 0;
                lp.height = 0;
                lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                hd.setLayoutParams(lp);
                grid.addView(hd);
            }

            Calendar temp = (Calendar) cursor.clone();
            temp.set(Calendar.DAY_OF_MONTH, 1);
            int firstDow = temp.get(Calendar.DAY_OF_WEEK) - 1;
            int maxDay = temp.getActualMaximum(Calendar.DAY_OF_MONTH);
            JSONObject allEvents = config.getCalendarEvents();

            for (int i = 0; i < 42; i++) {
                Button cell = new Button(context);
                cell.setAllCaps(false);
                cell.setTextSize(11f);
                cell.setPadding(0, 0, 0, 0);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = 0;
                lp.height = 0;
                lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                lp.setMargins(2, 2, 2, 2);
                cell.setLayoutParams(lp);

                int dayNum = i - firstDow + 1;
                if (dayNum >= 1 && dayNum <= maxDay) {
                    Calendar dayCal = (Calendar) temp.clone();
                    dayCal.set(Calendar.DAY_OF_MONTH, dayNum);
                    String dateKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(dayCal.getTime());
                    boolean hasEvents = allEvents.optJSONArray(dateKey) != null && allEvents.optJSONArray(dateKey).length() > 0;
                    cell.setText(hasEvents ? (dayNum + "•") : String.valueOf(dayNum));
                    boolean isSel = dateKey.equals(selectedKey[0]);
                    cell.setBackgroundResource(isSel ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
                    cell.setTextColor(isSel ? 0xFFFFFFFF : context.getResources().getColor(R.color.art_text_primary));
                    cell.setOnClickListener(v -> {
                        selectedKey[0] = dateKey;
                        refreshEventsText.run();
                        renderGrid[0].run();
                    });
                } else {
                    cell.setText("");
                    cell.setBackground(null);
                    cell.setEnabled(false);
                }
                grid.addView(cell);
            }
            refreshEventsText.run();
        };

        btnPrev.setOnClickListener(v -> {
            cursor.add(Calendar.MONTH, -1);
            renderGrid[0].run();
        });
        btnNext.setOnClickListener(v -> {
            cursor.add(Calendar.MONTH, 1);
            renderGrid[0].run();
        });
        btnAdd.setOnClickListener(v -> {
            String txt = etEvent.getText().toString().trim();
            if (txt.isEmpty()) return;
            try {
                JSONObject all = config.getCalendarEvents();
                JSONArray arr = all.optJSONArray(selectedKey[0]);
                if (arr == null) arr = new JSONArray();
                arr.put(txt);
                all.put(selectedKey[0], arr);
                config.saveCalendarEvents(all);
                etEvent.setText("");
                renderGrid[0].run();
            } catch (Exception ignored) {
            }
        });

        renderGrid[0].run();
        return root;
    }
}
