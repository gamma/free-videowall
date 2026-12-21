package de.gammaproduction.freevideowall;

import java.io.*;
import java.util.*;

final class Playlist {
    static final class Entry {
        final String path;
        final boolean image;
        final long duration, fade;

        Entry(String path, boolean image, long duration, long fade) {
            this.path = path;
            this.image = image;
            this.duration = image && duration == 0 ? 10000 : duration;
            this.fade = fade;
        }
    }

    private static long millis(String text, long fallback) {
        try {
            double seconds = Double.parseDouble(text.trim());
            if (Double.isFinite(seconds) && seconds >= 0)
                return Math.round(Math.min(seconds, 86400) * 1000);
        } catch (NumberFormatException ignored) {}
        return fallback;
    }

    static List<Entry> parse(InputStream input) throws IOException {
        List<Entry> entries = new ArrayList<>();
        long duration = 0, fade = 1500;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"))) {
            int length = 0;
            for (String line; (line = reader.readLine()) != null;) {
                if ((length += line.length() + 1) > 1024 * 1024) throw new IOException("Playlist too large");
                line = line.replace("\uFEFF", "").trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("#EXTINF:")) duration = millis(line.substring(8).split(",", 2)[0], 0);
                if (line.startsWith("#EXT-X-FADE:")) fade = Math.min(10000, millis(line.substring(12), 1500));
                if (line.startsWith("#")) continue;
                String path = line.replace('\\', '/').replaceFirst("(?i)^ext[0-9]+:/", "/")
                    .replaceFirst("^/(?!/)", "").replaceFirst("^([.]/)+", "");
                boolean image = path.matches("(?i).+\\.(jpg|jpeg|png)");
                if ((image || path.matches("(?i).+\\.(mp4|m4v|mov|ts|mkv)"))
                        && !path.contains(":") && !path.startsWith("/") && !path.contains("//")
                        && !Arrays.asList(path.split("/")).contains(".."))
                    entries.add(new Entry(path, image, duration, fade));
                duration = 0;
                fade = 1500;
            }
        }
        return entries;
    }
}
