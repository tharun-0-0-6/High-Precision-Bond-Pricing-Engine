package com.bondiq.service;

import com.bondiq.calculation.pricing.BondPricingRequest;
import com.bondiq.entity.Bond;
import com.bondiq.entity.BondTerms;

import java.time.LocalDate;

record ValuationPreparation(
        BondTerms terms,
        Bond bond,
        LocalDate valuationDate,
        Long marketObservationId,
        BondPricingRequest pricingRequest) {
}
