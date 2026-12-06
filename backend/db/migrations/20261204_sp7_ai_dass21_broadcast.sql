-- Migration Sprint 7 (BE1): DASS-21 AI Analyses, MedicalCheckup psychology-only alignment, and Broadcast Notifications.
-- Idempotent: safe to run on shared PostgreSQL databases and compatible with subsequent BE2 v2.2 cleanup migrations.

BEGIN;

-- 1. Create dass21_ai_analyses (1-1 with dass21_results, Contract A)
CREATE TABLE IF NOT EXISTS dass21_ai_analyses (
    id BIGSERIAL PRIMARY KEY,
    dass21_result_id BIGINT NOT NULL UNIQUE REFERENCES dass21_results(id) ON DELETE CASCADE,
    overview TEXT NOT NULL,
    emotional_trend TEXT NOT NULL,
    self_care_advice TEXT NOT NULL,
    recommendation_level VARCHAR(20) NOT NULL,
    is_fallback BOOLEAN NOT NULL DEFAULT FALSE,
    analyzed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Align medical_checkups with MedicalCheckup.java (psychology-only, mandatory appointment_id)
DELETE FROM medical_checkups WHERE appointment_id IS NULL;

UPDATE medical_checkups
SET checkup_type = 'PSYCHOLOGICAL'
WHERE checkup_type IS DISTINCT FROM 'PSYCHOLOGICAL';

ALTER TABLE medical_checkups
    ALTER COLUMN checkup_type SET DEFAULT 'PSYCHOLOGICAL',
    ALTER COLUMN appointment_id SET NOT NULL;

ALTER TABLE medical_checkups
    DROP CONSTRAINT IF EXISTS medical_checkups_disease_group_id_fkey;

ALTER TABLE medical_checkups
    DROP COLUMN IF EXISTS is_emergency,
    DROP COLUMN IF EXISTS emergency_level,
    DROP COLUMN IF EXISTS emergency_type,
    DROP COLUMN IF EXISTS reporter_contact,
    DROP COLUMN IF EXISTS current_step,
    DROP COLUMN IF EXISTS periodic_result,
    DROP COLUMN IF EXISTS disease_group_id;

-- 3. Align notifications for BROADCAST type, FACULTY target_scope, and TEXT scope_value
ALTER TABLE notifications
    ALTER COLUMN scope_value TYPE TEXT;

DO $$
DECLARE
    r RECORD;
BEGIN
    FOR r IN
        SELECT c.conname
        FROM pg_constraint c
        JOIN pg_class t ON t.oid = c.conrelid
        WHERE t.relname = 'notifications'
          AND c.contype = 'c'
          AND (
              pg_get_constraintdef(c.oid) ILIKE '%type%'
              OR pg_get_constraintdef(c.oid) ILIKE '%target_scope%'
          )
    LOOP
        EXECUTE format('ALTER TABLE notifications DROP CONSTRAINT IF EXISTS %I', r.conname);
    END LOOP;
END $$;

COMMIT;
