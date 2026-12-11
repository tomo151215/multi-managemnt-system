-- 時限別の事前連絡（notice_period）
INSERT INTO notice_period (student_id, day_date, period_id, notice_code)
SELECT student_id,day_date,@fixture_base+2,'LATE' FROM notice_day WHERE scope_code='PERIOD';

INSERT INTO notice_period (student_id,day_date,period_id,notice_code)
VALUES (@fixture_base+2,@as_of,@fixture_base+3,'EARLY');
