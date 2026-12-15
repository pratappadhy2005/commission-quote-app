package com.example.commissionquote.vendor.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CommissionCalculatorTest {

    private final CommissionCalculator calculator = new CommissionCalculator();

    @ParameterizedTest(name = "{0} over {1} months, {2} -> rate {3}, total {4}")
    @CsvSource({
            // amount,  term, band,   rate,   total
            "250000,     360, MEDIUM, 0.0085, 2125.00",   // contract example (long-term loading applies)
            "100000,      60, LOW,    0.0050, 500.00",
            "100000,     120, LOW,    0.0050, 500.00",    // boundary: exactly 120 months -> no loading
            "100000,     121, LOW,    0.0060, 600.00",    // boundary: 121 months -> loading applies
            "1000,         1, HIGH,   0.0100, 10.00",     // smallest allowed loan
            "10000000,   480, HIGH,   0.0110, 110000.00", // largest allowed loan and term
            "1234.56,     12, MEDIUM, 0.0075, 9.26",      // 9.2592 rounds to 9.26
    })
    void calculatesRateAndTotal(String amount, int term, RiskBand band, String rate, String total) {
        Commission commission = calculator.calculate(new BigDecimal(amount), term, band);

        assertThat(commission.rate()).isEqualByComparingTo(rate);
        assertThat(commission.total()).isEqualTo(new BigDecimal(total));
    }

    @ParameterizedTest(name = "{0} at 0.50% = {1} (HALF_EVEN)")
    @CsvSource({
            "1001, 5.00", // 5.005 -> 5.00: the digit before the 5 is even, so round down (HALF_UP would give 5.01)
            "1003, 5.02", // 5.015 -> 5.02: the digit before the 5 is odd, so round up
    })
    void roundsHalfEven(String amount, String expectedTotal) {
        Commission commission = calculator.calculate(new BigDecimal(amount), 12, RiskBand.LOW);

        assertThat(commission.total()).isEqualTo(new BigDecimal(expectedTotal));
    }

    @Test
    void totalAlwaysHasTwoDecimalPlaces() {
        Commission commission = calculator.calculate(new BigDecimal("200000"), 12, RiskBand.HIGH);

        assertThat(commission.total().scale()).isEqualTo(2);
        assertThat(commission.total()).isEqualTo(new BigDecimal("2000.00"));
    }

    @Test
    void rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> calculator.calculate(BigDecimal.ZERO, 12, RiskBand.LOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("-1"), 12, RiskBand.LOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNonPositiveTerm() {
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("1000"), 0, RiskBand.LOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingInputs() {
        assertThatThrownBy(() -> calculator.calculate(null, 12, RiskBand.LOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("1000"), 12, null))
                .isInstanceOf(NullPointerException.class);
    }
}
