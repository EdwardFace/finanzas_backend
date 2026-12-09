-- ============================================================
-- Migration: V2__seed_categories.sql
-- Description: Seed default system categories
-- ============================================================

INSERT INTO categories (id, user_id, name, type, icon, color, is_default) VALUES
    -- Expenses
    (gen_random_uuid(), NULL, 'Alimentación',    'EXPENSE', 'restaurant',      '#FF5722', TRUE),
    (gen_random_uuid(), NULL, 'Transporte',      'EXPENSE', 'directions_car',  '#FF9800', TRUE),
    (gen_random_uuid(), NULL, 'Salud',           'EXPENSE', 'local_hospital',  '#F44336', TRUE),
    (gen_random_uuid(), NULL, 'Educación',       'EXPENSE', 'school',          '#9C27B0', TRUE),
    (gen_random_uuid(), NULL, 'Hogar',           'EXPENSE', 'home',            '#795548', TRUE),
    (gen_random_uuid(), NULL, 'Entretenimiento', 'EXPENSE', 'movie',           '#E91E63', TRUE),
    (gen_random_uuid(), NULL, 'Servicios',       'EXPENSE', 'receipt_long',    '#607D8B', TRUE),
    (gen_random_uuid(), NULL, 'Vestuario',       'EXPENSE', 'checkroom',       '#3F51B5', TRUE),
    (gen_random_uuid(), NULL, 'Seguros',         'EXPENSE', 'shield',          '#009688', TRUE),
    (gen_random_uuid(), NULL, 'Ocio y Viajes',   'EXPENSE', 'flight',          '#00BCD4', TRUE),
    -- Income
    (gen_random_uuid(), NULL, 'Sueldo',          'INCOME',  'work',            '#4CAF50', TRUE),
    (gen_random_uuid(), NULL, 'Inversiones',     'INCOME',  'trending_up',     '#8BC34A', TRUE),
    (gen_random_uuid(), NULL, 'Freelance',        'INCOME',  'computer',        '#CDDC39', TRUE),
    (gen_random_uuid(), NULL, 'Ventas',          'INCOME',  'sell',            '#FFC107', TRUE),
    (gen_random_uuid(), NULL, 'Otros Ingresos',  'INCOME',  'attach_money',    '#FFEB3B', TRUE),
    (gen_random_uuid(), NULL, 'Otros Gastos',    'EXPENSE', 'more_horiz',      '#9E9E9E', TRUE)
ON CONFLICT DO NOTHING;
