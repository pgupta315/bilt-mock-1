package com.mock.rewards.model;

import java.math.BigDecimal;

public record Transaction(String transactionId, String userId, BigDecimal amount, String merchantId) {}
