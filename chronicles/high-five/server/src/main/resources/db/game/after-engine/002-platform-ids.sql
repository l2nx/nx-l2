--liquibase formatted sql

--changeset game:002-platform-ids
-- The id the L2NX platform knows the row by (spec 013 §5). One sequence for all four tables: the platform stores the
-- owner of an item as a bare number, a character's or a clan's. No insert or update names the column.
SET LOCAL lock_timeout = '5s';

CREATE SEQUENCE platform_ids;

ALTER TABLE characters
    ADD COLUMN platform_id bigint NOT NULL DEFAULT nextval('platform_ids') UNIQUE;

ALTER TABLE clans
    ADD COLUMN platform_id bigint NOT NULL DEFAULT nextval('platform_ids') UNIQUE;

ALTER TABLE items
    ADD COLUMN platform_id bigint NOT NULL DEFAULT nextval('platform_ids') UNIQUE;

ALTER TABLE mails
    ADD COLUMN platform_id bigint NOT NULL DEFAULT nextval('platform_ids') UNIQUE;
