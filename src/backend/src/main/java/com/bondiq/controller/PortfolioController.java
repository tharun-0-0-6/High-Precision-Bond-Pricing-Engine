package com.bondiq.controller;

import com.bondiq.dto.PortfolioRequest;
import com.bondiq.dto.PortfolioHoldingRequest;
import com.bondiq.dto.PortfolioResponse;
import com.bondiq.dto.PortfolioValuationResponse;
import com.bondiq.service.PortfolioApiService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/portfolios")
public class PortfolioController {

    private final PortfolioApiService portfolioApiService;

    public PortfolioController(PortfolioApiService portfolioApiService) {
        this.portfolioApiService = portfolioApiService;
    }

    @GetMapping
    public List<PortfolioResponse> findAll() {
        return portfolioApiService.findAll();
    }

    @PostMapping
    public ResponseEntity<PortfolioResponse> create(@Valid @RequestBody PortfolioRequest request) {
        return ResponseEntity.status(201).body(portfolioApiService.create(request));
    }

    @GetMapping("/{id}/valuation")
    public PortfolioValuationResponse valuation(
            @PathVariable Long id, @RequestParam @NotNull LocalDate asOfDate) {
        return portfolioApiService.valuation(id, asOfDate);
    }

    @PostMapping("/{id}/holdings")
    public PortfolioResponse addHolding(@PathVariable Long id,
                                        @Valid @RequestBody PortfolioHoldingRequest request) {
        return portfolioApiService.addHolding(id, request);
    }

    @PutMapping("/{id}/holdings/{bondId}")
    public PortfolioResponse updateHolding(@PathVariable Long id, @PathVariable String bondId,
                                           @Valid @RequestBody PortfolioHoldingRequest request) {
        return portfolioApiService.updateHolding(id, bondId, request);
    }

    @DeleteMapping("/{id}/holdings/{bondId}")
    public PortfolioResponse removeHolding(@PathVariable Long id, @PathVariable String bondId) {
        return portfolioApiService.removeHolding(id, bondId);
    }
}
