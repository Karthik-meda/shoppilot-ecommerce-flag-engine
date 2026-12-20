package com.shoppilot.http;

import com.shoppilot.service.AppException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Lightweight HTTP router and static file server built solely on JDK HttpServer.
 */
public class SimpleHttpServer {

    @FunctionalInterface
    public interface RouteHandler {
        void handle(HttpContext ctx) throws Exception;
    }

    private record RouteEntry(String method, String[] patternParts, int paramCount, RouteHandler handler) {
    }

    private record FilterEntry(String prefix, boolean wildcard, RouteHandler handler) {
    }

    private final List<FilterEntry> filters = new ArrayList<>();
    private final List<RouteEntry> routes = new ArrayList<>();
    private final Path frontendDir;
    private HttpServer server;

    public SimpleHttpServer(Path frontendDir) {
        this.frontendDir = frontendDir.toAbsolutePath().normalize();
    }

    public void before(RouteHandler handler) {
        filters.add(new FilterEntry("", true, handler));
    }

    public void before(String pattern, RouteHandler handler) {
        boolean wildcard = pattern.endsWith("/*");
        String prefix = wildcard ? pattern.substring(0, pattern.length() - 2) : pattern;
        filters.add(new FilterEntry(prefix, wildcard, handler));
    }

    public void get(String pattern, RouteHandler handler) {
        addRoute("GET", pattern, handler);
    }

    public void post(String pattern, RouteHandler handler) {
        addRoute("POST", pattern, handler);
    }

    public void put(String pattern, RouteHandler handler) {
        addRoute("PUT", pattern, handler);
    }

    public void delete(String pattern, RouteHandler handler) {
        addRoute("DELETE", pattern, handler);
    }

    private void addRoute(String method, String pattern, RouteHandler handler) {
        String[] parts = splitPath(pattern);
        int paramCount = 0;
        for (String part : parts) {
            if (part.startsWith("{") && part.endsWith("}")) {
                paramCount++;
            }
        }
        routes.add(new RouteEntry(method, parts, paramCount, handler));
        // Sort exact routes before parameterized routes so /api/products/search wins over /api/products/{id}.
        routes.sort((a, b) -> Integer.compare(a.paramCount(), b.paramCount()));
    }

    public void start(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::dispatch);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void dispatch(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        Map<String, String> matchedParams = new LinkedHashMap<>();
        RouteEntry matchedRoute = findRoute(method, path, matchedParams);
        HttpContext ctx = new HttpContext(exchange, matchedParams);

        try {
            if (matchedRoute != null) {
                for (FilterEntry filter : filters) {
                    if (matchesFilter(filter, path)) {
                        filter.handler().handle(ctx);
                        if (ctx.isResponseSent()) {
                            return;
                        }
                    }
                }
                matchedRoute.handler().handle(ctx);
                return;
            }

            if ("GET".equalsIgnoreCase(method) && serveStaticFile(exchange, path)) {
                return;
            }

            ctx.status(404).json(Map.of("error", "Route not found: " + method + " " + path));
        } catch (AppException e) {
            ctx.status(e.getStatusCode()).json(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            System.err.println("Unhandled server error on " + path + ": " + e.getMessage());
            ctx.status(500).json(Map.of("error", "Internal server error."));
        }
    }

    private RouteEntry findRoute(String method, String path, Map<String, String> outParams) {
        String[] requestParts = splitPath(path);
        for (RouteEntry route : routes) {
            if (!route.method().equalsIgnoreCase(method)) {
                continue;
            }
            if (route.patternParts().length != requestParts.length) {
                continue;
            }
            Map<String, String> candidate = new LinkedHashMap<>();
            boolean match = true;
            for (int i = 0; i < requestParts.length; i++) {
                String pat = route.patternParts()[i];
                String req = requestParts[i];
                if (pat.startsWith("{") && pat.endsWith("}")) {
                    candidate.put(pat.substring(1, pat.length() - 1), req);
                } else if (!pat.equals(req)) {
                    match = false;
                    break;
                }
            }
            if (match) {
                outParams.putAll(candidate);
                return route;
            }
        }
        return null;
    }

    private boolean serveStaticFile(HttpExchange exchange, String requestPath) throws IOException {
        if (!Files.isDirectory(frontendDir)) {
            return false;
        }
        String cleanPath = "/".equals(requestPath) ? "/index.html" : requestPath;
        if (cleanPath.startsWith("/")) {
            cleanPath = cleanPath.substring(1);
        }

        Path target = frontendDir.resolve(cleanPath).normalize();
        if (!target.startsWith(frontendDir) || !Files.isRegularFile(target)) {
            return false;
        }

        byte[] content = Files.readAllBytes(target);
        exchange.getResponseHeaders().set("Content-Type", detectMimeType(target.getFileName().toString()));
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, content.length);
        exchange.getResponseBody().write(content);
        exchange.close();
        return true;
    }

    private static boolean matchesFilter(FilterEntry filter, String path) {
        if (filter.prefix().isEmpty()) {
            return true;
        }
        if (filter.wildcard()) {
            return path.equals(filter.prefix()) || path.startsWith(filter.prefix() + "/");
        }
        return path.equals(filter.prefix());
    }

    private static String[] splitPath(String path) {
        if (path == null || path.isEmpty() || "/".equals(path)) {
            return new String[0];
        }
        String trimmed = path.startsWith("/") ? path.substring(1) : path;
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/");
    }

    private static String detectMimeType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".html")) return "text/html; charset=utf-8";
        if (lower.endsWith(".css")) return "text/css; charset=utf-8";
        if (lower.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (lower.endsWith(".json")) return "application/json; charset=utf-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        return "application/octet-stream";
    }
}
