package com.blaze.geminiftl;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Keeps Gemini's static files (scripts, styles, fonts, images on *.gstatic.com) on disk, so they are
 * downloaded once instead of on every launch, and drops analytics requests.
 * Everything else, including the page itself and all API calls, is left to the WebView.
 * Every decision is reported to Diagnostics, and its two switches can turn the cache and the blocking off.
 */
final class AssetCache {
    private static final String TAG = "AssetCache";
    private static final long MAX_TOTAL = 256L * 1024 * 1024;
    private static final long MAX_ENTRY = 24L * 1024 * 1024;
    private static final long DEFAULT_TTL_MS = 7L * 24 * 3600 * 1000;
    private static final long MAX_TTL_MS = 30L * 24 * 3600 * 1000;
    private static final long MIN_MAX_AGE_S = 3600;  //shorter lived files are not worth keeping

    private static final String[] CACHE_HOSTS = {"gstatic.com"};
    private static final String[] BLOCK_HOSTS = {
            "googletagmanager.com", "google-analytics.com", "analytics.google.com",
            "doubleclick.net", "googleadservices.com", "googlesyndication.com"};
    private static final String[] SKIP_REQUEST_HEADERS = {
            "accept-encoding", "cookie", "range", "if-none-match", "if-modified-since", "if-range",
            "cache-control", "pragma", "host", "connection", "content-length", "x-requested-with"};
    private static final String[] KEEP_RESPONSE_HEADERS = {
            "access-control-allow-origin", "access-control-expose-headers", "timing-allow-origin",
            "cross-origin-resource-policy", "x-content-type-options"};

    private final File dir;
    private final AtomicInteger stores = new AtomicInteger();
    private final AtomicBoolean trimming = new AtomicBoolean();

    AssetCache(Context context) {
        dir = new File(context.getCacheDir(), "asset-cache");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        trimAsync();
        if (!Diagnostics.cacheEnabled) {
            //The cache is off, so free what an earlier version or test left behind
            new Thread(new Runnable() {
                @Override
                public void run() {
                    clear();
                }
            }, "asset-cache-clear").start();
        }
    }

    /** Returns a response to serve, or null to let the WebView load the request itself. */
    WebResourceResponse intercept(WebResourceRequest request) {
        try {
            return handle(request);
        } catch (Exception e) {
            Log.w(TAG, "[intercept] " + request.getUrl(), e);
            Diagnostics.log(Diagnostics.ERR, request, 0, 0, 0, e.getClass().getSimpleName() + ": " + e.getMessage());
            return null;
        }
    }

