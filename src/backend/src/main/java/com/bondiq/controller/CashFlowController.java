package com.bondiq.controller;

import com.bondiq.dto.BondCashFlowRequest;
import com.bondiq.dto.CashFlowResponse;
import com.bondiq.service.CashFlowApiService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/bonds/{id}/cashflows")
public class CashFlowController {

    private final CashFlowApiService cashFlowApiService;

    public CashFlowController(CashFlowApiService cashFlowApiService) {
        this.cashFlowApiService = cashFlowApiService;
    }

    @PostMapping
    public ResponseEntity<List<CashFlowResponse>> generate(
            @PathVariable String id, @Valid @RequestBody BondCashFlowRequest request) {
        return ResponseEntity.ok(cashFlowApiService.generate(id, request));
    }
}
