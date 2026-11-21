package org.example.nonprofit;

public final class ReceiptServiceTest {
    public static void main(String[] args) throws Exception {
        ReceiptService service = new ReceiptService(null);
        if (!service.shouldEscalate("{\"status\":\"FAILED\"}")) throw new AssertionError("failed run must escalate");
        if (service.shouldEscalate("{\"status\":\"SUCCEEDED\"}")) throw new AssertionError("successful run must stay quiet");
        if (service.shouldEscalate("{\"ok\":true,\"data\":{\"status\":\"SUCCEEDED\"},\"error\": null,\"metadata\":{}}"))
            throw new AssertionError("null error must stay quiet");
        if (!service.shouldEscalate("{\"error\": {\"message\":\"rejected\"}}"))
            throw new AssertionError("non-null error must escalate");
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        java.util.concurrent.atomic.AtomicInteger attempts = new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/v1/queue/ack", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            boolean valid = body.equals("{\"queue\":\"receipts\",\"message_id\":\"message-1\"}");
            int status = !valid ? 400 : attempts.incrementAndGet() < 3 ? 429 : 200;
            String response = status == 200 ? "{\"ok\":true,\"error\":null}" : "{\"ok\": false,\"error\":\"retry\"}";
            exchange.getResponseHeaders().set("Retry-After", "0");
            byte[] bytes = response.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            InfraiClient client = new InfraiClient("http://127.0.0.1:" + server.getAddress().getPort(), "test");
            client.ack("receipts", "message-1");
            if (attempts.get() != 3) throw new AssertionError("429 envelopes must retry");
        } finally {
            server.stop(0);
        }
        System.out.println("ReceiptServiceTest passed");
    }
}
