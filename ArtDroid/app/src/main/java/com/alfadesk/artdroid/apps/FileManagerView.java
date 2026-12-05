package com.alfadesk.artdroid.apps;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.documentfile.provider.DocumentFile;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.alfadesk.artdroid.FileManager;
import com.alfadesk.artdroid.R;
import com.alfadesk.artdroid.utils.ClipboardHelper;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.IconCache;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileManagerView {

    public static View create(Context context, BuiltInAppFactory.AppHostBridge bridge) {
        View root = LayoutInflater.from(context).inflate(R.layout.view_file_manager, null, false);
        FileManager fm = new FileManager(context);
        ConfigManager config = new ConfigManager(context);

        TextView tvPath = root.findViewById(R.id.tvFmPath);
        TextView tvEmpty = root.findViewById(R.id.tvFmEmpty);
        EditText etSearch = root.findViewById(R.id.etFmSearch);
        Button btnNewFolder = root.findViewById(R.id.btnFmNewFolder);
        Button btnPaste = root.findViewById(R.id.btnFmPaste);
        ImageButton btnUp = root.findViewById(R.id.btnFmUp);
        ImageButton btnToggleView = root.findViewById(R.id.btnFmToggleView);
        RecyclerView rv = root.findViewById(R.id.rvFmFiles);

        final File[] currentDir = new File[]{fm.getRootDirectory()};
        final DocumentFile[] currentSafDoc = new DocumentFile[]{null};
        final boolean[] isApkMode = new boolean[]{false};
        final boolean[] isGrid = new boolean[]{false};
        final ExecutorService exec = Executors.newSingleThreadExecutor();
        final Handler main = new Handler(Looper.getMainLooper());

        final Runnable[] refreshHolder = new Runnable[1];
        final List<FileManager.FileNode> items = new ArrayList<>();
        final FileAdapter adapter = new FileAdapter(context, exec, main, items, node -> {
            if (node.isDirectory) {
                if (node.safDoc != null) {
                    currentSafDoc[0] = node.safDoc;
                } else if (node.localFile != null) {
                    currentSafDoc[0] = null;
                    isApkMode[0] = false;
                    currentDir[0] = node.localFile;
                }
                if (refreshHolder[0] != null) refreshHolder[0].run();
            } else if (node.localFile != null) {
                openLocalNode(context, fm, config, bridge, node.localFile);
            } else if (node.safDoc != null) {
                Intent view = new Intent(Intent.ACTION_VIEW);
                view.setDataAndType(node.safDoc.getUri(), node.safDoc.getType());
                view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(view);
                } catch (Exception e) {
                    Toast.makeText(context, "No app available to open SAF file", Toast.LENGTH_SHORT).show();
                }
            }
        });

        Runnable updatePasteVisibility = () -> {
            String clip = ClipboardHelper.getInstance().getCopiedFilePath();
            btnPaste.setVisibility((clip != null && !clip.isEmpty() && currentSafDoc[0] == null && !isApkMode[0])
                    ? View.VISIBLE : View.GONE);
        };
        refreshHolder[0] = () -> {
            updatePasteVisibility.run();
            String q = etSearch.getText().toString();
            if (currentSafDoc[0] != null) {
                tvPath.setText("SAF: " + (currentSafDoc[0].getName() != null ? currentSafDoc[0].getName() : "Folder"));
                exec.execute(() -> {
                    List<FileManager.FileNode> list = fm.listSafDocument(currentSafDoc[0], q);
                    main.post(() -> {
                        items.clear();
                        items.addAll(list);
                        adapter.notifyDataSetChanged();
                        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                    });
                });
            } else if (isApkMode[0]) {
                tvPath.setText("APK Packages");
                exec.execute(() -> {
                    List<FileManager.FileNode> list = fm.findApkFiles(fm.getRootDirectory(), 4);
                    main.post(() -> {
                        items.clear();
                        for (FileManager.FileNode n : list) {
                            if (q.isEmpty() || n.name.toLowerCase(Locale.US).contains(q.toLowerCase(Locale.US))) {
                                items.add(n);
                            }
                        }
                        adapter.notifyDataSetChanged();
                        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                    });
                });
            } else {
                tvPath.setText(currentDir[0].getAbsolutePath());
                exec.execute(() -> {
                    List<FileManager.FileNode> list = fm.listDirectory(currentDir[0], q);
                    main.post(() -> {
                        items.clear();
                        items.addAll(list);
                        adapter.notifyDataSetChanged();
                        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                    });
                });
            }
        };

        // Assign helper reference cleanly
        adapter.setOnLongClickListener((anchor, node) -> {
            if (node.localFile == null) return;
            PopupMenu menu = new PopupMenu(context, anchor);
            menu.getMenu().add(0, 1, 0, "Open");
            menu.getMenu().add(0, 2, 1, "Copy");
            menu.getMenu().add(0, 3, 2, "Move");
            menu.getMenu().add(0, 4, 3, "Rename");
            menu.getMenu().add(0, 5, 4, "Delete");
            menu.setOnMenuItemClickListener(mi -> {
                switch (mi.getItemId()) {
                    case 1:
                        if (node.isDirectory) {
                            currentDir[0] = node.localFile;
                            refreshHolder[0].run();
                        } else {
                            openLocalNode(context, fm, config, bridge, node.localFile);
                        }
                        break;
                    case 2:
                        ClipboardHelper.getInstance().setFileClipboard(node.localFile.getAbsolutePath(), false);
                        updatePasteVisibility.run();
                        Toast.makeText(context, "Copied " + node.name, Toast.LENGTH_SHORT).show();
                        break;
                    case 3:
                        ClipboardHelper.getInstance().setFileClipboard(node.localFile.getAbsolutePath(), true);
                        updatePasteVisibility.run();
                        Toast.makeText(context, "Ready to move " + node.name, Toast.LENGTH_SHORT).show();
                        break;
                    case 4:
                        EditText input = new EditText(context);
                        input.setText(node.name);
                        new AlertDialog.Builder(context)
                                .setTitle("Rename")
                                .setView(input)
                                .setPositiveButton("Save", (d, w) -> {
                                    fm.renameFile(node.localFile, input.getText().toString());
                                    refreshHolder[0].run();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                        break;
                    case 5:
                        new AlertDialog.Builder(context)
                                .setTitle("Delete " + node.name + "?")
                                .setPositiveButton("Delete", (d, w) -> {
                                    fm.deleteRecursive(node.localFile);
                                    refreshHolder[0].run();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                        break;
                }
                return true;
            });
            menu.show();
        });

        // Wire RecyclerView
        rv.setLayoutManager(new LinearLayoutManager(context));
        rv.setAdapter(adapter);

        // Fix local variable capture for click listener
        adapter.setRefreshCallback(refreshHolder[0]);
        adapter.setCurrentStateHolders(currentDir, currentSafDoc, isApkMode);

        btnUp.setOnClickListener(v -> {
            if (currentSafDoc[0] != null) {
                DocumentFile parent = currentSafDoc[0].getParentFile();
                if (parent != null) {
                    currentSafDoc[0] = parent;
                } else {
                    currentSafDoc[0] = null;
                }
                refreshHolder[0].run();
            } else if (isApkMode[0]) {
                isApkMode[0] = false;
                refreshHolder[0].run();
            } else if (currentDir[0].getParentFile() != null) {
                currentDir[0] = currentDir[0].getParentFile();
                refreshHolder[0].run();
            }
        });

        btnToggleView.setOnClickListener(v -> {
            isGrid[0] = !isGrid[0];
            rv.setLayoutManager(isGrid[0] ? new GridLayoutManager(context, 3) : new LinearLayoutManager(context));
            btnToggleView.setImageResource(isGrid[0] ? R.drawable.ic_list : R.drawable.ic_grid);
        });

        btnNewFolder.setOnClickListener(v -> {
            EditText input = new EditText(context);
            input.setHint("Folder name");
            new AlertDialog.Builder(context)
                    .setTitle("Create Folder")
                    .setView(input)
                    .setPositiveButton("Create", (d, w) -> {
                        if (currentSafDoc[0] != null) {
                            currentSafDoc[0].createDirectory(input.getText().toString().trim());
                        } else {
                            fm.createFolder(currentDir[0], input.getText().toString());
                        }
                        refreshHolder[0].run();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });

        btnPaste.setOnClickListener(v -> {
            String srcPath = ClipboardHelper.getInstance().getCopiedFilePath();
            if (srcPath == null) return;
            File src = new File(srcPath);
            boolean move = ClipboardHelper.getInstance().isMoveOperation();
            exec.execute(() -> {
                boolean ok = false;
                try {
                    ok = move ? fm.moveFileOrDir(src, currentDir[0]) : fm.copyFileOrDir(src, currentDir[0]);
                } catch (Exception ignored) {
                }
                boolean finalOk = ok;
                main.post(() -> {
                    if (finalOk) ClipboardHelper.getInstance().clearFileClipboard();
                    Toast.makeText(context, finalOk ? "Operation completed" : "Operation failed", Toast.LENGTH_SHORT).show();
                    refreshHolder[0].run();
                });
            });
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refreshHolder[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        root.findViewById(R.id.fmCatInternal).setOnClickListener(v -> {
            currentSafDoc[0] = null; isApkMode[0] = false; currentDir[0] = fm.getRootDirectory(); refreshHolder[0].run();
        });
        root.findViewById(R.id.fmCatDownloads).setOnClickListener(v -> {
            currentSafDoc[0] = null; isApkMode[0] = false; currentDir[0] = fm.getCategoryDirectory("downloads"); refreshHolder[0].run();
        });
        root.findViewById(R.id.fmCatDocuments).setOnClickListener(v -> {
            currentSafDoc[0] = null; isApkMode[0] = false; currentDir[0] = fm.getCategoryDirectory("documents"); refreshHolder[0].run();
        });
        root.findViewById(R.id.fmCatPictures).setOnClickListener(v -> {
            currentSafDoc[0] = null; isApkMode[0] = false; currentDir[0] = fm.getCategoryDirectory("pictures"); refreshHolder[0].run();
        });
        root.findViewById(R.id.fmCatMusic).setOnClickListener(v -> {
            currentSafDoc[0] = null; isApkMode[0] = false; currentDir[0] = fm.getCategoryDirectory("music"); refreshHolder[0].run();
        });
        root.findViewById(R.id.fmCatVideos).setOnClickListener(v -> {
            currentSafDoc[0] = null; isApkMode[0] = false; currentDir[0] = fm.getCategoryDirectory("videos"); refreshHolder[0].run();
        });
        root.findViewById(R.id.fmCatApks).setOnClickListener(v -> {
            currentSafDoc[0] = null; isApkMode[0] = true; refreshHolder[0].run();
        });
        root.findViewById(R.id.btnFmPickSaf).setOnClickListener(v -> {
            if (bridge != null) {
                bridge.requestSafFolder(uri -> {
                    DocumentFile doc = DocumentFile.fromTreeUri(context, uri);
                    if (doc != null) {
                        currentSafDoc[0] = doc;
                        isApkMode[0] = false;
                        refreshHolder[0].run();
                    }
                });
            }
        });

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            tvEmpty.setOnClickListener(v -> {
                try {
                    Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    i.setData(Uri.parse("package:" + context.getPackageName()));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(i);
                } catch (Exception ignored) {
                }
            });
        }

        refreshHolder[0].run();
        return root;
    }

    private static void openLocalNode(Context context, FileManager fm, ConfigManager config,
                                      BuiltInAppFactory.AppHostBridge bridge, File file) {
        String path = file.getAbsolutePath();
        String lower = file.getName().toLowerCase(Locale.US);
        config.addRecentFile(path);
        if (bridge != null) {
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) {
                bridge.openFileInViewer("photos", path);
                return;
            } else if (lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".ogg")) {
                bridge.openFileInViewer("music", path);
                return;
            } else if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm")) {
                bridge.openFileInViewer("video", path);
                return;
            } else if (lower.endsWith(".pdf")) {
                bridge.openFileInViewer("pdf", path);
                return;
            } else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".json") || lower.endsWith(".xml") || lower.endsWith(".java") || lower.endsWith(".log")) {
                bridge.openFileInViewer("text_editor", path);
                return;
            }
        }
        try {
            fm.openExternalFile(file);
        } catch (Exception e) {
            Toast.makeText(context, "Unable to open file", Toast.LENGTH_SHORT).show();
        }
    }

    private interface NodeClickListener {
        void onNodeClick(FileManager.FileNode node);
    }

    private interface NodeLongClickListener {
        void onNodeLongClick(View anchor, FileManager.FileNode node);
    }

    private static class FileAdapter extends RecyclerView.Adapter<FileAdapter.VH> {
        private final Context appContext;
        private final ExecutorService exec;
        private final Handler mainHandler;
        private final IconCache iconCache;
        private final Map<String, String> apkLabelCache = new ConcurrentHashMap<>();
        private final List<FileManager.FileNode> data;
        private final NodeClickListener clickListener;
        private NodeLongClickListener longClickListener;
        private Runnable refreshCallback;
        private File[] currentDir;
        private DocumentFile[] currentSafDoc;
        private boolean[] isApkMode;

        FileAdapter(Context context, ExecutorService exec, Handler mainHandler,
                    List<FileManager.FileNode> data, NodeClickListener clickListener) {
            this.appContext = context.getApplicationContext();
            this.exec = exec;
            this.mainHandler = mainHandler;
            this.iconCache = IconCache.getInstance(this.appContext);
            this.data = data;
            this.clickListener = clickListener;
        }

        void setOnLongClickListener(NodeLongClickListener l) { this.longClickListener = l; }
        void setRefreshCallback(Runnable r) { this.refreshCallback = r; }
        void setCurrentStateHolders(File[] d, DocumentFile[] s, boolean[] a) {
            this.currentDir = d; this.currentSafDoc = s; this.isApkMode = a;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_file_entry, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            FileManager.FileNode node = data.get(pos);
            h.tvName.setText(node.name);
            String dateStr = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(node.lastModified));
            String metaText = node.isDirectory ? ("Folder · " + dateStr) : (FileManager.formatSize(node.size) + " · " + dateStr);
            h.tvMeta.setText(metaText);

            h.ivIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            h.ivIcon.setAdjustViewBounds(true);
            h.ivIcon.setTag(R.id.art_icon_tag, null);
            h.tvMeta.setTag(R.id.art_icon_tag, null);

            if (node.isDirectory) {
                h.ivIcon.setImageResource(R.drawable.ic_folder);
            } else {
                String lower = node.name.toLowerCase(Locale.US);
                if (lower.endsWith(".apk") && node.localFile != null) {
                    bindApkNode(h, node.localFile.getAbsolutePath(), metaText);
                } else if (lower.endsWith(".apk")) {
                    h.ivIcon.setImageResource(R.drawable.ic_apk);
                } else if (lower.endsWith(".pdf")) {
                    h.ivIcon.setImageResource(R.drawable.ic_pdf);
                } else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) {
                    h.ivIcon.setImageResource(R.drawable.ic_photos);
                } else if (lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".ogg")) {
                    h.ivIcon.setImageResource(R.drawable.ic_music);
                } else if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm")) {
                    h.ivIcon.setImageResource(R.drawable.ic_video);
                } else {
                    h.ivIcon.setImageResource(R.drawable.ic_text_editor);
                }
            }

            h.itemView.setOnClickListener(v -> {
                if (node.isDirectory) {
                    if (node.safDoc != null && currentSafDoc != null) {
                        currentSafDoc[0] = node.safDoc;
                        if (refreshCallback != null) refreshCallback.run();
                        return;
                    } else if (node.localFile != null && currentDir != null && isApkMode != null) {
                        if (currentSafDoc != null) currentSafDoc[0] = null;
                        isApkMode[0] = false;
                        currentDir[0] = node.localFile;
                        if (refreshCallback != null) refreshCallback.run();
                        return;
                    }
                }
                clickListener.onNodeClick(node);
            });
            h.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) longClickListener.onNodeLongClick(v, node);
                return true;
            });
        }

        private void bindApkNode(@NonNull VH h, String apkPath, String metaText) {
            String tagKey = "apk:" + apkPath;
            h.ivIcon.setTag(R.id.art_icon_tag, tagKey);
            h.tvMeta.setTag(R.id.art_icon_tag, tagKey);

            Drawable cached = iconCache.getDrawable(appContext, tagKey);
            if (cached != null) {
                h.ivIcon.setImageDrawable(cached);
                String cachedAppLabel = apkLabelCache.get(apkPath);
                if (cachedAppLabel != null && !cachedAppLabel.isEmpty()) {
                    h.tvMeta.setText(cachedAppLabel + " · " + metaText);
                }
                return;
            }

            h.ivIcon.setImageResource(R.drawable.ic_apk);
            exec.execute(() -> {
                try {
                    PackageManager pm = appContext.getPackageManager();
                    PackageInfo pkgInfo = pm.getPackageArchiveInfo(apkPath, 0);
                    if (pkgInfo != null && pkgInfo.applicationInfo != null) {
                        pkgInfo.applicationInfo.sourceDir = apkPath;
                        pkgInfo.applicationInfo.publicSourceDir = apkPath;
                        Drawable apkIcon = pm.getApplicationIcon(pkgInfo.applicationInfo);
                        CharSequence lbl = pm.getApplicationLabel(pkgInfo.applicationInfo);
                        String appLabel = lbl != null ? lbl.toString().trim() : "";

                        if (apkIcon != null) {
                            iconCache.putDrawable(tagKey, apkIcon);
                        }
                        if (!appLabel.isEmpty()) {
                            apkLabelCache.put(apkPath, appLabel);
                        }

                        mainHandler.post(() -> {
                            if (tagKey.equals(h.ivIcon.getTag(R.id.art_icon_tag))) {
                                Drawable fresh = iconCache.getDrawable(appContext, tagKey);
                                if (fresh != null) {
                                    h.ivIcon.setImageDrawable(fresh);
                                } else if (apkIcon != null) {
                                    h.ivIcon.setImageDrawable(apkIcon);
                                }
                            }
                            if (!appLabel.isEmpty() && tagKey.equals(h.tvMeta.getTag(R.id.art_icon_tag))) {
                                h.tvMeta.setText(appLabel + " · " + metaText);
                            }
                        });
                    }
                } catch (Exception ignored) {
                }
            });
        }

        @Override
        public int getItemCount() { return data.size(); }

        static class VH extends RecyclerView.ViewHolder {
            ImageView ivIcon;
            TextView tvName, tvMeta;
            VH(@NonNull View v) {
                super(v);
                ivIcon = v.findViewById(R.id.ivFileIcon);
                tvName = v.findViewById(R.id.tvFileName);
                tvMeta = v.findViewById(R.id.tvFileMeta);
            }
        }
    }
}
