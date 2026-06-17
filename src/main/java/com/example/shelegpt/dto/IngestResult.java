package com.example.shelegpt.dto;

public record IngestResult(String filename, String status, int chunks, String error) {
    public static IngestResult ok(String filename, int ch) {
        return new IngestResult(filename, "OK", ch, null);
    }

    public static IngestResult failed(String filename, String error) {
        return new IngestResult(filename, "FAILED", 0, error);
    }
}
