package kz.narxoz.saq.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class KzPhoneValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"+7 701 123 45 67", "87011234567", "7011234567", "+7 (777) 000-11-22", ""})
    void acceptsKazakhNumbersAndEmpty(String phone) {
        assertThat(KzPhoneValidator.isValidPhone(phone)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "+1 202 555 0101", "8 495 123 45 67", "abc7011234567", "+7 701 123 45 67 89"})
    void rejectsOtherFormats(String phone) {
        assertThat(KzPhoneValidator.isValidPhone(phone)).isFalse();
    }
}
