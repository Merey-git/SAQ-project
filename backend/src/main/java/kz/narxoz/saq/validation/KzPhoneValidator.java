package kz.narxoz.saq.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Проверка для {@link KzPhone}. Та же логика повторена на фронтенде (src/utils/validation.js). */
public class KzPhoneValidator implements ConstraintValidator<KzPhone, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return isValidPhone(value);
    }

    public static boolean isValidPhone(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        if (!value.matches("[0-9+()\\-\\s]{10,20}")) {
            return false;
        }
        String digits = value.replaceAll("\\D", "");
        if (digits.length() == 11 && (digits.startsWith("7") || digits.startsWith("8"))) {
            digits = digits.substring(1);
        }
        return digits.length() == 10 && digits.startsWith("7");
    }
}
