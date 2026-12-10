package com.mock.rewards;

import com.mock.rewards.model.Transaction;
import com.mock.rewards.repository.RewardRepository;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class RewardRepositoryTest {
    @Inject RewardRepository repository;
    @Inject DataSource ds;

    @BeforeEach void reset() throws Exception { DatabaseTestSupport.reset(ds); }

    @Test void includesTransactionsWithoutMerchantMetadata() throws Exception {
        try (var c = ds.getConnection()) {
            repository.insertTransaction(c, new Transaction("T1", "U1", new BigDecimal("1.00"), "M10"));
            repository.insertTransaction(c, new Transaction("T2", "U1", new BigDecimal("2.00"), "M99"));
            repository.insertTransaction(c, new Transaction("T3", "U1", new BigDecimal("3.00"), null));
            var rows = repository.findPendingTransactions(c);
            assertEquals(3, rows.size());
            assertEquals("DINING", rows.get(0).category());
            assertNull(rows.get(1).category());
            assertNull(rows.get(2).category());
        }
    }

    @Test void excludesTransactionsThatAlreadyEarnedRewards() throws Exception {
        try (var c = ds.getConnection()) {
            var t = new Transaction("T1", "U1", new BigDecimal("1.00"), "M10");
            repository.insertTransaction(c, t);
            repository.insertReward(c, t, 3);
            assertTrue(repository.findPendingTransactions(c).isEmpty());
        }
    }
}
