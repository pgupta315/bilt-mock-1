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
