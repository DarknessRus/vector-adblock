package io.github.darknessrus.adblock;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Downloads filter lists (data only, never code) and refreshes them once a day. */
final class Lists {
    private static final String[] URLS = {
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt"};
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final long MIN_BYTES = 10_000, MAX_BYTES = 20_000_000;

    static Blocklist load(File dir) {
        Blocklist.Builder b = new Blocklist.Builder();
        for (int i = 0; i < URLS.length; i++) {
            File f = new File(dir, "list" + i);
            if (!f.isFile()) continue;
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                b.read(in);
            } catch (IOException ignored) {
                // keep what was read; the next refresh replaces the file
            }
        }
        return b.build();
    }

    /** Returns true if at least one list was replaced. A failed download keeps the old copy. */
    static boolean refresh(File dir) {
        boolean changed = false;
        for (int i = 0; i < URLS.length; i++) {
            File f = new File(dir, "list" + i);
            if (System.currentTimeMillis() - f.lastModified() < DAY) continue;
            File tmp = null;
            try {
                tmp = File.createTempFile("dl", null, dir);
                HttpURLConnection c = (HttpURLConnection) new URL(URLS[i]).openConnection();
                c.setConnectTimeout(15_000);
                c.setReadTimeout(30_000);
                if (c.getResponseCode() != 200) continue;
                long total = 0;
                try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    for (int n; (n = in.read(buf)) > 0; ) {
                        if ((total += n) > MAX_BYTES) throw new IOException("list too large");
                        out.write(buf, 0, n);
                    }
                }
                if (total >= MIN_BYTES && tmp.renameTo(f)) changed = true;
            } catch (IOException | SecurityException ignored) {
                // offline or no INTERNET permission: try again on the next start
            } finally {
                if (tmp != null) tmp.delete();
            }
        }
        return changed;
    }
}
