package com.bondiq.controller;

import com.bondiq.dto.MarketObservationRequest;
import com.bondiq.dto.MarketObservationResponse;
import com.bondiq.service.MarketObservationApiService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/market-observations")
public class MarketObservationController {

    private final MarketObservationApiService marketObservationApiService;

    public MarketObservationController(MarketObservationApiService marketObservationApiService) {
        this.marketObservationApiService = marketObservationApiService;
    }

    @PostMapping
    public ResponseEntity<MarketObservationResponse> create(
            @Valid @RequestBody MarketObservationRequest request) {
        return ResponseEntity.status(201).body(marketObservationApiService.create(request));
    }
}
