package com.mock.rewards;

import com.mock.rewards.service.CsvParser;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class CsvParserTest {
    private final CsvParser parser = new CsvParser();
    private final String header = "transaction_id,user_id,amount,merchant_id\n";

    @Test void parsesPurchaseAndOptionalMerchant() {
        var rows = parser.parse(header + "T1,U1,12.34,M10\nT2,U2,3.50,");
        assertEquals(2, rows.size());
        assertEquals(new BigDecimal("12.34"), rows.get(0).amount());
        assertEquals("M10", rows.get(0).merchantId());
        assertNull(rows.get(1).merchantId());
    }

    @Test void ignoresBlankLines() {
        var rows = parser.parse(header + "T1,U1,12.34,M10\n\n  \nT2,U2,3.50,M20\n");
        assertEquals(2, rows.size());
        assertEquals("T2", rows.get(1).transactionId());
    }

    @Test void rejectsMalformedRows() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(header + "T1,U1,12.34"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(header + "T1,U1,-1.00,M10"));
    }
}
