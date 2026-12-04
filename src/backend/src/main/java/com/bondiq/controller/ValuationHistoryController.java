package com.bondiq.controller;

import com.bondiq.dto.ValuationResponse;
import com.bondiq.service.ValuationHistoryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/valuations")
public class ValuationHistoryController {

    private final ValuationHistoryService valuationHistoryService;

    public ValuationHistoryController(ValuationHistoryService valuationHistoryService) {
        this.valuationHistoryService = valuationHistoryService;
    }

    @GetMapping("/history")
    public List<ValuationResponse> history(
            @RequestParam(required = false) String bondId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return valuationHistoryService.findHistory(bondId, fromDate, toDate);
    }
}
