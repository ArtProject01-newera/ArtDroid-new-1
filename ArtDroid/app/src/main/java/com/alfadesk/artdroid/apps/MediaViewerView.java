package com.alfadesk.artdroid.apps;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.pdf.PdfRenderer;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import com.alfadesk.artdroid.R;
import com.alfadesk.artdroid.utils.ConfigManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MediaViewerView {

    public enum Mode {
        PHOTOS, MUSIC, VIDEO, PDF, TEXT_EDITOR
    }

    public static View create(Context context, Mode mode, String initialPath, BuiltInAppFactory.AppHostBridge bridge) {
        View root = LayoutInflater.from(context).inflate(R.layout.view_media_viewer, null, false);
        ConfigManager config = new ConfigManager(context);

        TextView tvTitle = root.findViewById(R.id.tvMediaTitle);
        Button btnPrev = root.findViewById(R.id.btnMediaPrev);
        Button btnNext = root.findViewById(R.id.btnMediaNext);
        Button btnAction = root.findViewById(R.id.btnMediaAction);

        ImageView ivImage = root.findViewById(R.id.ivMediaImage);
        VideoView vvVideo = root.findViewById(R.id.vvMediaVideo);
        EditText etText = root.findViewById(R.id.etTextEditorContent);
        View musicPane = root.findViewById(R.id.musicPlayerPane);
        TextView tvMusicTrack = root.findViewById(R.id.tvMusicTrack);
        SeekBar sbMusic = root.findViewById(R.id.sbMusicSeek);
        Button btnMusicPlay = root.findViewById(R.id.btnMusicPlayPause);
        TextView tvEmpty = root.findViewById(R.id.tvMediaEmpty);

        final List<File> mediaList = new ArrayList<>();
        final int[] index = new int[]{0};
        final MediaPlayer[] player = new MediaPlayer[]{null};
        final PdfRenderer[] pdfRenderer = new PdfRenderer[]{null};
        final ParcelFileDescriptor[] pdfFd = new ParcelFileDescriptor[]{null};
        final int[] pdfPageIndex = new int[]{0};
        final File[] currentTextFile = new File[]{initialPath != null ? new File(initialPath) : null};
        final Handler handler = new Handler(Looper.getMainLooper());

        if (mode == Mode.TEXT_EDITOR) {
            btnPrev.setVisibility(View.GONE);
            btnNext.setVisibility(View.GONE);
            btnAction.setText("Save File");
            etText.setVisibility(View.VISIBLE);

            if (currentTextFile[0] != null && currentTextFile[0].exists()) {
                tvTitle.setText(currentTextFile[0].getName());
                etText.setText(readTextFile(currentTextFile[0]));
            } else {
                tvTitle.setText("Untitled.txt");
            }

            btnAction.setOnClickListener(v -> {
                if (currentTextFile[0] == null) {
                    EditText nameIn = new EditText(context);
                    nameIn.setHint("filename.txt");
                    new AlertDialog.Builder(context)
                            .setTitle("Save Text File to Documents")
                            .setView(nameIn)
                            .setPositiveButton("Save", (d, w) -> {
                                String fn = nameIn.getText().toString().trim();
                                if (fn.isEmpty()) fn = "note_" + System.currentTimeMillis() + ".txt";
                                File docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
                                if (!docs.exists()) docs.mkdirs();
                                currentTextFile[0] = new File(docs, fn);
                                writeTextFile(context, currentTextFile[0], etText.getText().toString());
                                tvTitle.setText(currentTextFile[0].getName());
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                } else {
                    writeTextFile(context, currentTextFile[0], etText.getText().toString());
                }
            });
            return root;
        }

        if (mode == Mode.PDF) {
            ivImage.setVisibility(View.VISIBLE);
            btnAction.setText("Browse");
            Runnable renderPdfPage = () -> {
                if (pdfRenderer[0] == null || pdfRenderer[0].getPageCount() == 0) return;
                pdfPageIndex[0] = Math.max(0, Math.min(pdfRenderer[0].getPageCount() - 1, pdfPageIndex[0]));
                try (PdfRenderer.Page page = pdfRenderer[0].openPage(pdfPageIndex[0])) {
                    Bitmap bmp = Bitmap.createBitmap(
                            Math.max(1, page.getWidth() * 2),
                            Math.max(1, page.getHeight() * 2),
                            Bitmap.Config.ARGB_8888);
                    bmp.eraseColor(0xFFFFFFFF);
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    ivImage.setImageBitmap(bmp);
                    tvTitle.setText("PDF Page " + (pdfPageIndex[0] + 1) + " / " + pdfRenderer[0].getPageCount());
                } catch (Exception ignored) {
                }
            };

            Runnable openPdfFile = () -> {
                if (mediaList.isEmpty()) {
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText("No PDF selected. Open a PDF from File Manager or tap Browse.");
                    return;
                }
                tvEmpty.setVisibility(View.GONE);
                File f = mediaList.get(index[0]);
                try {
                    if (pdfRenderer[0] != null) pdfRenderer[0].close();
                    if (pdfFd[0] != null) pdfFd[0].close();
                    pdfFd[0] = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
                    pdfRenderer[0] = new PdfRenderer(pdfFd[0]);
                    pdfPageIndex[0] = 0;
                    renderPdfPage.run();
                } catch (Exception e) {
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText("Unable to render PDF: " + e.getMessage());
                }
            };

            if (initialPath != null) mediaList.add(new File(initialPath));
            else scanByExtensions(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), new String[]{".pdf"}, mediaList);

            btnPrev.setOnClickListener(v -> { pdfPageIndex[0]--; renderPdfPage.run(); });
            btnNext.setOnClickListener(v -> { pdfPageIndex[0]++; renderPdfPage.run(); });
            btnAction.setOnClickListener(v -> {
                if (bridge != null) bridge.openFileInViewer("file_manager", null);
            });
            openPdfFile.run();
            return root;
        }

        // Photos / Music / Video
        if (initialPath != null) {
            File f = new File(initialPath);
            if (f.exists()) mediaList.add(f);
        }
        String[] exts;
        File scanDir;
        if (mode == Mode.PHOTOS) {
            exts = new String[]{".jpg", ".jpeg", ".png", ".webp"};
            scanDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
            ivImage.setVisibility(View.VISIBLE);
            btnAction.setText("Wallpaper");
        } else if (mode == Mode.MUSIC) {
            exts = new String[]{".mp3", ".wav", ".m4a", ".ogg"};
            scanDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
            musicPane.setVisibility(View.VISIBLE);
            btnAction.setText("Stop");
        } else {
            exts = new String[]{".mp4", ".mkv", ".webm"};
            scanDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES);
            vvVideo.setVisibility(View.VISIBLE);
            btnAction.setText("Replay");
        }
        scanByExtensions(scanDir, exts, mediaList);
        if (mediaList.isEmpty()) {
            scanByExtensions(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), exts, mediaList);
        }

        Runnable showCurrent = () -> {
            if (mediaList.isEmpty()) {
                tvEmpty.setVisibility(View.VISIBLE);
                tvEmpty.setText("No media files found. Place files in standard folders or open via File Manager.");
                return;
            }
            tvEmpty.setVisibility(View.GONE);
            index[0] = (index[0] + mediaList.size()) % mediaList.size();
            File f = mediaList.get(index[0]);
            tvTitle.setText(f.getName());

            if (mode == Mode.PHOTOS) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                ivImage.setImageBitmap(BitmapFactory.decodeFile(f.getAbsolutePath(), opts));
            } else if (mode == Mode.MUSIC) {
                tvMusicTrack.setText(f.getName());
                if (player[0] != null) {
                    player[0].release();
                    player[0] = null;
                }
                try {
                    player[0] = MediaPlayer.create(context, Uri.fromFile(f));
                    if (player[0] != null) {
                        sbMusic.setMax(player[0].getDuration());
                        player[0].start();
                    }
                } catch (Exception ignored) {
                }
            } else if (mode == Mode.VIDEO) {
                MediaController mc = new MediaController(context);
                mc.setAnchorView(vvVideo);
                vvVideo.setMediaController(mc);
                vvVideo.setVideoURI(Uri.fromFile(f));
                vvVideo.start();
            }
        };

        btnPrev.setOnClickListener(v -> { index[0]--; showCurrent.run(); });
        btnNext.setOnClickListener(v -> { index[0]++; showCurrent.run(); });

        if (mode == Mode.PHOTOS) {
            btnAction.setOnClickListener(v -> {
                if (!mediaList.isEmpty()) {
                    config.setWallpaperUri(Uri.fromFile(mediaList.get(index[0])).toString());
                    if (bridge != null) bridge.applyWallpaperChanged();
                    Toast.makeText(context, "Wallpaper updated!", Toast.LENGTH_SHORT).show();
                }
            });
        } else if (mode == Mode.MUSIC) {
            btnMusicPlay.setOnClickListener(v -> {
                if (player[0] != null) {
                    if (player[0].isPlaying()) player[0].pause();
                    else player[0].start();
                }
            });
            btnAction.setOnClickListener(v -> {
                if (player[0] != null) {
                    player[0].stop();
                    player[0].release();
                    player[0] = null;
                }
            });
            sbMusic.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && player[0] != null) player[0].seekTo(progress);
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            Runnable seekTicker = new Runnable() {
                @Override
                public void run() {
                    if (!root.isAttachedToWindow()) {
                        if (player[0] != null) { player[0].release(); player[0] = null; }
                        return;
                    }
                    if (player[0] != null && player[0].isPlaying()) {
                        sbMusic.setProgress(player[0].getCurrentPosition());
                    }
                    handler.postDelayed(this, 500);
                }
            };
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { handler.post(seekTicker); }
                @Override public void onViewDetachedFromWindow(View v) {
                    handler.removeCallbacks(seekTicker);
                    if (player[0] != null) { player[0].release(); player[0] = null; }
                }
            });
        } else {
            btnAction.setOnClickListener(v -> vvVideo.start());
        }

        showCurrent.run();
        return root;
    }

    private static void scanByExtensions(File dir, String[] exts, List<File> out) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isFile()) {
                String lower = f.getName().toLowerCase(Locale.US);
                for (String ext : exts) {
                    if (lower.endsWith(ext) && !out.contains(f)) {
                        out.add(f);
                        break;
                    }
                }
            }
        }
    }

    private static String readTextFile(File f) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    private static void writeTextFile(Context context, File f, String content) {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            Toast.makeText(context, "Saved " + f.getName(), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(context, "Save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
