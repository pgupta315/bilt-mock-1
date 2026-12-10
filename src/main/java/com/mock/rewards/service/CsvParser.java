package com.mock.rewards.service;

import com.mock.rewards.model.Transaction;
import jakarta.enterprise.context.ApplicationScoped;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class CsvParser {
    public List<Transaction> parse(String csv) {
        if (csv == null || csv.isBlank()) {
            throw new IllegalArgumentException("CSV is required");
        }
        String[] lines = csv.split("\\R");
        if (!lines[0].strip().equals("transaction_id,user_id,amount,merchant_id")) {
            throw new IllegalArgumentException("Unexpected CSV header");
        }
        List<Transaction> result = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            // Skip blank rows on csv
            if (lines[i].isBlank()) {
                continue;
            }
            String[] fields = lines[i].split(",", -1);
            if (fields.length != 4) {
                throw new IllegalArgumentException("Invalid CSV row " + (i + 1));
            }
            String id = fields[0].strip();
            String user = fields[1].strip();
            BigDecimal amount = new BigDecimal(fields[2].strip());
            String merchant = fields[3].strip();
            if (id.isEmpty() || user.isEmpty() || amount.signum() < 0 || amount.scale() > 2) {
                throw new IllegalArgumentException("Invalid transaction at row " + (i + 1));
            }
            result.add(new Transaction(id, user, amount, merchant.isEmpty() ? null : merchant));
        }
        return result;
    }
}
