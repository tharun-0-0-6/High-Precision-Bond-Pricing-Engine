package com.bondiq.controller;

import com.bondiq.dto.BondRequest;
import com.bondiq.dto.BondResponse;
import com.bondiq.service.BondApiService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/bonds")
public class BondController {

    private final BondApiService bondApiService;

    public BondController(BondApiService bondApiService) {
        this.bondApiService = bondApiService;
    }

    @GetMapping
    public List<BondResponse> findAll() {
        return bondApiService.findAll();
    }

    @GetMapping("/{id}")
    public BondResponse findById(@PathVariable String id) {
        return bondApiService.findById(id);
    }

    @PostMapping
    public ResponseEntity<BondResponse> create(@Valid @RequestBody BondRequest request) {
        BondResponse created = bondApiService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public BondResponse update(@PathVariable String id, @Valid @RequestBody BondRequest request) {
        return bondApiService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        bondApiService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
