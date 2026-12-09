-- ============================================================
-- Migration: V3__add_updated_at_to_categories.sql
-- Description: Add updated_at column + trigger to categories
--              (function update_updated_at_column() already exists from V1)
-- ============================================================

ALTER TABLE categories ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();

CREATE TRIGGER trg_categories_updated_at
    BEFORE UPDATE ON categories
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
