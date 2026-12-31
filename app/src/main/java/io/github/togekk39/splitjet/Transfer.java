package io.github.togekk39.splitjet;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.*;

final class Transfer {
    private final URL url;
    final AtomicLong bytes = new AtomicLong();
    volatile long size = -1;
    volatile int connections = 1;
    volatile boolean cancelled;

    Transfer(URL url) { this.url = url; }

    private HttpURLConnection request(String range, String tag) throws IOException {
        if (cancelled) throw new InterruptedIOException();
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Accept-Encoding", "identity");
        if (range != null) c.setRequestProperty("Range", "bytes=" + range);
        if (tag != null) c.setRequestProperty("If-Range", tag);
        return c;
    }

    void download(File file, int count) throws Exception {
        if (count < 1 || count > 8) throw new IllegalArgumentException();
        String tag = null;
        if (count > 1) {
            HttpURLConnection probe = request("0-0", null);
            try {
                int code = probe.getResponseCode();
                if (code == 200) {
                    single(probe, file);
                    return;
                }
                Matcher m = Pattern.compile("bytes 0-0/([0-9]{1,18})")
                    .matcher(String.valueOf(probe.getHeaderField("Content-Range")));
                String etag = probe.getHeaderField("ETag");
                if (code == 206 && m.matches() && etag != null && etag.matches("\"[^\"]*\"")) {
                    size = Long.parseLong(m.group(1));
                    if (size >= count) tag = etag;
                }
            } finally { probe.disconnect(); }
        }
        if (tag == null) {
            HttpURLConnection full = request(null, null);
            try { single(full, file); } finally { full.disconnect(); }
            return;
        }
        parallel(file, count, tag);
    }

    private void single(HttpURLConnection c, File file) throws IOException {
        int status = c.getResponseCode();
        if (status != 200) throw new IOException("HTTP " + status);
        size = c.getContentLengthLong();
        copy(c, file, 0, size);
    }

    private void parallel(File file, int count, String tag) throws Exception {
        connections = count;
        ExecutorService pool = Executors.newFixedThreadPool(count);
        List<Callable<Void>> jobs = new ArrayList<>();
        long chunk = size / count;
        for (int i = 0; i < count; i++) {
            long start = chunk * i;
            long end = i == count - 1 ? size - 1 : start + chunk - 1;
            jobs.add(() -> {
                String range = start + "-" + end;
                HttpURLConnection c = request(range, tag);
                try {
                    if (c.getResponseCode() != 206 ||
                        !("bytes " + range + "/" + size).equals(c.getHeaderField("Content-Range")) ||
                        !tag.equals(c.getHeaderField("ETag"))) {
                        throw new IOException("Range or version mismatch");
                    }
                    copy(c, file, start, end - start + 1);
                    return null;
                } finally { c.disconnect(); }
            });
        }
        try {
            for (Future<Void> f : pool.invokeAll(jobs)) f.get();
        } finally { pool.shutdownNow(); }
    }

    private void copy(HttpURLConnection c, File file, long start, long expected) throws IOException {
        String encoding = c.getContentEncoding();
        if (encoding != null && !"identity".equalsIgnoreCase(encoding)) throw new IOException("Encoding");
        try (InputStream in = c.getInputStream(); RandomAccessFile out = new RandomAccessFile(file, "rw")) {
            out.seek(start);
            byte[] buffer = new byte[65536];
            long done = 0;
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (cancelled || Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                if (expected >= 0 && n > expected - done) throw new IOException("Oversized response");
                out.write(buffer, 0, n);
                done += n;
                bytes.addAndGet(n);
            }
            if (expected >= 0 && done != expected) throw new EOFException();
        }
    }
}
