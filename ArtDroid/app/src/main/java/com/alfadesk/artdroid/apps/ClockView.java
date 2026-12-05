package com.alfadesk.artdroid.apps;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.alfadesk.artdroid.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ClockView {

    public static View create(Context context) {
        View root = LayoutInflater.from(context).inflate(R.layout.view_clock, null, false);
        TextView tvTime = root.findViewById(R.id.tvClockBigTime);
        TextView tvDate = root.findViewById(R.id.tvClockBigDate);
        View controls = root.findViewById(R.id.clockPaneControls);
        EditText etTimerSec = root.findViewById(R.id.etTimerSeconds);
        Button btnStartPause = root.findViewById(R.id.btnClockStartPause);
        Button btnReset = root.findViewById(R.id.btnClockReset);

        Button tabWorld = root.findViewById(R.id.btnClockTabWorld);
        Button tabStopwatch = root.findViewById(R.id.btnClockTabStopwatch);
        Button tabTimer = root.findViewById(R.id.btnClockTabTimer);

        final int[] mode = new int[]{0}; // 0=clock, 1=stopwatch, 2=timer
        final boolean[] running = new boolean[]{false};
        final long[] stopwatchMs = new long[]{0L};
        final long[] timerRemainingMs = new long[]{60000L};
        final long[] lastTick = new long[]{0L};

        Handler handler = new Handler(Looper.getMainLooper());
        Runnable ticker = new Runnable() {
            @Override
            public void run() {
                if (!root.isAttachedToWindow()) return;
                long now = System.currentTimeMillis();
                if (mode[0] == 0) {
                    Date d = new Date();
                    tvTime.setText(new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(d));
                    tvDate.setText(new SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(d));
                } else if (mode[0] == 1) {
                    if (running[0]) {
                        stopwatchMs[0] += (now - lastTick[0]);
                        lastTick[0] = now;
                    }
                    tvTime.setText(formatDuration(stopwatchMs[0]));
                    tvDate.setText(running[0] ? "Stopwatch running" : "Stopwatch paused");
                } else if (mode[0] == 2) {
                    if (running[0]) {
                        timerRemainingMs[0] -= (now - lastTick[0]);
                        lastTick[0] = now;
                        if (timerRemainingMs[0] <= 0) {
                            timerRemainingMs[0] = 0;
                            running[0] = false;
                            btnStartPause.setText("Start");
                            Toast.makeText(context, "Timer finished!", Toast.LENGTH_SHORT).show();
                        }
                    }
                    tvTime.setText(formatDuration(timerRemainingMs[0]));
                    tvDate.setText(running[0] ? "Countdown running" : "Timer ready");
                }
                handler.postDelayed(this, 100);
            }
        };

        Runnable updateTabs = () -> {
            tabWorld.setBackgroundResource(mode[0] == 0 ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
            tabStopwatch.setBackgroundResource(mode[0] == 1 ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
            tabTimer.setBackgroundResource(mode[0] == 2 ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
            controls.setVisibility(mode[0] == 0 ? View.GONE : View.VISIBLE);
            etTimerSec.setVisibility(mode[0] == 2 ? View.VISIBLE : View.GONE);
        };

        tabWorld.setOnClickListener(v -> { mode[0] = 0; running[0] = false; updateTabs.run(); });
        tabStopwatch.setOnClickListener(v -> { mode[0] = 1; running[0] = false; btnStartPause.setText("Start"); updateTabs.run(); });
        tabTimer.setOnClickListener(v -> {
            mode[0] = 2; running[0] = false; btnStartPause.setText("Start");
            try {
                timerRemainingMs[0] = Long.parseLong(etTimerSec.getText().toString().trim()) * 1000L;
            } catch (Exception e) {
                timerRemainingMs[0] = 60000L;
            }
            updateTabs.run();
        });

        btnStartPause.setOnClickListener(v -> {
            if (!running[0]) {
                if (mode[0] == 2 && timerRemainingMs[0] <= 0) {
                    try {
                        timerRemainingMs[0] = Long.parseLong(etTimerSec.getText().toString().trim()) * 1000L;
                    } catch (Exception e) {
                        timerRemainingMs[0] = 60000L;
                    }
                }
                lastTick[0] = System.currentTimeMillis();
                running[0] = true;
                btnStartPause.setText("Pause");
            } else {
                running[0] = false;
                btnStartPause.setText("Start");
            }
        });

        btnReset.setOnClickListener(v -> {
            running[0] = false;
            btnStartPause.setText("Start");
            if (mode[0] == 1) stopwatchMs[0] = 0L;
            if (mode[0] == 2) {
                try {
                    timerRemainingMs[0] = Long.parseLong(etTimerSec.getText().toString().trim()) * 1000L;
                } catch (Exception e) {
                    timerRemainingMs[0] = 60000L;
                }
            }
        });

        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { handler.post(ticker); }
            @Override public void onViewDetachedFromWindow(View v) { handler.removeCallbacks(ticker); }
        });

        updateTabs.run();
        return root;
    }

    private static String formatDuration(long ms) {
        long totalSec = ms / 1000;
        long hrs = totalSec / 3600;
        long mins = (totalSec % 3600) / 60;
        long secs = totalSec % 60;
        if (hrs > 0) return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs);
        return String.format(Locale.US, "%02d:%02d.%d", mins, secs, (ms % 1000) / 100);
    }
}
