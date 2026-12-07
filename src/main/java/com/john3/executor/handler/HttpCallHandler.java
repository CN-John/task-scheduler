package com.john3.executor.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.john3.api.dto.ExecuteResult;
import com.john3.api.dto.JobContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通用 HTTP 调用 Handler：任何业务系统只要暴露 HTTP 接口，就能用本 Handler 定时调用，
 * 不需要往本工程里写代码。
 *
 * <p>支持的 params：
 * <ul>
 *   <li>{@code url}            必填，支持 ${jobCode}/${instanceId}/${datetime}/${timestamp}/${uuid}/${params.xxx} 占位符</li>
 *   <li>{@code method}         GET/POST/PUT/DELETE/PATCH，默认 GET</li>
 *   <li>{@code headers}        JSON 对象，如 {"Authorization":"Bearer xxx"}</li>
 *   <li>{@code body}           字符串，或 JSON 对象/数组（对象会被序列化成 JSON）</li>
 *   <li>{@code contentType}    默认 application/json;charset=UTF-8（仅在有 body 时）</li>
 *   <li>{@code timeoutMs}      请求超时，默认 10000</li>
 *   <li>{@code successCodes}   判定成功的状态码，默认 2xx；可写 "200,201" 或 "200-299"</li>
 *   <li>{@code expectBodyContains} 响应体必须包含的字符串，不满足判失败</li>
 *   <li>{@code insecure}       true 时跳过 HTTPS 证书校验（内网自签证书用）</li>
 * </ul>
 */
@Slf4j
@Component("httpCallHandler")
@RequiredArgsConstructor
public class HttpCallHandler implements JobHandler {

    private static final int DEFAULT_TIMEOUT_MS = 10_000;
    private static final int MAX_OUTPUT = 2000;
    private static final DateTimeFormatter DATETIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern PARAM_REF =
            Pattern.compile("\\$\\{params\\.([A-Za-z0-9_.-]+)}");

    private final ObjectMapper objectMapper;

    private final HttpClient defaultClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private volatile HttpClient insecureClientCache;

    @Override
    public ExecuteResult execute(JobContext context) throws Exception {
        Map<String, Object> params = context.getParams() == null ? Map.of() : context.getParams();

        String rawUrl = pick(params.get("url"), null);
        if (rawUrl == null) {
            return ExecuteResult.fail("HTTP_PARAM_MISSING", "缺少必填参数 url");
        }
        String url = render(rawUrl, context);
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return ExecuteResult.fail("HTTP_PARAM_INVALID", "url 必须以 http:// 或 https:// 开头: " + url);
        }

        String method = pick(params.get("method"), "GET").toUpperCase();
        int timeoutMs = intParam(params.get("timeoutMs"),
                intParam(params.get("timeoutSeconds"), DEFAULT_TIMEOUT_MS / 1000) * 1000);
        if (timeoutMs <= 0) {
            timeoutMs = DEFAULT_TIMEOUT_MS;
        }
        boolean insecure = Boolean.parseBoolean(pick(params.get("insecure"), "false"));

        // body：对象/数组序列化成 JSON，字符串原样（仍做占位符替换）
        String body = null;
        Object rawBody = params.get("body");
        if (rawBody instanceof Map || rawBody instanceof List) {
            body = objectMapper.writeValueAsString(rawBody);
            body = render(body, context);
        } else if (rawBody != null && !String.valueOf(rawBody).isBlank()) {
            body = render(String.valueOf(rawBody), context);
        }

