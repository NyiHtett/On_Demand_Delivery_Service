package com.example.demo.service;

import java.util.List;
import java.util.Optional;

import com.example.demo.dao.UserDao;
import com.example.demo.dto.AccountResponse;
import com.example.demo.dto.AddressRequest;
import com.example.demo.dto.AddressValidationResponse;
import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.SignUpRequest;
import com.example.demo.dto.UserResponse;
import com.example.demo.dto.LoginRequest;
import com.example.demo.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.example.demo.dto.AccountRequest;

@Service
public class UserService {
    private static final String NAME_PATTERN =
        "^[a-zA-Z]([a-zA-Z\\s'-]{0,148}[a-zA-Z])?$";
    private static final String EMAIL_PATTERN =
        "^(?=.{1,150}$)(?=.{1,64}@)[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*@(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}$";
    private static final String PASSWORD_PATTERN =
        "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d]).{8,72}$";
    private static final String PHONE_PATTERN = "^\\+?[0-9\\s().-]+$";
        
    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final AddressValidationService addressValidationService;

    public UserService(UserDao userDao, AddressValidationService addressValidationService) {
        this.userDao = userDao;
        this.addressValidationService = addressValidationService;
    }

    public List<UserResponse> getAllUsers() {
        return userDao.getAllUsers();
    }

    @Transactional 
    public Optional<AccountResponse> getCurrentAccount(Long user_id) {
        return userDao.getCurrentAccountByUserId(user_id);
    }

    @Transactional
    public AuthResponse loginUser(LoginRequest request) {
        if (request == null ||
            request.email() == null ||
            request.password() == null ||
            request.email().isBlank() ||
            request.password().isBlank()) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "Email and password are required."
            );
        }

        String email = request.email().trim().toLowerCase();
        String storedHash = userDao.getPasswordHashByEmail(email);

        if (storedHash == null ||
            !passwordEncoder.matches(request.password(), storedHash)) {
            throw new ApiException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."
            );
        }

        UserResponse user = userDao.getUserByEmail(email);
        String apiToken = userDao.createSession(user.id());
        return new AuthResponse(apiToken, user);
    }

    @Transactional
    public AuthResponse signUpUser(SignUpRequest request) {
        if (request == null) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "Name, email, and password are required."
            );
        }

        if (request.name() == null || request.name().isBlank() || !request.name().matches(NAME_PATTERN)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name is required. 1-150 chars required.");
        }

        if (request.email() == null ||
            !request.email().matches(
                EMAIL_PATTERN
            )) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email is not valid.");
        }

        if (request.password() == null || request.password().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is required.");
        }
        if (!request.password().matches(PASSWORD_PATTERN)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Bad Password, include 1 special char, 1 uppercase letter, 1 lowercase letter, 1 number, and 8-72 total characters.");
        }
        String email = request.email().trim().toLowerCase();
        String hashedPassword = hashPassword(request.password());

        if (userDao.getUserByEmail(email) != null) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "A user with that email already exists."
            );
        }

        UserResponse user = userDao.signUpUser(
            request.name().trim(),
            email,
            hashedPassword
        );

        String apiToken = userDao.createSession(user.id());
        return new AuthResponse(apiToken, user);
    }

    public AccountResponse updateCurrentAccount(Long user_id, AccountRequest accountRequest) {
        if (accountRequest == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Name and email are required."
            );
        }

        if (accountRequest.name() == null || accountRequest.name().isBlank() || !accountRequest.name().trim().matches(NAME_PATTERN)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name is required. 1-150 chars required.");
        }

        if (accountRequest.email() == null ||
                !accountRequest.email().trim().matches(
                        EMAIL_PATTERN
                )) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email is not valid.");
        }

        String name = accountRequest.name().trim();
        String email = accountRequest.email().trim();
        String phone = accountRequest.phone() == null ? "" : accountRequest.phone().trim();

        String address = null;
        AddressRequest requestedAddress = accountRequest.address();
        if (requestedAddress != null && hasAddressContent(requestedAddress)) {
            address = addressValidationService.checkAddress(requestedAddress).toString();
        }


        if (!phone.isEmpty() && (!phone.matches(PHONE_PATTERN) || phone.length() > 20
                || phone.replaceAll("\\D", "").length() < 10 || phone.replaceAll("\\D", "").length() > 15)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid phone number (10-15 digits).");
        }
        userDao.updateAccount(user_id, name, email, phone, address);
        return userDao.getCurrentAccountByUserId(user_id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    public void logoutUser(String apiToken) {
        userDao.deleteSession(apiToken);
    }

    public String hashPassword(String password) {
        return passwordEncoder.encode(password);
    }

    private static boolean hasAddressContent(AddressRequest address) {
        return hasText(address.street()) || hasText(address.city())
            || hasText(address.state()) || hasText(address.zip());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

}
