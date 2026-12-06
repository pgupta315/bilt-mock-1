package com.mock.rewards;

import com.mock.rewards.service.RewardCalculator;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class RewardCalculatorTest {
    private final RewardCalculator calculator = new RewardCalculator();

    @Test void diningEarnsTriplePoints() {
        assertEquals(59L, calculator.points(new BigDecimal("19.99"), "DINING"));
    }

    @Test void travelEarnsDoublePoints() {
        assertEquals(21L, calculator.points(new BigDecimal("10.75"), "TRAVEL"));
    }

    @Test void missingCategoryEarnsBasePoints() {
        assertEquals(8L, calculator.points(new BigDecimal("8.25"), null));
        assertEquals(8L, calculator.points(new BigDecimal("8.25"), "OTHER"));
    }
}
