package com.mock.rewards;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;

@QuarkusTest
class TransactionImportTest {
    @Inject DataSource ds;
    @BeforeEach void reset() throws Exception { DatabaseTestSupport.reset(ds); }

    private final String header = "transaction_id,user_id,amount,merchant_id\n";

    @Test void importsAllPurchasesAndReturnsCorrectTotals() {
        String csv = header + "T101,U100,19.99,M10\nT102,U100,30.00,M20\n"
                + "T103,U100,10.75,M99\nT104,U200,8.25,M30\nT105,U200,12.50,\n";
        given().contentType("text/plain").body(csv)
                .when().post("/rewards/import")
                .then().statusCode(200).body("imported", is(5)).body("rewarded", is(5));
        given().when().get("/rewards/users/U100").then().statusCode(200).body("points", is(129));
        given().when().get("/rewards/users/U200").then().statusCode(200).body("points", is(20));
    }

    @Test void rejectsMalformedImportWithoutWritingRewards() {
        given().contentType("text/plain").body(header + "T1,U1,10.00,M10\nT2,U1,invalid,M20")
                .when().post("/rewards/import").then().statusCode(400);
        given().when().get("/rewards/users/U1").then().statusCode(200).body("points", is(0));
    }

    @Test void unknownUserHasZeroPoints() {
        given().when().get("/rewards/users/nobody").then().statusCode(200).body("points", is(0));
    }

    @Test void importsUsingUpdatedBaseRates() throws Exception {
        try (var connection = ds.getConnection(); var statement = connection.createStatement()) {
            try {
                statement.executeUpdate("UPDATE reward_base_rates SET multiplier = 5 WHERE category = 'DINING'");
                statement.executeUpdate("UPDATE reward_base_rates SET multiplier = 2 WHERE category = 'OTHER'");

                String csv = header + "T1,diner,10.75,M10\nT2,unknown,10.75,M99\nT3,unknown,10.75,\n";
                given().contentType("text/plain").body(csv)
                        .when().post("/rewards/import")
                        .then().statusCode(200).body("rewarded", is(3));
                given().when().get("/rewards/users/diner").then().statusCode(200).body("points", is(53));
                given().when().get("/rewards/users/unknown").then().statusCode(200).body("points", is(42));
            } finally {
                statement.executeUpdate("UPDATE reward_base_rates SET multiplier = 3 WHERE category = 'DINING'");
                statement.executeUpdate("UPDATE reward_base_rates SET multiplier = 1 WHERE category = 'OTHER'");
            }
        }
    }
}
