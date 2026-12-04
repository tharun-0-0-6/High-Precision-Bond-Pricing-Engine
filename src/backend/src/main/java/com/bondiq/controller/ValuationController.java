package com.bondiq.controller;

import com.bondiq.dto.PriceValuationRequest;
import com.bondiq.dto.PriceValuationResponse;
import com.bondiq.dto.RiskValuationRequest;
import com.bondiq.dto.RiskValuationResponse;
import com.bondiq.dto.YtmValuationRequest;
import com.bondiq.dto.YtmValuationResponse;
import com.bondiq.dto.BatchValuationRequest;
import com.bondiq.dto.BatchValuationResponse;
import com.bondiq.service.ValuationApiService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/valuations")
public class ValuationController {

    private final ValuationApiService valuationApiService;

    public ValuationController(ValuationApiService valuationApiService) {
        this.valuationApiService = valuationApiService;
    }

    @PostMapping("/price")
    public PriceValuationResponse price(@Valid @RequestBody PriceValuationRequest request) {
        return valuationApiService.price(request);
    }

    @PostMapping("/ytm")
    public YtmValuationResponse solveYtm(@Valid @RequestBody YtmValuationRequest request) {
        return valuationApiService.solveYtm(request);
    }

    @PostMapping("/risk")
    public RiskValuationResponse risk(@Valid @RequestBody RiskValuationRequest request) {
        return valuationApiService.risk(request);
    }

    @PostMapping("/batch")
    public BatchValuationResponse batch(@Valid @RequestBody BatchValuationRequest request) {
        return valuationApiService.batch(request);
    }
}
