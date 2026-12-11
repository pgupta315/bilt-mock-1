package com.mock.rewards.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.math.BigDecimal;
import java.math.RoundingMode;

@ApplicationScoped
public class RewardCalculator {
    public long points(BigDecimal amount, String category) {
        int multiplier = switch (category == null ? "UNKNOWN" : category) {
            case "DINING" -> 3;
            case "TRAVEL" -> 2;
            default -> 1;
        };
        return points(amount, multiplier);
    }

    public long points(BigDecimal amount, int multiplier) {
        return amount.multiply(BigDecimal.valueOf(multiplier))
                .setScale(0, RoundingMode.DOWN).longValueExact();
    }
}
