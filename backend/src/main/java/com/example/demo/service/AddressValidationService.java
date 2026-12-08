package com.example.demo.service;

import com.example.demo.dto.AddressRequest;
import com.example.demo.dto.AddressValidationResponse;
import com.example.demo.dto.GeoCodioResponse;
import com.example.demo.dto.GeoCodioResponse.AddressComponents;
import com.example.demo.dto.GeoCodioResponse.GeoCodioResult;
import com.example.demo.exception.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Calls Geocodio's Address Validation API before an order is created. */
@Service
public class AddressValidationService {
    // Match types that mean a real building, not just a street, corner, city or state.
    private static final Set<String> EXACT_MATCHES =
        Set.of("rooftop", "point", "range_interpolation", "nearest_rooftop_match");

    private final String apiKey;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public AddressValidationService(@Value("${geocodio.api.key}") String apiKey) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    private AddressValidationResponse isValid(AddressRequest addressRequest) {
        if (apiKey.isBlank()) {
            return new AddressValidationResponse(true, "Address saved without provider verification.", addressRequest.street(), addressRequest.city(),
                addressRequest.state(), addressRequest.zip());
        }

        try {
            String url = UriComponentsBuilder.fromUriString("https://api.geocod.io/v2.1/geocode")
                .queryParam("street", addressRequest.street())
                .queryParam("city", addressRequest.city())
                .queryParam("state", addressRequest.state())
                .queryParam("postal_code", addressRequest.zip())
                .queryParam("api_key", apiKey)
                .toUriString();

            HttpRequest request = HttpRequest.newBuilder(
                    URI.create(url))
                .header("Accept", "application/json")
                .GET()
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            GeoCodioResponse geoResponse = objectMapper.readValue(response.body(), GeoCodioResponse.class);
                        
            if (geoResponse.results() == null || geoResponse.results().isEmpty()) {
                return new AddressValidationResponse(false, "Could not verify exact street address, no address available.", null, null, null, null);
            }

            GeoCodioResult bestMatch = geoResponse.results().get(0);
            return correctedAddress(bestMatch);
        } catch (Exception exception) {
            throw new IllegalStateException("Geocodio address validation failed", exception);
        }
    }

    static AddressValidationResponse correctedAddress(GeoCodioResult match) {
        AddressComponents components = match.addressComponents();
        if (match.accuracy() < 0.8
                || !EXACT_MATCHES.contains(match.accuracyType())
                || components == null
                || !hasText(match.formattedAddress())
                || !hasText(components.number())
                || !hasText(components.city())
                || !hasText(components.state())
                || !hasText(components.zip())) {
            return new AddressValidationResponse(false, "Could not verify exact street address.", null, null, null, null);
        }

        String formattedAddress = match.formattedAddress().trim();
        String citySeparator = ", " + components.city();
        int cityIndex = formattedAddress.toLowerCase(Locale.ROOT)
            .lastIndexOf(citySeparator.toLowerCase(Locale.ROOT));
        if (cityIndex <= 0) {
            return new AddressValidationResponse(false, "Could not read the corrected street address.", null, null, null, null);
        }

        String cleanStreet = formattedAddress.substring(0, cityIndex).trim();
        if (!cleanStreet.startsWith(components.number())) {
            return new AddressValidationResponse(false, "Could not read the corrected street address.", null, null, null, null);
        }
        if (hasText(components.unitNumber())
                && !cleanStreet.toLowerCase(Locale.ROOT)
                    .contains(components.unitNumber().toLowerCase(Locale.ROOT))) {
            String unitType = hasText(components.unitType()) ? components.unitType() : "Unit";
            cleanStreet += " " + unitType + (unitType.equals("#") ? "" : " ") + components.unitNumber();
        }

        return new AddressValidationResponse(
            true,
            "Address verified.",
            cleanStreet,
            components.city(),
            components.state(),
            components.zip()
        );
    }

    public AddressValidationResponse checkAddress(AddressRequest address) {
        if (address == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter an address.");
        }

        String street = address.street() == null ? "" : address.street().trim();
        String city = address.city() == null ? "" : address.city().trim();
        String state = address.state() == null ? "" : address.state().trim().toUpperCase();
        String zip = address.zip() == null ? "" : address.zip().trim();
        if (street.isEmpty() || city.isEmpty() || state.isEmpty() || zip.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Enter a complete San Jose street address, city, state, and ZIP code.");
        }
        if (!state.matches("[A-Z]{2}") || !zip.matches("\\d{5}(?:-\\d{4})?")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Enter a valid two-letter state and ZIP code.");
        }
        if (!isInDeliveryArea(city, state, zip)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, OUTSIDE_DELIVERY_AREA_MESSAGE);
        }

        AddressRequest normalizedAddress = new AddressRequest(street, city, state, zip);
        try {
            AddressValidationResponse response = isValid(normalizedAddress);
            if (!response.valid()) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                    "That address could not be verified. Please enter a complete San Jose street address.");
            }
            // The provider may correct the city, state or ZIP, so check the corrected address too.
            if (!isInDeliveryArea(response.city(), response.state(), response.zip())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, OUTSIDE_DELIVERY_AREA_MESSAGE);
            }
            return response;
        } catch (IllegalStateException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                "Address validation is temporarily unavailable. Please try again.");
        }
    }

    /** San Jose ZIP codes, optionally with a ZIP+4 suffix. */
    private static final Pattern SAN_JOSE_ZIP =
        Pattern.compile("^(?:951(?:1[0-36-9]|2\\d|3[0-689]|4[018]|9[0-46]))(?:-\\d{4})?$");
    static final String OUTSIDE_DELIVERY_AREA_MESSAGE =
        "Sorry, we only deliver within San Jose. Please enter a San Jose address.";

    static boolean isSanJoseZip(String zip) {
        return zip != null && SAN_JOSE_ZIP.matcher(zip.trim()).matches();
    }

    /** City, state and ZIP must all agree on San Jose, CA. */
    static boolean isInDeliveryArea(String city, String state, String zip) {
        return city != null && city.trim().equalsIgnoreCase("San Jose")
            && state != null && state.trim().equalsIgnoreCase("CA")
            && isSanJoseZip(zip);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
