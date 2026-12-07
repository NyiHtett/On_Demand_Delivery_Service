package com.example.demo.controller;

import com.example.demo.dto.AddressRequest;
import com.example.demo.dto.AddressValidationResponse;
import com.example.demo.service.AddressValidationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/address")
@PreAuthorize("isAuthenticated()")
public class AddressController {
    private final AddressValidationService addressValidationService;

    public AddressController(AddressValidationService addressValidationService) {
        this.addressValidationService = addressValidationService;
    }

    @PostMapping("/validate")
    public AddressValidationResponse validateAddress(@RequestBody(required = false) AddressRequest address) {
        return addressValidationService.checkAddress(address);
    }
}
