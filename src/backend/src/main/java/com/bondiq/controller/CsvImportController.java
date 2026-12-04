package com.bondiq.controller;

import com.bondiq.dto.ImportResult;
import com.bondiq.dto.MarketObservationResponse;
import com.bondiq.service.CsvImportService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class CsvImportController {

    private final CsvImportService csvImportService;

    public CsvImportController(CsvImportService csvImportService) {
        this.csvImportService = csvImportService;
    }

    @PostMapping(path = "/bonds/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResult importBonds(@RequestPart("file") MultipartFile file) {
        return csvImportService.importBonds(file);
    }

    @GetMapping("/market-observations")
    public java.util.List<MarketObservationResponse> listMarketObservations() {
        return csvImportService.listMarketObservations();
    }

    @PostMapping(path = "/market-observations/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResult importMarketObservations(@RequestPart("file") MultipartFile file) {
        return csvImportService.importMarketObservations(file);
    }

    @PostMapping(path = "/elasticity-observations/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResult importElasticityObservations(@RequestPart("file") MultipartFile file) {
        return csvImportService.importElasticityObservations(file);
    }
}
