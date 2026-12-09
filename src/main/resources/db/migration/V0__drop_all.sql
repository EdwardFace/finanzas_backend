-- ============================================================
-- Drop all tables and functions from finanzas schema
-- ============================================================

DROP TABLE IF EXISTS transaction_tags     CASCADE;
DROP TABLE IF EXISTS tags                 CASCADE;
DROP TABLE IF EXISTS budgets              CASCADE;
DROP TABLE IF EXISTS saving_goals         CASCADE;
DROP TABLE IF EXISTS password_reset_tokens CASCADE;
DROP TABLE IF EXISTS refresh_tokens       CASCADE;
DROP TABLE IF EXISTS transactions         CASCADE;
DROP TABLE IF EXISTS categories           CASCADE;
DROP TABLE IF EXISTS accounts             CASCADE;
DROP TABLE IF EXISTS user_configs         CASCADE;
DROP TABLE IF EXISTS users                CASCADE;

DROP FUNCTION IF EXISTS update_updated_at_column CASCADE;
