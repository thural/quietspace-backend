-- Idempotency is consumer-scoped: one event may be processed once per consumer.
-- Existing rows are retained under the synthetic 'legacy' consumer so they do
-- not block the new per-consumer markers.

ALTER TABLE processed_events
    ADD COLUMN consumer VARCHAR(100) NOT NULL DEFAULT 'legacy' AFTER event_id;

ALTER TABLE processed_events
    DROP PRIMARY KEY,
    ADD PRIMARY KEY (event_id, consumer);

ALTER TABLE processed_events
    ALTER COLUMN consumer DROP DEFAULT;
