package kz.narxoz.saq.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Казахстанский номер телефона: +7XXXXXXXXXX, 8XXXXXXXXXX или 10 цифр, пробелы/скобки/дефисы допускаются.
 * Пустое значение считается корректным (поле необязательное).
 */
@Documented
@Constraint(validatedBy = KzPhoneValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface KzPhone {

    String message() default "Телефон должен быть в формате +7 7XX XXX XX XX";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
