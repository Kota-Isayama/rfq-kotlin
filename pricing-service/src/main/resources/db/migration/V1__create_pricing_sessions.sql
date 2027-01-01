CREATE TABLE pricing_sessions (
                                  request_id TEXT PRIMARY KEY,
                                  product JSONB NOT NULL,
                                  objective JSONB NOT NULL
);
