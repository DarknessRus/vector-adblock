package io.github.darknessrus.adblock;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/** Domains are kept as sorted 64-bit hashes (8 bytes each) because every hooked app holds a copy. */
final class Blocklist {
    private static final Pattern DOMAIN = Pattern.compile("(?=.{4,253}$)([a-z0-9_-]+\\.)+[a-z][a-z0-9-]+");
    private static final String[] BUILT_IN = {"doubleclick.net", "googlesyndication.com",
            "googleadservices.com", "adservice.google.com", "applovin.com", "unityads.unity3d.com"};

    private final long[] exact, suffix, allow;

    private Blocklist(Set exact, Set suffix, Set allow) {
        this.exact = exact.sorted();
        this.suffix = suffix.sorted();
        this.allow = allow.sorted();
    }

    int size() { return exact.length + suffix.length; }

    boolean blocked(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        boolean hit = has(exact, h);
        for (String p = h; p.indexOf('.') > 0; p = p.substring(p.indexOf('.') + 1)) {
            if (has(allow, p)) return false;
            hit |= has(suffix, p);
        }
        return hit;
    }

    private static boolean has(long[] set, String s) { return Arrays.binarySearch(set, hash(s)) >= 0; }

    private static long hash(String s) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < s.length(); i++) h = (h ^ s.charAt(i)) * 0x100000001b3L;
        return h;
    }

    static final class Builder {
        private final Set exact = new Set(), suffix = new Set(), allow = new Set();

        Builder() { for (String d : BUILT_IN) suffix.add(d); }

        /** Accepts hosts files and the simple "||domain^" / "@@||domain^" DNS filter rules. */
        Builder read(BufferedReader in) throws IOException {
            for (String line; (line = in.readLine()) != null; ) {
                line = line.trim().toLowerCase(Locale.ROOT);
                if (line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ")) {
                    String[] parts = line.split("\\s+");
                    if (DOMAIN.matcher(parts[1]).matches()) exact.add(parts[1]);
                    continue;
                }
                boolean allowed = line.startsWith("@@");
                if (allowed) line = line.substring(2);
                if (!line.startsWith("||")) continue;
                if (line.endsWith("$important")) line = line.substring(0, line.length() - 10);
                if (line.endsWith("|")) line = line.substring(0, line.length() - 1);
                if (!line.endsWith("^")) continue;
                String d = line.substring(2, line.length() - 1);
                if (DOMAIN.matcher(d).matches()) (allowed ? allow : suffix).add(d);
            }
            return this;
        }

        Blocklist build() { return new Blocklist(exact, suffix, allow); }
    }

    private static final class Set {
        private long[] data = new long[64];
        private int n;

        void add(String s) {
            if (n == data.length) data = Arrays.copyOf(data, n * 2);
            data[n++] = hash(s);
        }

        long[] sorted() {
            long[] a = Arrays.copyOf(data, n);
            Arrays.sort(a);
            return a;
        }
    }
}
