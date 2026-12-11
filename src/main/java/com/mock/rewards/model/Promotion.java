package com.mock.rewards.model;

import java.time.OffsetDateTime;

public record Promotion(long id, String category, int multiplier,
                        OffsetDateTime startsAt, OffsetDateTime endsAt) {}
