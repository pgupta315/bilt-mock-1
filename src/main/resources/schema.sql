CREATE TABLE IF NOT EXISTS merchants (
    merchant_id VARCHAR(40) PRIMARY KEY,
    category VARCHAR(40) NOT NULL
);
CREATE TABLE IF NOT EXISTS transactions (
    transaction_id VARCHAR(40) PRIMARY KEY,
    user_id VARCHAR(40) NOT NULL,
    amount DECIMAL(14,2) NOT NULL,
    merchant_id VARCHAR(40)
);
CREATE TABLE IF NOT EXISTS rewards (
    transaction_id VARCHAR(40) PRIMARY KEY REFERENCES transactions(transaction_id),
    user_id VARCHAR(40) NOT NULL,
    points BIGINT NOT NULL
);
MERGE INTO merchants (merchant_id, category) KEY(merchant_id) VALUES ('M10','DINING');
MERGE INTO merchants (merchant_id, category) KEY(merchant_id) VALUES ('M20','TRAVEL');
MERGE INTO merchants (merchant_id, category) KEY(merchant_id) VALUES ('M30','OTHER');

CREATE TABLE IF NOT EXISTS reward_base_rates (
    category VARCHAR(40) PRIMARY KEY,
    multiplier INTEGER NOT NULL CHECK (multiplier > 0)
);
INSERT INTO reward_base_rates (category, multiplier)
SELECT seed.category, seed.multiplier
FROM (VALUES ('DINING', 3), ('TRAVEL', 2), ('OTHER', 1)) seed(category, multiplier)
WHERE NOT EXISTS (
    SELECT 1 FROM reward_base_rates rates WHERE rates.category = seed.category
);

CREATE TABLE IF NOT EXISTS reward_promotion_categories (
    category VARCHAR(40) PRIMARY KEY
);
CREATE TABLE IF NOT EXISTS reward_promotions (
    promotion_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category VARCHAR(40) NOT NULL REFERENCES reward_promotion_categories(category),
    multiplier INTEGER NOT NULL CHECK (multiplier > 0),
    starts_at TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP(9) WITH TIME ZONE,
    CHECK (ends_at IS NULL OR ends_at > starts_at)
);
CREATE INDEX IF NOT EXISTS reward_promotions_category_start
    ON reward_promotions (category, starts_at);
