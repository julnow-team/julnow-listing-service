-- Why a listing is paused. BILLING comes back by itself when the owner pays, ADMIN never does
ALTER TABLE listings ADD COLUMN pause_reason VARCHAR(10);

-- Until now only an admin could pause a listing
UPDATE listings SET pause_reason = 'ADMIN' WHERE status = 'PAUSED';

ALTER TABLE listings
    ADD CONSTRAINT chk_listings_pause_reason CHECK (pause_reason IN ('ADMIN', 'BILLING')),
    -- A paused listing always has a reason, any other listing has none
    ADD CONSTRAINT chk_listings_pause_reason_status CHECK ((status = 'PAUSED') = (pause_reason IS NOT NULL));
