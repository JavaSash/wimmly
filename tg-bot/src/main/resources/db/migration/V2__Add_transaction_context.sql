-- last created transaction
CREATE TABLE transaction_context
(
    chat_id     BIGINT PRIMARY KEY REFERENCES chat_context (id) NOT NULL, -- tg chat id
    display_id  BIGINT NOT NULL,                                         -- transaction display_id
    type        VARCHAR(7) NOT NULL,                                     -- INCOME/EXPENSE
    category    VARCHAR(100) NOT NULL,                                   -- INCOME/EXPENSE category
    amount      DECIMAL(19, 2) NOT NULL,
    comment     VARCHAR(50),
    created_at  TIMESTAMP NOT NULL
);