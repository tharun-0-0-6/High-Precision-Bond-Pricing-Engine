package com.bondiq.dto;

import java.util.List;

public record ImportResult(
        int importedCount,
        int rejectedCount,
        List<ImportedRow> importedRows,
        List<RejectedRow> rejectedRows) {

    public ImportResult(int importedCount) {
        this(importedCount, 0, List.of(), List.of());
    }

    public record ImportedRow(int rowNumber, String identifier) {
    }

    public record RejectedRow(int rowNumber, String reason) {
    }
}
