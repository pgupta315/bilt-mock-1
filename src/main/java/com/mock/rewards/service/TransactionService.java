package com.mock.rewards.service;

import com.mock.rewards.model.*;
import com.mock.rewards.repository.RewardRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class TransactionService {
    @Inject CsvParser parser;
    @Inject RewardCalculator calculator;
    @Inject RewardRepository repository;

    public ImportResult importCsv(String csv) throws SQLException {
        List<Transaction> transactions = parser.parse(csv);
        try (Connection c = repository.openConnection()) {
            c.setAutoCommit(false);
            try {
                for (Transaction t : transactions) repository.insertTransaction(c, t);
                List<CategorizedTransaction> pending = repository.findPendingTransactions(c);
                Map<String, Integer> baseRates = repository.baseRates(c);
                int fallbackMultiplier = baseRates.get("OTHER");
                for (CategorizedTransaction item : pending) {
                    int multiplier = baseRates.getOrDefault(item.category(), fallbackMultiplier);
                    long points = calculator.points(item.transaction().amount(), multiplier);
                    repository.insertReward(c, item.transaction(), points);
                }
                c.commit();
                return new ImportResult(transactions.size(), pending.size());
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public UserRewards userRewards(String userId) throws SQLException {
        return new UserRewards(userId, repository.totalPoints(userId));
    }
}
