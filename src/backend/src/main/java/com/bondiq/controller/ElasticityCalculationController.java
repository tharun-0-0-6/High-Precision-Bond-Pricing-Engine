package com.bondiq.controller;

import com.bondiq.dto.ElasticityCalculationRequest;
import com.bondiq.dto.ElasticityCalculationResponse;
import com.bondiq.dto.ElasticityPairRequest;
import com.bondiq.dto.ElasticityScenarioResponse;
import com.bondiq.service.ElasticityCalculationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/elasticity")
public class ElasticityCalculationController {

    private final ElasticityCalculationService calculationService;

    public ElasticityCalculationController(ElasticityCalculationService calculationService) {
        this.calculationService = calculationService;
    }

    @PostMapping("/calculate")
    public ElasticityCalculationResponse calculate(@Valid @RequestBody ElasticityCalculationRequest request) {
        return calculationService.calculate(request);
    }

    @PostMapping("/calculate-pair")
    public ElasticityScenarioResponse calculateHistoricalPair(@Valid @RequestBody ElasticityPairRequest request) {
        return calculationService.calculatePair(request);
    }

    @PostMapping("/simulate")
    public ElasticityScenarioResponse simulate(@Valid @RequestBody ElasticityPairRequest request) {
        return calculationService.simulate(request);
    }
}
