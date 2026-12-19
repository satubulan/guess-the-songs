package server;

import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** HTTP server mini: client mengunduh mp3 lewat URL + URLConnection. */
public class SongHttpServer {
    private final HttpServer http;

    public SongHttpServer(SongLibrary library, int port) throws IOException {
        http = HttpServer.create(new InetSocketAddress(port), 0);
        http.createContext("/songs/", ex -> {
            try {
                // getPath() sudah di-decode (%20 -> spasi)
                String name = ex.getRequestURI().getPath().substring("/songs/".length());
                File f = library.audioFile(name);
                if (f == null || !f.isFile()) {
                    ex.sendResponseHeaders(404, -1);
                    return;
                }
                ex.getResponseHeaders().set("Content-Type", "audio/mpeg");
                ex.sendResponseHeaders(200, f.length());
                try (InputStream in = new BufferedInputStream(new FileInputStream(f));
                     OutputStream out = ex.getResponseBody()) {
                    in.transferTo(out); // Stream I/O: file -> jaringan
                }
            } catch (IOException ignored) {
                // client memutus koneksi, abaikan
            } finally {
                ex.close();
            }
        });
        http.setExecutor(Executors.newCachedThreadPool()); // satu thread per request
    }

    public void start() { http.start(); }
}
