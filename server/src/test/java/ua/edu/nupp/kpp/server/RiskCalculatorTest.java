package ua.edu.nupp.kpp.server;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RiskCalculatorTest {

    @Test
    void calculatesWeightedRiskIndex() {
        assertEquals(75.5, RiskCalculator.calculate(80, 60, 90), 0.0001);
    }

    @Test
    void returnsZeroWhenAllFactorsAreZero() {
        assertEquals(0.0, RiskCalculator.calculate(0, 0, 0), 0.0001);
    }

    @Test
    void acceptsMaximumFactorValues() {
        assertEquals(100.0, RiskCalculator.calculate(100, 100, 100), 0.0001);
    }

    @Test
    void rejectsF1BelowZero() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(-1, 50, 50));
    }

    @Test
    void rejectsF1Above100() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(101, 50, 50));
    }

    @Test
    void rejectsF2BelowZero() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(50, -1, 50));
    }

    @Test
    void rejectsF2Above100() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(50, 101, 50));
    }

    @Test
    void rejectsF3BelowZero() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(50, 50, -1));
    }

    @Test
    void rejectsF3Above100() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(50, 50, 101));
    }

    @Test
    void rejectsNaN() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(Double.NaN, 50, 50));
    }

    @Test
    void rejectsInfinity() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskCalculator.calculate(50, Double.POSITIVE_INFINITY, 50));
    }
}