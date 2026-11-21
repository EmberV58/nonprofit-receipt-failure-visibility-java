package org.example.nonprofit;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class InfraiClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String baseUrl;
    private final String key;

    public InfraiClient(String baseUrl, String key) {
        this.baseUrl = baseUrl;
        this.key = key;
    }

    public String request(String method, String path, String body) throws IOException, InterruptedException {
        int attempt = 0;
        while (true) {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json");
            builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            if (!envelope.contains("\"ok\"")) throw new IOException("invalid Infrai envelope");
            if (response.statusCode() == 429 && attempt < 3) {
                long delay = retryAfter(response.headers().firstValue("Retry-After").orElse(null), attempt);
                Thread.sleep(delay);
                attempt++;
                continue;
            }
            if (envelope.matches("(?s).*\"ok\"\\s*:\\s*false.*")) throw new InfraiException(envelope, response.statusCode());
            if (response.statusCode() >= 500) throw new IOException("Infrai transport status " + response.statusCode());
            return envelope;
        }
    }

    private long retryAfter(String header, int attempt) {
        try { return Math.max(100L, Long.parseLong(header) * 1000L); }
        catch (Exception ignored) { return 250L * (1L << attempt); }
    }

    public String createCron(String cronExpr, String task) throws Exception {
        return request("POST", "/v1/cron/create", "{\"cron_expr\":\"" + escape(cronExpr) + "\",\"task\":\"" + escape(task) + "\"}");
    }
    public String listRuns(String jobId) throws Exception { return request("GET", "/v1/cron/runs/list/" + jobId, null); }
    public String createQueue(String name) throws Exception { return request("POST", "/v1/queue/create", "{\"name\":\"" + escape(name) + "\"}"); }
    public String publish(String queue, String payload) throws Exception { return request("POST", "/v1/queue/publish", "{\"queue\":\"" + escape(queue) + "\",\"payload\":\"" + escape(payload) + "\"}"); }
    public String consume(String queue, int max, int visibility) throws Exception { return request("POST", "/v1/queue/consume", "{\"queue\":\"" + escape(queue) + "\",\"max_messages\":" + max + ",\"visibility_timeout\":" + visibility + "}"); }
    public String ack(String queue, String messageId) throws Exception { return request("POST", "/v1/queue/ack", "{\"queue\":\"" + escape(queue) + "\",\"message_id\":\"" + escape(messageId) + "\"}"); }
    public String listDlq(String queue) throws Exception { return request("GET", "/v1/queue/dlq/list/" + queue, null); }
    public String captureError(String exceptionPayload) throws Exception { return request("POST", "/v1/errors/capture", exceptionPayload); }
    public String errorGroups() throws Exception { return request("GET", "/v1/errors/groups", null); }

    private static String escape(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }
    public static final class InfraiException extends IOException {
        public InfraiException(String envelope, int status) { super("Infrai rejected request (HTTP " + status + "): " + envelope); }
    }
}
