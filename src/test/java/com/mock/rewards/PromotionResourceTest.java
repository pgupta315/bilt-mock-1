package com.mock.rewards;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class PromotionResourceTest {
    private static final String PATH = "/rewards/promotions";
    private static final String START = "2099-06-01T00:00:00Z";
    private static final String END = "2099-07-01T00:00:00Z";

    @Test
    void enforcesReaderAndAdminRoles() {
        given().get(PATH).then().statusCode(401);
        given().auth().preemptive().basic("promo-admin", "wrong").get(PATH).then().statusCode(401);
        reader().get(PATH).then().statusCode(200);
        given().contentType("application/json").body(window("AUTH", START, END))
                .post(PATH).then().statusCode(401);
        reader().body(window("AUTH", START, END)).post(PATH).then().statusCode(403);
        reader().body(Map.of("multiplier", 5)).patch(PATH + "/1").then().statusCode(403);
        reader().delete(PATH + "/1").then().statusCode(403);
    }

    @Test
    void createsReadsEditsAndDeletesFuturePromotions() {
        var response = admin().body(window("  books ", "2099-06-01T01:00:00+01:00", END))
                .post(PATH).then().statusCode(201)
                .body("category", is("BOOKS")).body("startsAt", is(START)).extract();
        int id = response.path("id");
        assertEquals(PATH + "/" + id, java.net.URI.create(response.header("Location")).getPath());
        reader().get(PATH + "/" + id).then().statusCode(200).body("multiplier", is(4));
        reader().queryParam("category", "books").get(PATH).then().statusCode(200)
                .body("id", hasItem(id));
        admin().body(Map.of("category", "ART", "multiplier", 7)).patch(PATH + "/" + id)
                .then().statusCode(200).body("category", is("ART")).body("multiplier", is(7));
        admin().delete(PATH + "/" + id).then().statusCode(204);
        reader().get(PATH + "/" + id).then().statusCode(404);
    }

    @Test
    void rejectsInvalidWindowsAndOverlapsButAllowsAdjacentWindows() {
        admin().body(window("WINDOWS", START, START)).post(PATH).then().statusCode(400);
        admin().body(window("WINDOWS", "2099-06-01T00:00:00", END)).post(PATH).then().statusCode(400);
        admin().body(Map.of("category", "WINDOWS", "multiplier", 0)).post(PATH).then().statusCode(400);
        admin().body(window("WINDOWS", START, END)).post(PATH).then().statusCode(201);
        admin().body(window("WINDOWS", "2099-06-15T00:00:00Z", END)).post(PATH).then().statusCode(409);
        int successor = admin().body(Map.of("category", "WINDOWS", "multiplier", 5, "startsAt", END))
                .post(PATH).then().statusCode(201).extract().path("id");
        admin().body(Map.of("startsAt", START)).patch(PATH + "/" + successor).then().statusCode(409);
        admin().body(Map.of("category", "WINDOWS", "multiplier", 6, "startsAt", "2099-08-01T00:00:00Z"))
                .post(PATH).then().statusCode(409);
    }

    @Test
    void onlyShortensActivePromotionsAndKeepsExpiredHistory() {
        int id = admin().body(Map.of("category", "ACTIVE", "multiplier", 5, "endsAt", END))
                .post(PATH).then().statusCode(201).extract().path("id");
        String path = PATH + "/" + id;
        admin().delete(path).then().statusCode(409);
        admin().body(Map.of("multiplier", 9)).patch(path).then().statusCode(409);
        admin().body(Map.of("endsAt", "2099-08-01T00:00:00Z")).patch(path).then().statusCode(409);
        admin().body(Map.of("endsAt", START)).patch(path).then().statusCode(200).body("endsAt", is(START));
        admin().body(Map.of("endNow", true)).patch(path).then().statusCode(200).body("multiplier", is(5));
        admin().body(Map.of("endNow", true)).patch(path).then().statusCode(409);
        admin().delete(path).then().statusCode(409);
        reader().get(path).then().statusCode(200).body("multiplier", is(5));
        admin().body(Map.of("category", "ACTIVE", "multiplier", 6)).post(PATH).then().statusCode(201);
    }

    @Test
    void concurrentCreatesCannotBothReserveTheSameWindow() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        java.util.concurrent.Callable<Integer> create = () -> {
            var request = admin().body(window("CONCURRENT", START, END));
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Requests were not released");
            return request.post(PATH).statusCode();
        };
        try {
            var first = pool.submit(create);
            var second = pool.submit(create);
            if (!ready.await(10, TimeUnit.SECONDS)) throw new AssertionError("Requests were not ready");
            start.countDown();
            assertEquals(java.util.List.of(201, 409),
                    java.util.stream.Stream.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS))
                            .sorted().toList());
        } finally {
            pool.shutdownNow();
        }
    }

    private static Map<String, Object> window(String category, String start, String end) {
        return Map.of("category", category, "multiplier", 4, "startsAt", start, "endsAt", end);
    }

    private static RequestSpecification admin() {
        return given().auth().preemptive().basic("promo-admin", "local-admin").contentType("application/json");
    }

    private static RequestSpecification reader() {
        return given().auth().preemptive().basic("promo-reader", "local-reader").contentType("application/json");
    }
}
