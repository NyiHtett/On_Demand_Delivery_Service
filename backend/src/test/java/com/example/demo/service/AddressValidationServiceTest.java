package com.example.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.demo.dto.AddressRequest;
import com.example.demo.dto.GeoCodioResponse.AddressComponents;
import com.example.demo.dto.GeoCodioResponse.GeoCodioResult;
import com.example.demo.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class AddressValidationServiceTest {
    private final AddressValidationService addressValidationService =
        new AddressValidationService("");

    @Test
    void checkAddressRejectsIncompleteAddressWithoutProviderKey() {
        AddressRequest incomplete = new AddressRequest("123 Main St", "", "CA", "95112");

        ApiException exception = assertThrows(
            ApiException.class,
            () -> addressValidationService.checkAddress(incomplete)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void checkAddressNormalizesAddressWithoutProviderKey() {
        AddressRequest address = new AddressRequest(" 123 Main St ", " San Jose ", "ca", "95112");

        var response = addressValidationService.checkAddress(address);

        assertTrue(response.valid());
        assertEquals("Address saved without provider verification.", response.message());
        assertEquals("123 Main St", response.street());
        assertEquals("San Jose", response.city());
        assertEquals("CA", response.state());
        assertEquals("95112", response.zip());
    }

    @Test
    void correctedAddressUsesTheProvidersFullInterpolatedStreet() {
        GeoCodioResult match = new GeoCodioResult(
            0.9,
            "range_interpolation",
            "777 The Alameda, San Jose, CA 95126",
            new AddressComponents("777", "The", null, null, "San Jose", "CA", "95126")
        );

        var response = AddressValidationService.correctedAddress(match);

        assertTrue(response.valid());
        assertEquals("777 The Alameda", response.street());
        assertEquals("777 The Alameda, San Jose, CA, 95126", response.toString());
    }
}
