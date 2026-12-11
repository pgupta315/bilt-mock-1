package com.mock.rewards.service;

import com.mock.rewards.model.Promotion;
import com.mock.rewards.repository.PromotionRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.NotFoundException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@ApplicationScoped
public class PromotionService {
    @Inject DataSource dataSource;
    @Inject PromotionRepository repository;

    public record Change(String category, Integer multiplier, OffsetDateTime startsAt,
                         boolean hasEnd, OffsetDateTime endsAt, boolean endNow) {}

    public List<Promotion> list(String category) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            return repository.list(connection, category);
        }
    }

    public Promotion get(long id) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            return requirePromotion(repository.find(connection, id, false));
        }
    }

    public Promotion create(Change change) throws SQLException {
        if (change.category() == null || change.multiplier() == null || change.endNow()) {
            throw new BadRequestException("Provide a category and multiplier. Omit startsAt to start immediately.");
        }
        return write(connection -> {
            repository.lockCategory(connection, change.category());
            var now = OffsetDateTime.now(ZoneOffset.UTC);
            var start = change.startsAt() == null ? now : change.startsAt();
            validateStart(start, now);
            var promotion = new Promotion(0, change.category(), change.multiplier(), start, change.endsAt());
            validateWindow(connection, promotion);
            long id = repository.insert(connection, promotion);
            return new Promotion(id, promotion.category(), promotion.multiplier(), start, promotion.endsAt());
        });
    }

    public Promotion update(long id, Change change) throws SQLException {
        return write(connection -> {
            Promotion current = requirePromotion(repository.find(connection, id, true));
            String category = change.category() == null ? current.category() : change.category();
            lockCategories(connection, current.category(), category);
            var now = OffsetDateTime.now(ZoneOffset.UTC);
            Promotion updated;
            if (current.startsAt().isAfter(now)) {
                if (change.endNow()) throw new BadRequestException("endNow requires an active promotion");
                var start = change.startsAt() == null ? current.startsAt() : change.startsAt();
                validateStart(start, now);
                updated = new Promotion(id, category,
                        change.multiplier() == null ? current.multiplier() : change.multiplier(),
                        start, change.hasEnd() ? change.endsAt() : current.endsAt());
            } else {
                updated = shorten(current, change, now);
            }
            validateWindow(connection, updated);
            repository.update(connection, updated);
            return updated;
        });
    }

    public void delete(long id) throws SQLException {
        write(connection -> {
            Promotion current = requirePromotion(repository.find(connection, id, true));
            repository.lockCategory(connection, current.category());
            if (!current.startsAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
                throw conflict("Only future promotions can be deleted");
            }
            repository.delete(connection, id);
            return null;
        });
    }

    private static Promotion shorten(Promotion current, Change change, OffsetDateTime now) {
        if (current.endsAt() != null && !current.endsAt().isAfter(now)) {
            throw conflict("Expired promotions are read-only");
        }
        if (change.category() != null || change.multiplier() != null || change.startsAt() != null) {
            throw conflict("An active promotion can only be shortened");
        }
        var end = change.endNow() ? now : change.endsAt();
        if (end == null || end.isBefore(now) || (current.endsAt() != null && !end.isBefore(current.endsAt()))) {
            throw conflict("An active promotion must end earlier, at or after the current time");
        }
        return new Promotion(current.id(), current.category(), current.multiplier(), current.startsAt(), end);
    }

    private void lockCategories(Connection connection, String current, String target) throws SQLException {
        if (current.equals(target)) {
            repository.lockCategory(connection, current);
        } else if (current.compareTo(target) < 0) {
            repository.lockCategory(connection, current);
            repository.lockCategory(connection, target);
        } else {
            repository.lockCategory(connection, target);
            repository.lockCategory(connection, current);
        }
    }

    private static void validateStart(OffsetDateTime start, OffsetDateTime now) {
        if (start.isBefore(now)) throw new BadRequestException("startsAt cannot be in the past");
    }

    private void validateWindow(Connection connection, Promotion promotion) throws SQLException {
        if (promotion.endsAt() != null && !promotion.endsAt().isAfter(promotion.startsAt())) {
            throw new BadRequestException("endsAt must be after startsAt");
        }
        if (repository.overlaps(connection, promotion)) {
            throw conflict("The promotion overlaps another promotion for this category");
        }
    }

    private static Promotion requirePromotion(Promotion promotion) {
        if (promotion == null) throw new NotFoundException("Promotion not found");
        return promotion;
    }

    private static ClientErrorException conflict(String message) {
        return new ClientErrorException(message, 409);
    }

    private <T> T write(PromotionWrite<T> operation) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = operation.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    @FunctionalInterface
    private interface PromotionWrite<T> {
        T run(Connection connection) throws SQLException;
    }
}