        HttpRequest.Builder request;
        try {
            request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .method(method, body == null
                            ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return ExecuteResult.fail("HTTP_PARAM_INVALID", "url 不合法: " + url + " (" + e.getMessage() + ")");
        }

        boolean hasContentType = false;
        Object rawHeaders = params.get("headers");
        if (rawHeaders instanceof Map<?, ?> headerMap) {
            for (Map.Entry<?, ?> entry : headerMap.entrySet()) {
                String name = String.valueOf(entry.getKey());
                String value = render(entry.getValue() == null ? "" : String.valueOf(entry.getValue()), context);
                if ("content-type".equalsIgnoreCase(name)) {
                    hasContentType = true;
                }
                try {
                    request.header(name, value);
                } catch (IllegalArgumentException e) {
                    return ExecuteResult.fail("HTTP_PARAM_INVALID",
                            "请求头不合法: " + name + "（Host/Content-Length 等由客户端接管）");
                }
            }
        } else if (rawHeaders != null && !String.valueOf(rawHeaders).isBlank()) {
            return ExecuteResult.fail("HTTP_PARAM_INVALID", "headers 必须是 JSON 对象，如 {\"X-Token\":\"abc\"}");
        }
        if (!hasContentType && body != null) {
            request.header("Content-Type", pick(params.get("contentType"), "application/json;charset=UTF-8"));
        }

        HttpClient client = insecure ? insecureClient() : defaultClient;
        long begin = System.currentTimeMillis();
        HttpResponse<String> response;
        try {
            response = client.send(request.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            return ExecuteResult.fail("HTTP_TIMEOUT", method + " " + url + " 超时（" + timeoutMs + " ms）");
        } catch (ConnectException e) {
            return ExecuteResult.fail("HTTP_CONNECT_FAILED", "无法连接 " + url + ": " + e.getMessage());
        } catch (IOException e) {
            return ExecuteResult.fail("HTTP_REQUEST_FAILED", method + " " + url + " 请求失败: " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ExecuteResult.fail("HTTP_REQUEST_FAILED", method + " " + url + " 被中断");
        }
        long cost = System.currentTimeMillis() - begin;

        int status = response.statusCode();
        String responseBody = response.body() == null ? "" : response.body();
        String brief = truncate(responseBody);

        if (!statusAllowed(status, pick(params.get("successCodes"), null))) {
            log.warn("任务 {} 调用 {} {} 返回 {}", context.getJobCode(), method, url, status);
            return ExecuteResult.fail("HTTP_STATUS_" + status,
                    method + " " + url + " 返回 " + status + "，响应: " + brief + "（" + cost + " ms）");
        }

        String expect = pick(params.get("expectBodyContains"), null);
        if (expect != null && !responseBody.contains(expect)) {
            return ExecuteResult.fail("HTTP_ASSERT_FAILED",
                    method + " " + url + " 返回 " + status + " 但响应未包含 [" + expect + "]，实际响应: " + brief);
        }

        String output = String.format("%s %s -> %d（%d ms），响应: %s", method, url, status, cost, brief);
        log.info("任务 {} {}", context.getJobCode(), output);
        return ExecuteResult.ok(output);
    }

    /** 支持 ${jobCode} ${instanceId} ${datetime} ${timestamp} ${uuid} ${params.xxx} */
    private String render(String text, JobContext context) {
        if (text == null || !text.contains("${")) {
            return text;
        }
        Map<String, Object> params = context.getParams() == null ? Map.of() : context.getParams();
        String result = text
                .replace("${jobCode}", context.getJobCode() == null ? "" : context.getJobCode())
                .replace("${instanceId}", context.getInstanceId() == null ? "" : String.valueOf(context.getInstanceId()))
                .replace("${shardingId}", String.valueOf(context.getShardingId()))
                .replace("${shardingTotal}", String.valueOf(context.getShardingTotal()))
                .replace("${traceId}", context.getTraceId() == null ? "" : context.getTraceId())
                .replace("${datetime}", LocalDateTime.now().format(DATETIME))
                .replace("${timestamp}", String.valueOf(System.currentTimeMillis()))
                .replace("${uuid}", UUID.randomUUID().toString());

        Matcher matcher = PARAM_REF.matcher(result);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            Object value = params.get(matcher.group(1));
            matcher.appendReplacement(builder, Matcher.quoteReplacement(value == null ? "" : String.valueOf(value)));
        }
        matcher.appendTail(builder);
        return builder.toString();
    }

    private boolean statusAllowed(int status, String spec) {
        if (spec == null || spec.isBlank()) {
            return status >= 200 && status < 300;
        }
        for (String part : spec.split(",")) {
            String item = part.trim();
            if (item.isEmpty()) {
                continue;
            }
            int dash = item.indexOf('-');
            try {
                if (dash > 0) {
                    int low = Integer.parseInt(item.substring(0, dash).trim());
                    int high = Integer.parseInt(item.substring(dash + 1).trim());
                    if (status >= low && status <= high) {
                        return true;
                    }
                } else if (status == Integer.parseInt(item)) {
                    return true;
                }
            } catch (NumberFormatException ignore) {
                // 配置写错就按不匹配处理，交给失败分支暴露出来
            }
        }
        return false;
    }

    /** 内网自签证书场景：跳过证书与主机名校验 */
    private HttpClient insecureClient() {
        HttpClient cached = insecureClientCache;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (insecureClientCache == null) {
                insecureClientCache = buildInsecureClient();
            }
            return insecureClientCache;
        }
    }

    private HttpClient buildInsecureClient() {
        TrustManager[] trustAll = new TrustManager[]{new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        }};
        try {
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAll, new SecureRandom());
            SSLParameters sslParameters = new SSLParameters();
            sslParameters.setEndpointIdentificationAlgorithm("");
            log.warn("httpCallHandler 使用 insecure=true，已关闭 HTTPS 证书校验");
            return HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .sslContext(sslContext)
                    .sslParameters(sslParameters)
                    .build();
        } catch (Exception e) {
            throw new IllegalStateException("构建 insecure HttpClient 失败", e);
        }
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return oneLine.length() > MAX_OUTPUT ? oneLine.substring(0, MAX_OUTPUT) + "..." : oneLine;
    }

    private static String pick(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? fallback : text;
    }

    private static int intParam(Object value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
