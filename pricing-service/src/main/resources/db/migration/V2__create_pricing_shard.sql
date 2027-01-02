CREATE TABLE pricing_shards (
                                shard_id TEXT PRIMARY KEY
);

CREATE TABLE pricing_shard_members (
                                       request_id TEXT PRIMARY KEY REFERENCES pricing_sessions(request_id),
                                       shard_id TEXT NOT NULL REFERENCES pricing_shards(shard_id)
);

CREATE INDEX idx_pricing_shard_members_shard_id
    ON pricing_shard_members(shard_id);