package de.gammaproduction.freevideowall;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.os.storage.*;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.*;
import java.util.*;

final class MediaFiles {
    static final class Item {
        final Uri uri;
        final Playlist.Entry entry;
        Item(Uri uri, Playlist.Entry entry) { this.uri = uri; this.entry = entry; }
    }

    private final ContentResolver resolver;
    private final Uri tree;
    private final Map<Uri,Map<String,Uri>> cache = new HashMap<>();

    private MediaFiles(Context context, Uri tree) {
        this.resolver = context.getContentResolver();
        this.tree = tree;
    }

    private Map<String,Uri> children(Uri folder) throws IOException {
        if (cache.containsKey(folder)) return cache.get(folder);
        Map<String,Uri> files = new TreeMap<>();
        if (tree == null) {
            File dir = new File(folder.getPath());
            File[] list = dir.listFiles();
            if (list != null) {
                for (File file : list)
                    if (dir.equals(file.getCanonicalFile().getParentFile()))
                        files.put(file.getName(), Uri.fromFile(file));
            }
        } else {
            Uri query = DocumentsContract.buildChildDocumentsUriUsingTree(tree,
                DocumentsContract.getDocumentId(folder));
            String[] columns = {Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID};
            try (Cursor cursor = resolver.query(query, columns, null, null, null)) {
                if (cursor != null) while (cursor.moveToNext())
                    files.put(cursor.getString(0), DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(1)));
            }
        }
        cache.put(folder, files);
        return files;
    }

    private List<Item> load(Uri root) throws IOException {
        Map<String,Uri> files = children(root);
        List<String> names = new ArrayList<>(files.keySet());
        names.sort(Comparator.comparingInt(name -> name.equalsIgnoreCase("playlist.m3u") ? 0 : 1));
        for (String name : names) {
            if (!name.matches("(?i).+\\.m3u8?") || name.startsWith("._")) continue;
            try (InputStream input = resolver.openInputStream(files.get(name))) {
                if (input == null) continue;
                List<Item> result = new ArrayList<>();
                for (Playlist.Entry entry : Playlist.parse(input)) {
                    Uri uri = root;
                    for (String part : entry.path.split("/")) {
                        uri = children(uri).get(part);
                        if (uri == null) break;
                    }
                    if (uri != null) result.add(new Item(uri, entry));
                }
                if (!result.isEmpty()) return result;
            } catch (IOException | RuntimeException ignored) { /* Try the next list. */ }
        }
        return Collections.emptyList();
    }

    static List<Item> scan(Context context, String saved) {
        if (saved != null) {
            try {
                Uri tree = Uri.parse(saved);
                Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
                List<Item> result = new MediaFiles(context, tree).load(root);
                if (!result.isEmpty()) return result;
            } catch (IOException | RuntimeException ignored) { /* Removed volume or revoked grant. */ }
        }
        Set<File> roots = new LinkedHashSet<>();
        StorageManager storage = context.getSystemService(StorageManager.class);
        for (StorageVolume volume : storage.getStorageVolumes()) {
            if (!volume.isRemovable()) continue;
            if (Build.VERSION.SDK_INT >= 30 && volume.getDirectory() != null)
                roots.add(volume.getDirectory());
            else if (volume.getUuid() != null) roots.add(new File("/storage", volume.getUuid()));
        }
        File[] mounts = new File("/storage").listFiles();
        if (mounts != null) for (File mount : mounts)
            if (mount.getName().matches("(?i)[0-9a-f]{4}-[0-9a-f]{4}|usb.*|udisk.*")) roots.add(mount);
        roots.add(new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "FreeVideowall"));
        for (File dir : roots) {
            try {
                List<Item> result = new MediaFiles(context, null).load(Uri.fromFile(dir.getCanonicalFile()));
                if (!result.isEmpty()) return result;
            } catch (IOException | RuntimeException ignored) { /* Try the next volume. */ }
        }
        return Collections.emptyList();
    }

    static Bitmap image(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) { BitmapFactory.decodeStream(in, null, options); }
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (options.outWidth / options.inSampleSize > 3072 ||
               options.outHeight / options.inSampleSize > 2160) options.inSampleSize *= 2;
        try (InputStream in = resolver.openInputStream(uri)) { return BitmapFactory.decodeStream(in, null, options); }
    }
}
