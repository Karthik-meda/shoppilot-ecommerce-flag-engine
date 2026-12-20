package com.shoppilot.http;

import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lightweight request/response wrapper around JDK HttpExchange (zero external server frameworks).
 */
public class HttpContext {

    private final HttpExchange exchange;
    private final Map<String, String> pathParams;
    private final Map<String, String> queryParams;
    private final Map<String, String> cookies;
    private final Map<String, Object> attributes = new HashMap<>();
    private final String body;
    private int status = 200;
    private boolean responseSent = false;

    public HttpContext(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        this.exchange = exchange;
        this.pathParams = pathParams;
        this.queryParams = parseQuery(exchange.getRequestURI().getRawQuery());
        this.cookies = parseCookies(exchange.getRequestHeaders().getFirst("Cookie"));
        this.body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    public String method() {
        return exchange.getRequestMethod();
    }

    public String path() {
        return exchange.getRequestURI().getPath();
    }

    public String pathParam(String name) {
        return pathParams.get(name);
    }

    public String queryParam(String name) {
        return queryParams.get(name);
    }

    public String cookie(String name) {
        return cookies.get(name);
    }

    public String header(String name) {
        return exchange.getRequestHeaders().getFirst(name);
    }

    public String body() {
        return body;
    }

    public Map<String, Object> bodyAsMap() {
        if (body == null || body.isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        try {
            return JsonUtil.parseObject(body);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid JSON request body.");
        }
    }

    public Map<String, Object> optionalBodyAsMap() {
        if (body == null || body.isBlank()) {
            return Map.of();
        }
        return bodyAsMap();
    }

    public void attribute(String key, Object value) {
        attributes.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T attribute(String key) {
        return (T) attributes.get(key);
    }

    public HttpContext status(int statusCode) {
        this.status = statusCode;
        return this;
    }

    public void setCookie(String name, String value, int maxAgeSeconds, boolean httpOnly, boolean secure) {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append("=").append(value).append("; Path=/; Max-Age=").append(maxAgeSeconds);
        sb.append("; SameSite=Lax");
        if (httpOnly) {
            sb.append("; HttpOnly");
        }
        if (secure) {
            sb.append("; Secure");
        }
        exchange.getResponseHeaders().add("Set-Cookie", sb.toString());
    }

    public void clearCookie(String name) {
        exchange.getResponseHeaders().add("Set-Cookie", name + "=; Path=/; Max-Age=0; SameSite=Lax; HttpOnly");
    }

    public boolean isHttps() {
        return "https".equalsIgnoreCase(header("X-Forwarded-Proto"));
    }

    public void json(Object payload) throws IOException {
        byte[] bytes = JsonUtil.stringify(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
        responseSent = true;
    }

    public boolean isResponseSent() {
        return responseSent;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> result = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return result;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq == -1) {
                result.put(decode(pair), "");
            } else {
                result.put(decode(pair.substring(0, eq)), decode(pair.substring(eq + 1)));
            }
        }
        return result;
    }

    private static Map<String, String> parseCookies(String header) {
        Map<String, String> result = new LinkedHashMap<>();
        if (header == null || header.isBlank()) {
            return result;
        }
        for (String part : header.split(";")) {
            int eq = part.indexOf('=');
            if (eq == -1) {
                continue;
            }
            String key = part.substring(0, eq).trim();
            String val = part.substring(eq + 1).trim();
            result.put(key, val);
        }
        return result;
    }

    private static String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
