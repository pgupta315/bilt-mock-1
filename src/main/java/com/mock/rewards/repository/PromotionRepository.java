package com.mock.rewards.repository;

import com.mock.rewards.model.Promotion;
import jakarta.enterprise.context.ApplicationScoped;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class PromotionRepository {
    private static final String SELECT = """
            SELECT promotion_id, category, multiplier, starts_at, ends_at
            FROM reward_promotions
            """;

    public List<Promotion> list(Connection connection, String category) throws SQLException {
        String filter = category == null ? "" : " WHERE category = ?";
        try (var statement = connection.prepareStatement(SELECT + filter + " ORDER BY starts_at, promotion_id")) {
            if (category != null) statement.setString(1, category);
            try (var rows = statement.executeQuery()) {
                List<Promotion> promotions = new ArrayList<>();
                while (rows.next()) promotions.add(read(rows));
                return promotions;
            }
        }
    }

    public Promotion find(Connection connection, long id, boolean lock) throws SQLException {
        String sql = SELECT + " WHERE promotion_id = ?" + (lock ? " FOR UPDATE" : "");
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? read(rows) : null;
            }
        }
    }

    public void lockCategory(Connection connection, String category) throws SQLException {
        // H2 holds the row write lock until the enclosing transaction ends.
        try (var statement = connection.prepareStatement("""
                MERGE INTO reward_promotion_categories (category) KEY(category) VALUES (?)
                """)) {
            statement.setString(1, category);
            statement.executeUpdate();
        }
    }

    public boolean overlaps(Connection connection, Promotion promotion) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT 1 FROM reward_promotions
                WHERE category = ? AND promotion_id <> ?
                  AND (ends_at IS NULL OR ends_at > ?)
                  AND (CAST(? AS TIMESTAMP WITH TIME ZONE) IS NULL OR starts_at < ?)
                FETCH FIRST ROW ONLY
                """)) {
            statement.setString(1, promotion.category());
            statement.setLong(2, promotion.id());
            statement.setObject(3, promotion.startsAt());
            setEnd(statement, 4, promotion.endsAt());
            setEnd(statement, 5, promotion.endsAt());
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    public long insert(Connection connection, Promotion promotion) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO reward_promotions (category, multiplier, starts_at, ends_at)
                VALUES (?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, promotion);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Promotion ID was not returned");
                return keys.getLong(1);
            }
        }
    }

    public void update(Connection connection, Promotion promotion) throws SQLException {
        try (var statement = connection.prepareStatement("""
                UPDATE reward_promotions SET category = ?, multiplier = ?, starts_at = ?, ends_at = ?
                WHERE promotion_id = ?
                """)) {
            bind(statement, promotion);
            statement.setLong(5, promotion.id());
            statement.executeUpdate();
        }
    }

    public void delete(Connection connection, long id) throws SQLException {
        try (var statement = connection.prepareStatement("DELETE FROM reward_promotions WHERE promotion_id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    private static Promotion read(ResultSet rows) throws SQLException {
        return new Promotion(rows.getLong("promotion_id"), rows.getString("category"), rows.getInt("multiplier"),
                rows.getObject("starts_at", OffsetDateTime.class), rows.getObject("ends_at", OffsetDateTime.class));
    }

    private static void bind(PreparedStatement statement, Promotion promotion) throws SQLException {
        statement.setString(1, promotion.category());
        statement.setInt(2, promotion.multiplier());
        statement.setObject(3, promotion.startsAt());
        setEnd(statement, 4, promotion.endsAt());
    }

    private static void setEnd(PreparedStatement statement, int index, OffsetDateTime end) throws SQLException {
        statement.setObject(index, end, Types.TIMESTAMP_WITH_TIMEZONE);
    }
}
