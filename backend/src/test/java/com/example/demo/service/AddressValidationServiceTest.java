package com.example.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void checkAddressRejectsAddressOutsideSanJose() {
        AddressRequest newYork = new AddressRequest("350 5th Ave", "New York", "NY", "10118");

        ApiException exception = assertThrows(
            ApiException.class,
            () -> addressValidationService.checkAddress(newYork)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals(AddressValidationService.OUTSIDE_DELIVERY_AREA_MESSAGE, exception.getMessage());
    }

    @Test
    void checkAddressRejectsSanJoseZipWithAnotherCityOrState() {
        for (AddressRequest mismatched : new AddressRequest[] {
            new AddressRequest("350 5th Ave", "New York", "CA", "95112"),
            new AddressRequest("350 5th Ave", "San Jose", "NY", "95112"),
            new AddressRequest("350 5th Ave", "New York", "NY", "95112"),
        }) {
            ApiException exception = assertThrows(
                ApiException.class,
                () -> addressValidationService.checkAddress(mismatched)
            );
            assertEquals(AddressValidationService.OUTSIDE_DELIVERY_AREA_MESSAGE, exception.getMessage());
        }
    }

    @Test
    void deliveryAreaAcceptsOnlySanJoseZipCodes() {
        for (String zip : new String[] {"95110", "95112", "95126", "95139", "95148", "95192", "95196", "95112-1234"}) {
            assertTrue(AddressValidationService.isSanJoseZip(zip), zip);
        }
        for (String zip : new String[] {"10118", "95014", "95050", "95111x", "95137", "95115", "", null}) {
            assertFalse(AddressValidationService.isSanJoseZip(zip), String.valueOf(zip));
        }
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
