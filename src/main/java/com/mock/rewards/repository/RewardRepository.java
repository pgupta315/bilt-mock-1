package com.mock.rewards.repository;

import com.mock.rewards.model.Transaction;
import com.mock.rewards.model.CategorizedTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class RewardRepository {
    @Inject DataSource dataSource;

    public Connection openConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public Map<String, Integer> baseRates(Connection c) throws SQLException {
        Map<String, Integer> rates = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT category, multiplier FROM reward_base_rates");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rates.put(rs.getString("category"), rs.getInt("multiplier"));
            }
        }
        if (!rates.containsKey("OTHER")) {
            throw new SQLException("Missing OTHER base reward rate");
        }
        return rates;
    }

    public void insertTransaction(Connection c, Transaction t) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO transactions (transaction_id, user_id, amount, merchant_id)
                VALUES (?, ?, ?, ?)
                """)) {
            ps.setString(1, t.transactionId());
            ps.setString(2, t.userId());
            ps.setBigDecimal(3, t.amount());
            ps.setString(4, t.merchantId());
            ps.executeUpdate();
        }
    }

    public List<CategorizedTransaction> findPendingTransactions(Connection c) throws SQLException {
        String sql = """
                SELECT t.transaction_id, t.user_id, t.amount, t.merchant_id, m.category
                FROM transactions t
                LEFT JOIN merchants m ON m.merchant_id = t.merchant_id
                WHERE NOT EXISTS (
                    SELECT 1 FROM rewards r WHERE r.transaction_id = t.transaction_id
                )
                ORDER BY t.transaction_id
                """;
        List<CategorizedTransaction> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Transaction t = new Transaction(rs.getString("transaction_id"), rs.getString("user_id"),
                        rs.getBigDecimal("amount"), rs.getString("merchant_id"));
                result.add(new CategorizedTransaction(t, rs.getString("category")));
            }
        }
        return result;
    }

    public void insertReward(Connection c, Transaction t, long points) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO rewards (transaction_id, user_id, points) VALUES (?, ?, ?)
                """)) {
            ps.setString(1, t.transactionId());
            ps.setString(2, t.userId());
            ps.setLong(3, points);
            ps.executeUpdate();
        }
    }

    public long totalPoints(String userId) throws SQLException {
        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(SUM(points), 0) FROM rewards WHERE user_id = ?
                """)) {
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }
}
