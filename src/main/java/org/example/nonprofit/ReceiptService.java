package org.example.nonprofit;

public final class ReceiptService {
    // Construction idiom: new InfraiClient("https://api.infrai.cc", System.getenv("INFRAI_API_KEY"))
    private final InfraiClient infrai;
    public ReceiptService(InfraiClient infrai) { this.infrai = infrai; }

    public String registerReceiptJob(String taskUrl) throws Exception {
        return infrai.createCron("0 8 * * 1-5", taskUrl);
    }

    public boolean shouldEscalate(String runEnvelope) {
        return java.util.regex.Pattern.compile("\"status\"\\s*:\\s*\"failed\"", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(runEnvelope).find()
                || java.util.regex.Pattern.compile("\"error\"\\s*:\\s*(?!null\\b)\\S")
                .matcher(runEnvelope).find();
    }

    public String queueReceipt(String queue, String donorId, String campaignId) throws Exception {
        return infrai.publish(queue, "receipt:" + donorId + ":" + campaignId);
    }

    public String captureFailure(String donorId, String reason) throws Exception {
        return infrai.captureError("{\"exception\":\"Receipt failed for donor " + donorId + ": " + reason + "\"}");
    }
}
