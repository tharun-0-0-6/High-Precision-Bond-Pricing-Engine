package com.bondiq.controller;

import com.bondiq.service.CsvReportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/reports")
public class CsvReportController {

    private static final MediaType CSV_MEDIA_TYPE = new MediaType("text", "csv", StandardCharsets.UTF_8);
    private final CsvReportService csvReportService;

    public CsvReportController(CsvReportService csvReportService) {
        this.csvReportService = csvReportService;
    }

    @GetMapping("/valuation/{id}/csv")
    public ResponseEntity<byte[]> exportValuation(@PathVariable long id) {
        return csvResponse("valuation-" + id + ".csv", csvReportService.valuationCsv(id));
    }

    @GetMapping("/cashflows/{bondId}/csv")
    public ResponseEntity<byte[]> exportCashFlows(@PathVariable String bondId) {
        return csvResponse("cashflows-" + bondId + ".csv", csvReportService.cashFlowsCsv(bondId));
    }

    @GetMapping("/portfolio/{id}/csv")
    public ResponseEntity<byte[]> exportPortfolio(@PathVariable long id,
                                                   @RequestParam LocalDate asOfDate) {
        return csvResponse("portfolio-" + id + "-" + asOfDate + ".csv",
                csvReportService.portfolioValuationCsv(id, asOfDate));
    }

    @GetMapping("/elasticity-observations/csv")
    public ResponseEntity<byte[]> exportElasticityObservations() {
        return csvResponse("elasticity-observations.csv",
                csvReportService.elasticityObservationsCsv());
    }

    @GetMapping("/elasticity-results/csv")
    public ResponseEntity<byte[]> exportElasticityResults(
            @RequestParam(required = false) String mode,
            @RequestParam(required = false) String seriesId) {
        return csvResponse("elasticity-results.csv",
                csvReportService.elasticityResultsCsv(mode, seriesId));
    }

    private ResponseEntity<byte[]> csvResponse(String filename, String content) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(CSV_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(content.getBytes(StandardCharsets.UTF_8));
    }
}
