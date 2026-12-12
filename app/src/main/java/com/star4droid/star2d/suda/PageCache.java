package com.star4droid.star2d.suda;

import android.content.Context;
import android.os.SystemClock;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

import okhttp3.Request;
import okhttp3.Response;

/**
 * Saved copies of the store / community / contests pages, so the server gets few requests:
 * - a page already loaded in this session is shown again without asking the server (until a pull to refresh or a change by me);
 * - otherwise the saved copy's ETag is sent: the server answers an empty 304 when nothing changed, and the copy is used.
 * Also keeps the difference between the server's clock and the phone's (from the Date header) for the contest countdowns.
 */
public final class PageCache {
    private PageCache() {}

    private static final String[] PAGES = {"/market/projects", "/market/featured", "/community/posts", "/community/comments", "/community/users/", "/contests"};
    private static final String[] NOT = {"/icon", "/download", "/banner"};
    private static final ConcurrentHashMap<String, String> session = new ConcurrentHashMap<>();
    private static volatile long forceUntil;
    private static volatile long skewMs;
    private static volatile boolean skewKnown;
    private static File dir;

    static void init(Context c) {
        if (dir == null) {
            File d = new File(c.getApplicationContext().getCacheDir(), "pages");
            d.mkdirs();
            dir = d;
        }
    }

    /** Pull to refresh: the next requests (a few seconds) ask the server again (still cheap: 304 when nothing changed). */
    public static void refresh() {
        forceUntil = SystemClock.uptimeMillis() + 5000;
    }

    /** I changed something (posted, starred, uploaded...): pages are checked again on their next open. */
    static void changed() {
        session.clear();
    }

    /** Milliseconds to add to the phone's clock to get the server's. */
    public static long skew() {
        return skewKnown ? skewMs : 0;
    }

    /** The server's time now, in ms (the phone's clock corrected). */
    public static long serverNow() {
        return System.currentTimeMillis() + skew();
    }

    static boolean cacheable(Request r) {
        if (!"GET".equals(r.method())) return false;
        String p = r.url().encodedPath();
        for (String n : NOT) if (p.endsWith(n)) return false;
        for (String s : PAGES) if (p.contains("/api/v1" + s)) return true;
        return false;
    }

    static String key(Request r) {
        String auth = r.header("Authorization");
        return sha1(r.url().toString() + "|" + (auth == null ? "" : auth) + "|" + r.header("Accept-Language"));
    }

    /** The page from this session, or null. */
    static String sessionCopy(String key) {
        if (SystemClock.uptimeMillis() < forceUntil) return null;
        return session.get(key);
    }

    static void remember(String key, String body) {
        session.put(key, body);
    }

    static String savedEtag(String key) {
        File f = file(key, ".tag");
        return f != null && f.exists() ? read(f) : null;
    }

    static String savedBody(String key) {
        File f = file(key, ".json");
        return f != null && f.exists() ? read(f) : null;
    }

    static void save(String key, String etag, String body) {
        if (etag == null || etag.isEmpty() || dir == null) return;
        write(file(key, ".json"), body);
        write(file(key, ".tag"), etag);
    }

    /** Every answer of the server tells its time: kept to count down contests whatever the phone's clock says. */
    static void clock(Response r) {
        try {
            java.util.Date d = r.headers().getDate("Date");
            if (d == null) return;
            long sent = r.sentRequestAtMillis(), got = r.receivedResponseAtMillis();
            long phone = sent > 0 && got >= sent ? (sent + got) / 2 : System.currentTimeMillis();
            skewMs = d.getTime() + 500 - phone; // the header has whole seconds
            skewKnown = true;
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ files

    private static File file(String key, String ext) {
        return dir == null ? null : new File(dir, key + ext);
    }

    private static String read(File f) {
        try {
            return new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private static void write(File f, String s) {
        if (f == null) return;
        try {
            File tmp = new File(f.getPath() + ".tmp");
            java.nio.file.Files.write(tmp.toPath(), s.getBytes(StandardCharsets.UTF_8));
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f); }
        } catch (Exception ignored) {
        }
    }

    private static String sha1(String s) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : h) b.append(String.format(Locale.ROOT, "%02x", x));
            return b.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
