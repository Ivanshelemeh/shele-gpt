package com.example.shelegpt.model;

public record IngestOutCome(String key, String status, int chunks, long removedOld) {
    public static IngestOutCome skipped(String k) {
        return new IngestOutCome(k, "SKIPPED", 0, 0);
    }

    public static IngestOutCome ingested(String k, int c, long r) {
        return new IngestOutCome(k, "INGESTED", c, r);
    }
}