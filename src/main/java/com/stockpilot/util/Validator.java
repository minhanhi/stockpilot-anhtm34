package com.stockpilot.util;

import com.stockpilot.exception.InvalidInputException;
import java.util.regex.Pattern;

/**
 * Utility class for validating input fields.
 */
public class Validator {

    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z]{3}-\\d{4}$");
    
    // Standard email validation pattern
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,7}$"
    );
    
    // Phone pattern allowing optional + and 7 to 15 digits
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?\\d{7,15}$");

    /**
     * Validates that the provided SKU matches the required regex format ABC-1234.
     *
     * @param sku the SKU to validate
     * @throws InvalidInputException if SKU is null or malformed
     */
    public static void validateSku(String sku) {
        if (sku == null || !SKU_PATTERN.matcher(sku).matches()) {
            throw new InvalidInputException("SKU must match format ABC-1234 (e.g. ABC-1234). Got: " + sku);
        }
    }

    /**
     * Validates that the provided email matches a standard email format.
     *
     * @param email the email to validate
     * @throws InvalidInputException if email is null or malformed
     */
    public static void validateEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidInputException("Email is invalid: " + email);
        }
    }

    /**
     * Validates that the provided phone number is a valid international/national format.
     *
     * @param phone the phone to validate
     * @throws InvalidInputException if phone is null or malformed
     */
    public static void validatePhone(String phone) {
        if (phone == null || !PHONE_PATTERN.matcher(phone).matches()) {
            throw new InvalidInputException("Phone number must contain 7 to 15 digits, optionally prefixed with '+'. Got: " + phone);
        }
    }
}
