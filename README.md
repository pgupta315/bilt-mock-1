# Backend Engineering Exercise — Mock 1

Original practice material inspired by public candidate descriptions, not an official Bilt assessment. Java 17+, Quarkus, Maven, H2, JDBC and JUnit 5. No external database or Docker is required locally.

## Setup (15 minutes, before opening the exercise)

1. Install Java 17 or 21 and Maven 3.9+ (or use a private GitHub repository with the included devcontainer in Codespaces). Confirm `java -version` and `mvn -version`.
2. In the project root run `mvn -q -DskipTests test-compile` to download dependencies and compile without running tests. The first run requires access to Maven Central.
3. Optionally run `mvn quarkus:dev` and use `GET /rewards/users/demo` to confirm the application responds. Stop the dev server before the timed exercise.
4. Set up Claude Code separately for Part 2; disable agentic tools and AI inline completions in Part 1. Start a fresh git repository/commit if you want to inspect your final diff.

Do not open `PART1.md` or inspect the code/tests until the 30-minute timer starts. Part 2 is delivered separately. No solution is included.

## Handy commands

```sh
mvn test
mvn -Dtest=CsvParserTest test
mvn -Dtest=RewardCalculatorTest test
mvn -Dtest=RewardRepositoryTest test
mvn -Dtest=TransactionImportTest test
mvn quarkus:dev
```

When running the dev server, you can import the sample file and query rewards:

```sh
curl -s -X POST http://localhost:8080/rewards/import \
  -H 'Content-Type: text/plain' --data-binary @data/transactions.csv
curl -s http://localhost:8080/rewards/users/U100
```

The in-memory database resets when the JVM stops. Tests reset their own tables. No secrets or real financial data are included.

## Manage promotion schedules

In Quarkus dev mode, use HTTP Basic authentication with `promo-admin:local-admin` to manage
promotions and `promo-reader:local-reader` for read-only access. These demonstration accounts
are enabled only in the dev and test profiles. They are unsuitable for production use.

For example, start a dining promotion immediately with a scheduled end:

```sh
curl -i -u promo-admin:local-admin -X POST http://localhost:8080/rewards/promotions \
  -H 'Content-Type: application/json' \
  -d '{"category":"DINING","multiplier":5,"endsAt":"2099-07-01T00:00:00Z"}'
```

- List with `GET /rewards/promotions`, optionally filtered by `?category=DINING`.
  Read a single rule with `GET /rewards/promotions/{id}`.
- Supply `startsAt` to schedule a future start. Omit `endsAt` for an open-ended rule.
  Use ISO-8601 timestamps with UTC offsets. Windows include their start and exclude their end.
  Requests that would overlap another promotion for the same category return HTTP 409.
- Use `PATCH /rewards/promotions/{id}` to edit a scheduled rule. Send `"endsAt": null`
  to clear its end. For an active rule, supply an earlier end or send `{"endNow":true}`.
  Started rules remain in history. Use `DELETE /rewards/promotions/{id}` for future rules.
