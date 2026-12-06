# Part 1 — Transaction ingestion and rewards

**Time limit: 30 minutes.** You may use documentation/search, but no agentic coding or copied AI-generated code. The existing test suite is your acceptance criteria. Do not weaken, delete, or change existing tests to make them pass.

## Context

A small backend service imports a bank's settled purchase transactions from CSV, associates each transaction with a merchant category, calculates reward points, and persists the result. A recent change introduced regressions. Restore expected behavior without rewriting the service.

CSV format: `transaction_id,user_id,amount,merchant_id`. The first line is a header. Fields are simple unquoted values, amounts are non-negative decimal USD amounts with at most two decimal places, and IDs contain no commas. Empty lines should be ignored. An empty or unrecognized merchant ID is allowed. Other malformed rows are rejected. Assume transaction IDs are unique within and across imports for Part 1.

Reward rules: dining purchases earn 3 points per dollar, travel earns 2, all other or unknown merchants earn 1. Round down to a whole point **after** multiplying the full decimal amount. Every valid transaction must earn points and be represented in storage, even when merchant metadata is absent. User totals sum persisted points; users with no rewards have a total of zero.

## Your task

Run the tests, investigate the regressions, implement the minimum necessary changes, and rerun the suite. Preserve existing API contracts. You may add tests if helpful but are not required to implement new product features in this round.

At 30 minutes stop editing, even if tests are still failing. Record the test results and move on to Part 2.
