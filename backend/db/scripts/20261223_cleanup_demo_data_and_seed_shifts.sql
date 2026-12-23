-- =============================================================================
-- Script dọn dữ liệu test rác & mở ca trực mẫu trước ngày báo cáo 25/12 (Vấn đề 12)
-- Môi trường: PostgreSQL (chạy an toàn, idempotent - chạy lại nhiều lần không lỗi)
-- Lưu ý: Chạy trong transaction BEGIN ... COMMIT; kiểm tra lại trước khi COMMIT nếu muốn dry-run.
-- =============================================================================

BEGIN;

-- 1. Sửa lỗi chính tả "tự vựt dậy" -> "tự vực dậy" trong kết quả phân tích AI đã lưu
UPDATE dass21_ai_analyses
SET
    overview = REPLACE(overview, 'tự vựt dậy', 'tự vực dậy'),
    emotional_trend = REPLACE(emotional_trend, 'tự vựt dậy', 'tự vực dậy'),
    self_care_advice = REPLACE(self_care_advice, 'tự vựt dậy', 'tự vực dậy'),
    expert_brief = REPLACE(expert_brief, 'tự vựt dậy', 'tự vực dậy'),
    risk_flags = REPLACE(risk_flags, 'tự vựt dậy', 'tự vực dậy'),
    suggested_questions = REPLACE(suggested_questions, 'tự vựt dậy', 'tự vực dậy')
WHERE
    COALESCE(overview, '') LIKE '%tự vựt dậy%'
    OR COALESCE(emotional_trend, '') LIKE '%tự vựt dậy%'
    OR COALESCE(self_care_advice, '') LIKE '%tự vựt dậy%'
    OR COALESCE(expert_brief, '') LIKE '%tự vựt dậy%'
    OR COALESCE(risk_flags, '') LIKE '%tự vựt dậy%'
    OR COALESCE(suggested_questions, '') LIKE '%tự vựt dậy%';

-- 2. Xóa các thông báo toàn trường (BROADCAST) là dữ liệu test rác
--    (notification_recipients tự động xóa theo ON DELETE CASCADE)
DELETE FROM notifications
WHERE target_scope = 'ALL'
  AND (
      LOWER(TRIM(title)) IN ('siuuu', 'test', 'abc', 'aaa', '123', '1234')
      OR LOWER(TRIM(content)) IN ('siuuu', 'test', 'abc', 'aaa', '123', '1234')
  );

-- 3. Làm sạch các ghi chú placeholder test rác trên phiếu tư vấn tâm lý
UPDATE medical_checkups
SET
    symptoms = CASE WHEN LOWER(TRIM(COALESCE(symptoms, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...') THEN 'Ghi nhận cảm xúc căng thẳng, cần trao đổi thêm.' ELSE symptoms END,
    diagnosis_notes = CASE WHEN LOWER(TRIM(COALESCE(diagnosis_notes, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...') THEN 'Đã lắng nghe và đánh giá sơ bộ tình trạng tâm lý của sinh viên.' ELSE diagnosis_notes END,
    treatment_suggestions = CASE WHEN LOWER(TRIM(COALESCE(treatment_suggestions, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...') THEN 'Duy trì nhịp ngủ nghỉ điều độ, thực hành hít thở thư giãn và theo dõi tâm trạng hằng ngày.' ELSE treatment_suggestions END,
    school_support_suggestion = CASE WHEN LOWER(TRIM(COALESCE(school_support_suggestion, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...') THEN NULL ELSE school_support_suggestion END,
    ctsv_note = CASE WHEN LOWER(TRIM(COALESCE(ctsv_note, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...') THEN NULL ELSE ctsv_note END
WHERE
    LOWER(TRIM(COALESCE(symptoms, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...')
    OR LOWER(TRIM(COALESCE(diagnosis_notes, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...')
    OR LOWER(TRIM(COALESCE(treatment_suggestions, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...')
    OR LOWER(TRIM(COALESCE(school_support_suggestion, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...')
    OR LOWER(TRIM(COALESCE(ctsv_note, ''))) IN ('abc', 'aaa', 'ok', 'abc123', '1234', '....', '...');

-- 4. Làm sạch lý do đặt lịch hẹn là ký tự test rác
UPDATE appointments
SET reason_symptoms = 'Trao đổi và nhận tư vấn hỗ trợ tâm lý định kỳ.'
WHERE TRIM(COALESCE(reason_symptoms, '')) IN ('....', '...', '..', '.', 'abc', 'aaa', 'ok', 'abc123', '1234');

-- 5. Mở sẵn ca trực mẫu 30 phút (OPEN) cho Chuyên gia NV001 từ 23/12/2026 đến 31/12/2026
--    (Không tạo trùng nếu khung giờ cùng ngày và cùng chuyên gia đã tồn tại)
WITH target_staff AS (
    SELECT ms.user_id AS staff_id
    FROM medical_staff ms
    JOIN users u ON u.id = ms.user_id
    WHERE UPPER(u.username) = 'NV001' OR UPPER(ms.staff_code) = 'NV001'
    LIMIT 1
),
date_series AS (
    SELECT d::date AS shift_date
    FROM generate_series('2026-12-23'::date, '2026-12-31'::date, interval '1 day') AS d
),
slot_series(start_time, end_time) AS (
    VALUES
        ('08:00:00'::time, '08:30:00'::time),
        ('08:30:00'::time, '09:00:00'::time),
        ('09:00:00'::time, '09:30:00'::time),
        ('14:00:00'::time, '14:30:00'::time),
        ('14:30:00'::time, '15:00:00'::time)
)
INSERT INTO shifts (
    shift_date,
    start_time,
    end_time,
    shift_type,
    room,
    staff_id,
    max_slots,
    booked_slots,
    status,
    created_at,
    updated_at
)
SELECT
    ds.shift_date,
    ss.start_time,
    ss.end_time,
    'TU_VAN_TAM_LY',
    'P.102 - Phòng tư vấn tâm lý',
    ts.staff_id,
    1,
    0,
    'OPEN',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM target_staff ts
CROSS JOIN date_series ds
CROSS JOIN slot_series ss
WHERE NOT EXISTS (
    SELECT 1
    FROM shifts existing
    WHERE existing.staff_id = ts.staff_id
      AND existing.shift_date = ds.shift_date
      AND existing.start_time = ss.start_time
      AND existing.end_time = ss.end_time
);

COMMIT;
