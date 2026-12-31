package io.github.togekk39.splitjet;

import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public class TransferTest {
    public static void main(String[] args) throws Exception {
        byte[] source = new byte[1000003];
        new Random(39).nextBytes(source);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ExecutorService pool = Executors.newCachedThreadPool();
        server.setExecutor(pool);
        server.createContext("/", x -> {
            String path = x.getRequestURI().getPath();
            String range = x.getRequestHeaders().getFirst("Range");
            boolean part = range != null && !path.equals("/ignore");
            int first = 0, last = source.length - 1;
            if (part) {
                String[] pair = range.substring(6).split("-");
                first = Integer.parseInt(pair[0]);
                last = Integer.parseInt(pair[1]);
                x.getResponseHeaders().set("Content-Range", "bytes " + first + "-" + last + "/" + source.length);
            }
            boolean changed = path.equals("/change") && x.getRequestHeaders().containsKey("If-Range");
            if (!path.equals("/untagged")) x.getResponseHeaders().set("ETag", changed ? "\"v2\"" : "\"v1\"");
            int length = last - first + 1;
            x.sendResponseHeaders(part ? 206 : 200, length);
            try (OutputStream out = x.getResponseBody()) { out.write(source, first, length); }
        });
        server.start();
        try {
            for (String mode : List.of("range", "ignore", "untagged", "change")) {
                for (int count : List.of(1,2,4,8)) {
                    Transfer t = new Transfer(new URL("http://127.0.0.1:" + server.getAddress().getPort() + "/" + mode));
                    File f = File.createTempFile("test", ".part");
                    try {
                        t.download(f, count);
                        if (mode.equals("change") && count > 1) throw new AssertionError("mixed versions");
                        if (!Arrays.equals(source, Files.readAllBytes(f.toPath()))) throw new AssertionError(mode);
                        if (t.connections != (mode.equals("range") ? count : 1)) throw new AssertionError("connections");
                    } catch (ExecutionException e) {
                        if (!mode.equals("change") || !(e.getCause() instanceof IOException)) throw e;
                    } finally { f.delete(); }
                }
                System.out.println(mode + " passed");
            }
        } finally { server.stop(0); pool.shutdownNow(); }
    }
}
