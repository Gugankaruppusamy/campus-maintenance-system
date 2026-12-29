package com.campus.handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Serves static files (the HTML/CSS/JS frontend, and uploaded complaint photos). */
public class StaticFileHandler implements HttpHandler {

    private final Path root;
    private final String contextPrefix;

    public StaticFileHandler(String rootDir, String contextPrefix) {
        this.root = Paths.get(rootDir).toAbsolutePath().normalize();
        this.contextPrefix = contextPrefix;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = URLDecoder.decode(exchange.getRequestURI().getPath(), "UTF-8");
        String relative = path.startsWith(contextPrefix) ? path.substring(contextPrefix.length()) : path;
        if (relative.isEmpty() || relative.equals("/")) relative = "/index.html";

        Path file = root.resolve(relative.substring(1)).normalize();
        // Prevent path traversal outside the served root.
        if (!file.startsWith(root) || !Files.exists(file) || Files.isDirectory(file)) {
            byte[] body = "404 Not Found".getBytes("UTF-8");
            exchange.sendResponseHeaders(404, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
            return;
        }

        exchange.getResponseHeaders().set("Content-Type", contentType(file.toString()));
        byte[] bytes = Files.readAllBytes(file);
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private String contentType(String filename) {
        String f = filename.toLowerCase();
        if (f.endsWith(".html")) return "text/html; charset=utf-8";
        if (f.endsWith(".css")) return "text/css; charset=utf-8";
        if (f.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (f.endsWith(".json")) return "application/json; charset=utf-8";
        if (f.endsWith(".png")) return "image/png";
        if (f.endsWith(".jpg") || f.endsWith(".jpeg")) return "image/jpeg";
        if (f.endsWith(".gif")) return "image/gif";
        if (f.endsWith(".webp")) return "image/webp";
        if (f.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }
}
