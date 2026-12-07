package com.smartbmi.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Serves static frontend assets (HTML, CSS, JS, vendor libraries, SVG) safely
 * from the classpath (/public) with a filesystem fallback for local development.
 */
public final class StaticFileHandler implements HttpHandler {
    private static final String CLASSPATH_ROOT = "/public";
    private static final Path DISK_ROOT = Path.of("src", "main", "resources", "public").toAbsolutePath().normalize();

    private static final Map<String, String> MIME_TYPES = Map.ofEntries(
            Map.entry(".html", "text/html; charset=utf-8"),
            Map.entry(".css", "text/css; charset=utf-8"),
            Map.entry(".js", "application/javascript; charset=utf-8"),
            Map.entry(".json", "application/json; charset=utf-8"),
            Map.entry(".svg", "image/svg+xml"),
            Map.entry(".png", "image/png"),
            Map.entry(".ico", "image/x-icon"),
            Map.entry(".txt", "text/plain; charset=utf-8")
    );

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        String rawPath = exchange.getRequestURI().getPath();
        if (rawPath == null || rawPath.equals("/") || rawPath.isBlank()) {
            rawPath = "/index.html";
        }

        // Prevent path traversal and normalize relative resource path.
        if (rawPath.contains("..") || rawPath.contains("\\")) {
            sendText(exchange, 403, "Forbidden");
            return;
        }
        String cleanPath = rawPath.startsWith("/") ? rawPath.substring(1) : rawPath;
        if (cleanPath.isEmpty()) {
            cleanPath = "index.html";
        }

        byte[] content = loadAsset(cleanPath);
        if (content == null) {
            sendText(exchange, 404, "404 - Page or resource not found");
            return;
        }

        String contentType = resolveMimeType(cleanPath);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if ("HEAD".equalsIgnoreCase(method)) {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
            return;
        }
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(content);
        }
    }

    private static byte[] loadAsset(String cleanPath) throws IOException {
        Path resolved = DISK_ROOT.resolve(cleanPath).normalize();
        if (resolved.startsWith(DISK_ROOT) && Files.isRegularFile(resolved)) {
            return Files.readAllBytes(resolved);
        }
        try (InputStream stream = StaticFileHandler.class.getResourceAsStream(CLASSPATH_ROOT + "/" + cleanPath)) {
            if (stream != null) {
                return stream.readAllBytes();
            }
        }
        return null;
    }

    private static String resolveMimeType(String path) {
        int dot = path.lastIndexOf('.');
        if (dot >= 0) {
            String ext = path.substring(dot).toLowerCase();
            return MIME_TYPES.getOrDefault(ext, "application/octet-stream");
        }
        return "application/octet-stream";
    }

    private static void sendText(HttpExchange exchange, int status, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