    private WebResourceResponse handle(WebResourceRequest request) throws Exception {
        long start = SystemClock.elapsedRealtime();
        String host = request.getUrl().getHost();
        if (host == null) return null;
        if (matches(host, BLOCK_HOSTS)) {
            if (Diagnostics.blockEnabled) {
                Diagnostics.log(Diagnostics.BLOCK, request, 204, 0, 0, null);
                return new WebResourceResponse("text/plain", "utf-8", 204, "No Content",
                        new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
            }
            Diagnostics.log(Diagnostics.PASS, request, 0, 0, 0, "tracker blocking is off");
            return null;
        }
        if (!matches(host, CACHE_HOSTS)) {
            Diagnostics.log(Diagnostics.PASS, request, 0, 0, 0, null);
            return null;
        }
        if (!Diagnostics.cacheEnabled) {
            Diagnostics.log(Diagnostics.OFF, request, 0, 0, 0, "asset cache is off");
            return null;
        }
        if (!"GET".equals(request.getMethod()) || !"https".equals(request.getUrl().getScheme())) {
            Diagnostics.log(Diagnostics.PASS, request, 0, 0, 0, "not an https GET");
            return null;
        }
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (request.getRequestHeaders() != null) headers.putAll(request.getRequestHeaders());
        if (headers.containsKey("Range")) {
            Diagnostics.log(Diagnostics.RANGE, request, 0, 0, 0, headers.get("Range"));
            return null;
        }

        String url = request.getUrl().toString();
        String key = hash(normalize(url));
        File body = new File(dir, key + ".body");
        File meta = new File(dir, key + ".meta");

        WebResourceResponse hit = read(body, meta);
        if (hit != null) {
            Diagnostics.log(Diagnostics.HIT, request, 200, body.length(), SystemClock.elapsedRealtime() - start, null);
            return hit;
        }
        return download(request, url, headers, body, meta, start);
    }

    private WebResourceResponse read(File body, File meta) {
        try {
            if (!body.isFile() || !meta.isFile()) return null;
            Properties p = new Properties();
            try (InputStream in = new FileInputStream(meta)) {
                p.load(in);
            }
            if (System.currentTimeMillis() > Long.parseLong(p.getProperty("exp", "0"))) {
                //noinspection ResultOfMethodCallIgnored
                body.delete();
                //noinspection ResultOfMethodCallIgnored
                meta.delete();
                return null;
            }
            InputStream in = new FileInputStream(body);
            long now = System.currentTimeMillis();
            //noinspection ResultOfMethodCallIgnored
            body.setLastModified(now);  //least recently used files are trimmed first
            //noinspection ResultOfMethodCallIgnored
            meta.setLastModified(now);
            Map<String, String> headers = new HashMap<>();
            for (String name : KEEP_RESPONSE_HEADERS) {
                String value = p.getProperty("h." + name);
                if (value != null) headers.put(name, value);
            }
            return response(p.getProperty("mime", "application/octet-stream"), p.getProperty("enc"), headers, in);
        } catch (Exception e) {
            Log.w(TAG, "[read] " + body.getName(), e);
            return null;
        }
    }

    private WebResourceResponse download(WebResourceRequest request, String url, Map<String, String> requestHeaders,
                                         File body, File meta, long start) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        for (Map.Entry<String, String> e : requestHeaders.entrySet()) {
            if (!contains(SKIP_REQUEST_HEADERS, e.getKey().toLowerCase(Locale.US))) {
                c.setRequestProperty(e.getKey(), e.getValue());
            }
        }
        boolean handedOver = false;
        try {
            int status = c.getResponseCode();
            if (status != 200) {
                //let the WebView show its own error handling
                Diagnostics.log(Diagnostics.NON200, request, status, 0, SystemClock.elapsedRealtime() - start,
                        "WebView asks again" + (c.getHeaderField("Location") != null ? ", redirect" : ""));
                return null;
            }

            String contentType = c.getContentType();
            String mime = "application/octet-stream";
            String enc = null;
            if (contentType != null) {
                String[] parts = contentType.split(";");
                mime = parts[0].trim().toLowerCase(Locale.US);
                for (int i = 1; i < parts.length; i++) {
                    String part = parts[i].trim();
                    if (part.toLowerCase(Locale.US).startsWith("charset=")) enc = part.substring(8).replace("\"", "");
                }
            }
            if (enc == null && isText(mime)) enc = "utf-8";

            Map<String, String> headers = new HashMap<>();
            for (String name : KEEP_RESPONSE_HEADERS) {
                String value = c.getHeaderField(name);
                if (value != null) headers.put(name, value);
            }

            String cacheControl = c.getHeaderField("Cache-Control");
            long maxAge = maxAge(cacheControl);
            String why = notStorable(mime, cacheControl, maxAge, c);

            if (why != null) {
                //Not worth keeping, stream it straight through
                InputStream stream = c.getInputStream();
                handedOver = true;
                return response(mime, enc, headers, new Disconnecting(stream, c, request, start, why));
            }

            File tmp = new File(dir, body.getName() + "." + Long.toHexString(System.nanoTime()) + ".tmp");
            long size = 0;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
                byte[] buffer = new byte[16384];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    size += read;
                    if (size > MAX_ENTRY) {
                        //noinspection ResultOfMethodCallIgnored
                        tmp.delete();
                        Diagnostics.log(Diagnostics.TOOBIG, request, 200, size, SystemClock.elapsedRealtime() - start,
                                "over " + MAX_ENTRY / 1048576 + " MB, WebView asks again");
                        return null;
                    }
                    out.write(buffer, 0, read);
                }
            } catch (IOException e) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                throw e;
            }

            long ttl = maxAge < 0 ? DEFAULT_TTL_MS : Math.min(MAX_TTL_MS, maxAge * 1000);
            Properties p = new Properties();
            p.setProperty("exp", Long.toString(System.currentTimeMillis() + ttl));
            p.setProperty("mime", mime);
            if (enc != null) p.setProperty("enc", enc);
            for (Map.Entry<String, String> h : headers.entrySet()) p.setProperty("h." + h.getKey(), h.getValue());
            File metaTmp = new File(dir, meta.getName() + "." + Long.toHexString(System.nanoTime()) + ".tmp");
            try (OutputStream out = new FileOutputStream(metaTmp)) {
                p.store(out, null);
            }
            //Body first: read() needs both files, so a half written entry is never served
            if (!tmp.renameTo(body) || !metaTmp.renameTo(meta)) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                //noinspection ResultOfMethodCallIgnored
                metaTmp.delete();
                Diagnostics.log(Diagnostics.ERR, request, 200, size, SystemClock.elapsedRealtime() - start,
                        "could not save the file, WebView asks again");
                return null;
            }
            Diagnostics.log(Diagnostics.STORE, request, 200, size, SystemClock.elapsedRealtime() - start,
                    "kept " + Math.max(1, ttl / 3600000L) + " h, cache-control " + cacheControl);
            if (stores.incrementAndGet() % 20 == 0) trimAsync();
            return response(mime, enc, headers, new FileInputStream(body));
        } finally {
            if (!handedOver) c.disconnect();
        }
    }

    /** Why a response is not kept, or null when it is. Same rules as always, now with the reason. */
    private static String notStorable(String mime, String cacheControl, long maxAge, HttpURLConnection c) {
        StringBuilder sb = new StringBuilder();
        if (!isStorable(mime)) sb.append("type ").append(mime).append("; ");
        if (cacheControl != null && cacheControl.toLowerCase(Locale.US).matches(".*(no-store|no-cache).*")) {
            sb.append("cache-control ").append(cacheControl).append("; ");
        }
        if (maxAge >= 0 && maxAge < MIN_MAX_AGE_S) sb.append("max-age ").append(maxAge).append(" s; ");
        if (c.getContentLength() > MAX_ENTRY) sb.append("over ").append(MAX_ENTRY / 1048576).append(" MB; ");
        if (c.getHeaderField("Set-Cookie") != null) sb.append("sets a cookie; ");
        return sb.length() == 0 ? null : sb.substring(0, sb.length() - 2);
    }

    /** Deletes every kept file. */
    void clear() {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    /** {number of kept files, their size in bytes} */
    long[] stats() {
        long n = 0, bytes = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                bytes += f.length();
                if (f.getName().endsWith(".body")) n++;
            }
        }
        return new long[]{n, bytes};
    }

    private static WebResourceResponse response(String mime, String enc, Map<String, String> headers, InputStream in) {
        Map<String, String> h = new HashMap<>(headers);
        //These are public static files; the page loads them as modules, fonts and images from another origin
        if (!containsKeyIgnoreCase(h, "access-control-allow-origin")) h.put("Access-Control-Allow-Origin", "*");
        if (!containsKeyIgnoreCase(h, "cross-origin-resource-policy")) h.put("Cross-Origin-Resource-Policy", "cross-origin");
        return new WebResourceResponse(mime, enc, 200, "OK", h, in);
    }

    private static boolean isStorable(String mime) {
        return mime.contains("javascript") || mime.contains("ecmascript") || mime.equals("text/css")
                || mime.contains("font") || mime.startsWith("image/") || mime.equals("application/wasm")
                || mime.equals("application/json");
    }

    private static boolean isText(String mime) {
        return mime.startsWith("text/") || mime.contains("javascript") || mime.contains("ecmascript")
                || mime.contains("json") || mime.contains("svg") || mime.contains("xml");
    }

    private static long maxAge(String cacheControl) {
        if (cacheControl == null) return -1;
        for (String part : cacheControl.split(",")) {
            part = part.trim().toLowerCase(Locale.US);
            if (part.startsWith("max-age=")) {
                try {
                    return Long.parseLong(part.substring(8).replace("\"", "").trim());
                } catch (NumberFormatException ignored) {
                    return -1;
                }
            }
        }
        return -1;
    }

    //The wli query parameter only carries loading info and changes between loads
    private static String normalize(String url) {
        String u = url.replaceAll("([?&])wli=[^&]*(&|$)", "$1");
        while (u.endsWith("?") || u.endsWith("&")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private static String hash(String s) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-1").digest(s.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    private static boolean matches(String host, String[] domains) {
        for (String domain : domains) {
            if (host.equals(domain) || host.endsWith("." + domain)) return true;
        }
        return false;
    }

    private static boolean contains(String[] list, String value) {
        return Arrays.asList(list).contains(value);
    }

    private static boolean containsKeyIgnoreCase(Map<String, String> map, String key) {
        for (String k : map.keySet()) if (k.equalsIgnoreCase(key)) return true;
        return false;
    }

    private void trimAsync() {
        if (!trimming.compareAndSet(false, true)) return;
        Thread t = new Thread(() -> {
            try {
                trim();
            } finally {
                trimming.set(false);
            }
        }, "asset-cache-trim");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private void trim() {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) total += f.length();
        if (total <= MAX_TOTAL) return;
        Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : files) {
            if (total <= MAX_TOTAL * 8 / 10) break;
            total -= f.length();
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    /** Passes a download through, counts it and closes the connection when the WebView is done. */
    private static final class Disconnecting extends FilterInputStream {
        private final HttpURLConnection connection;
        private final WebResourceRequest request;
        private final long start;
        private final String note;
        private long bytes;
        private boolean logged;

        Disconnecting(InputStream in, HttpURLConnection connection, WebResourceRequest request, long start, String note) {
            super(in);
            this.connection = connection;
            this.request = request;
            this.start = start;
            this.note = note;
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) bytes++;
            return b;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int n = super.read(buffer, offset, length);
            if (n > 0) bytes += n;
            return n;
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                connection.disconnect();
                if (!logged) {
                    logged = true;
                    Diagnostics.log(Diagnostics.STREAM, request, 200, bytes, SystemClock.elapsedRealtime() - start, note);
                }
            }
        }
    }
}
