package com.alfadesk.artdroid;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.webkit.MimeTypeMap;

import androidx.core.content.FileProvider;
import androidx.documentfile.provider.DocumentFile;

import com.alfadesk.artdroid.utils.ConfigManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class FileManager {

    public static class FileNode {
        public String name;
        public String path;
        public boolean isDirectory;
        public long size;
        public long lastModified;
        public DocumentFile safDoc;
        public File localFile;

        public FileNode(File f) {
            this.localFile = f;
            this.name = f.getName();
            this.path = f.getAbsolutePath();
            this.isDirectory = f.isDirectory();
            this.size = f.isDirectory() ? 0 : f.length();
            this.lastModified = f.lastModified();
        }

        public FileNode(DocumentFile doc) {
            this.safDoc = doc;
            this.name = doc.getName() != null ? doc.getName() : "Unnamed";
            this.path = doc.getUri().toString();
            this.isDirectory = doc.isDirectory();
            this.size = doc.length();
            this.lastModified = doc.lastModified();
        }
    }

    private final Context context;
    private final ConfigManager config;

    public FileManager(Context context) {
        this.context = context.getApplicationContext();
        this.config = new ConfigManager(this.context);
    }

    public File getRootDirectory() {
        File ext = Environment.getExternalStorageDirectory();
        if (ext != null && ext.exists()) return ext;
        return context.getFilesDir();
    }

    public File getCategoryDirectory(String category) {
        if ("downloads".equals(category)) {
            return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        } else if ("documents".equals(category)) {
            return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
        } else if ("pictures".equals(category)) {
            return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
        } else if ("music".equals(category)) {
            return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
        } else if ("videos".equals(category)) {
            return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES);
        }
        return getRootDirectory();
    }

    public List<FileNode> listDirectory(File dir, String searchQuery) {
        List<FileNode> out = new ArrayList<>();
        if (dir == null || !dir.exists() || !dir.isDirectory()) return out;
        File[] files = dir.listFiles();
        if (files == null) return out;
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.US);
        for (File f : files) {
            if (q.isEmpty() || f.getName().toLowerCase(Locale.US).contains(q)) {
                out.add(new FileNode(f));
            }
        }
        return out;
    }

    public List<FileNode> listSafDirectory(Uri treeUri, String searchQuery) {
        List<FileNode> out = new ArrayList<>();
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null) return out;
        return listSafDocument(root, searchQuery);
    }

    public List<FileNode> listSafDocument(DocumentFile dir, String searchQuery) {
        List<FileNode> out = new ArrayList<>();
        if (dir == null || !dir.isDirectory()) return out;
        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.US);
        for (DocumentFile doc : dir.listFiles()) {
            String name = doc.getName() != null ? doc.getName() : "";
            if (q.isEmpty() || name.toLowerCase(Locale.US).contains(q)) {
                out.add(new FileNode(doc));
            }
        }
        return out;
    }

    public List<FileNode> findApkFiles(File dir, int maxDepth) {
        List<FileNode> apks = new ArrayList<>();
        scanApksRecursive(dir, 0, maxDepth, apks);
        return apks;
    }

    private void scanApksRecursive(File dir, int depth, int maxDepth, List<FileNode> out) {
        if (dir == null || depth > maxDepth || !dir.exists() || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                if (!f.getName().startsWith(".")) {
                    scanApksRecursive(f, depth + 1, maxDepth, out);
                }
            } else if (f.getName().toLowerCase(Locale.US).endsWith(".apk")) {
                out.add(new FileNode(f));
            }
        }
    }

    public boolean createFolder(File parent, String name) {
        if (parent == null || name == null || name.trim().isEmpty()) return false;
        File target = new File(parent, name.trim());
        return !target.exists() && target.mkdirs();
    }

    public boolean renameFile(File file, String newName) {
        if (file == null || newName == null || newName.trim().isEmpty()) return false;
        File target = new File(file.getParentFile(), newName.trim());
        return file.renameTo(target);
    }

    public boolean deleteRecursive(File target) {
        if (target == null || !target.exists()) return false;
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        return target.delete();
    }

    public boolean copyFileOrDir(File src, File dstDir) throws IOException {
        if (src == null || dstDir == null || !src.exists()) return false;
        File dst = new File(dstDir, src.getName());
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) return false;
            File[] children = src.listFiles();
            if (children != null) {
                for (File c : children) copyFileOrDir(c, dst);
            }
            return true;
        }
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
        return true;
    }

    public boolean moveFileOrDir(File src, File dstDir) throws IOException {
        File dst = new File(dstDir, src.getName());
        if (src.renameTo(dst)) return true;
        if (copyFileOrDir(src, dstDir)) {
            return deleteRecursive(src);
        }
        return false;
    }

    public void openExternalFile(File file) {
        if (file == null || !file.exists()) return;
        config.addRecentFile(file.getAbsolutePath());
        Uri uri;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
        } else {
            uri = Uri.fromFile(file);
        }
        String ext = MimeTypeMap.getFileExtensionFromUrl(Uri.fromFile(file).toString()).toLowerCase(Locale.US);
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        if ("apk".equals(ext)) mime = "application/vnd.android.package-archive";
        if (mime == null) mime = "*/*";

        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, mime);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(intent);
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "";
        return String.format(Locale.US, "%.1f %sB", bytes / Math.pow(1024, exp), pre);
    }
}
