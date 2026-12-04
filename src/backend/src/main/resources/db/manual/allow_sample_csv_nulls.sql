ALTER TABLE market_observation
    MODIFY COLUMN observation_time TIME NULL;

ALTER TABLE elasticity_observation
    MODIFY COLUMN bond_id VARCHAR(64) NULL,
    MODIFY COLUMN source VARCHAR(120) NULL;
