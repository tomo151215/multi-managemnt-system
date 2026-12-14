-- 各コース4社を応募順だけ変えて配分する。33番は春の不合格後、同じ企業に別枠で再応募。
CREATE TEMPORARY TABLE fixture_case AS
WITH cases AS (
    SELECT s.student_id, s.course_no, s.seat_no, s.student_id-@fixture_base AS serial_no,
           k.n AS round_no, 4*s.course_no+1+MOD(s.seat_no+k.n-1,4) AS employer_no,
           CASE k.n
             WHEN 1 THEN IF(s.cohort=2026,
                 ELT(s.seat_no+1,'WITHDRAWN','REJECTED','CANCELLED','REJECTED','WITHDRAWN'),
                 ELT(s.seat_no+1,'OFFER','WITHDRAWN','REJECTED','OFFER','CANCELLED'))
             WHEN 2 THEN IF(s.cohort=2026,
                 ELT(s.seat_no+1,'REJECTED','WITHDRAWN','SELECTING','CANCELLED','SELECTING'),
                 ELT(s.seat_no+1,'REJECTED','OFFER','INFORMAL_OFFER','WITHDRAWN','REJECTED'))
             WHEN 3 THEN 'SELECTING'
             WHEN 4 THEN IF(MOD(s.seat_no,2)=0,'APPLIED','CONSIDERING')
             WHEN 5 THEN 'OFFER'
           END AS phase,
           DATE_ADD(DATE(ELT(k.n,'2026-04-13','2026-08-17','2026-11-10','2026-12-11','2026-10-01')),
               INTERVAL (IF(k.n<3,7*MOD(s.seat_no+s.course_no,3),MOD(s.course_no,2))) DAY) AS opened_on
    FROM fixture_student s JOIN fixture_n k ON k.n BETWEEN 1 AND IF(s.student_id=@fixture_base+33,5,4)
)
SELECT c.*, @fixture_base+10*c.serial_no+c.round_no AS application_id,
       e.role_name,e.district,e.task_name,
       CASE WHEN c.phase IN ('CONSIDERING','APPLIED') THEN 1
            WHEN c.phase='CANCELLED' THEN 3
            WHEN c.phase='REJECTED' THEN 2+MOD(c.serial_no,3)
            WHEN c.phase='SELECTING' THEN 5
            WHEN c.phase='WITHDRAWN' AND c.serial_no<=30 THEN 4
            WHEN c.serial_no=31 AND c.round_no=1 THEN 8
            ELSE 6 END AS last_step
FROM cases c JOIN fixture_employer e ON e.n=c.employer_no;

INSERT INTO job_application (application_id,student_id,company_id,request_token,opened_on,memo)
SELECT application_id,student_id,@fixture_base+employer_no,UNHEX(LPAD(HEX(application_id),32,'0')),opened_on,
       CONCAT(IF(round_no=5,'秋採用・再応募',IF(serial_no<=30 AND round_no<3,'就業体験','新卒採用')),
              '／',role_name,'（',district,'）。',task_name,'に関心。',
              CASE phase WHEN 'CANCELLED' THEN '募集枠の見直しで採用を中止。'
                WHEN 'WITHDRAWN' THEN '希望する配属先との違いを伝えて辞退。'
                WHEN 'REJECTED' THEN '次回は制作物の改善点まで説明する。'
                WHEN 'OFFER' THEN '内定通知書の条件と回答期限を確認。'
                WHEN 'INFORMAL_OFFER' THEN '内々定の連絡あり。正式な書面を待つ。'
                ELSE '配属と研修期間について次回確認する。' END)
FROM fixture_case;

-- 過去の説明会から書類、適性・制作課題、面接へ進む。実施時刻と結果を別々に管理する。
CREATE TEMPORARY TABLE fixture_step AS
WITH steps AS (
    SELECT c.*,k.n AS step_no,
        CASE WHEN phase='CONSIDERING' THEN 'CONSIDER'
             WHEN phase='APPLIED' THEN 'DOCUMENT'
             WHEN k.n=last_step AND phase IN ('OFFER','INFORMAL_OFFER','WITHDRAWN') AND last_step>=6 THEN 'FINAL'
             WHEN k.n=1 THEN 'BRIEFING'
             WHEN k.n=2 THEN 'DOCUMENT'
             WHEN k.n=3 AND course_no IN (2,4,5) THEN 'OTHER'
             WHEN k.n=3 THEN IF(MOD(serial_no+round_no,3)=0,'WRITTEN','WEB_TEST')
             ELSE ELT(k.n-3,'INTERVIEW_1','INTERVIEW_2','INTERVIEW_3','INTERVIEW_4') END AS kind,
        CASE WHEN phase IN ('CONSIDERING','APPLIED') THEN 'PLANNED'
             WHEN phase='SELECTING' AND k.n=last_step AND (round_no=2 OR seat_no<>4) THEN 'PLANNED'
             ELSE 'DONE' END AS state_code
    FROM fixture_case c JOIN fixture_n k ON k.n BETWEEN 1 AND c.last_step
)
SELECT s.*,
       @fixture_base+(application_id-@fixture_base)*10+step_no AS selection_id,
       CASE WHEN state_code='PLANNED' AND round_no<>3 THEN NULL
            WHEN state_code='PLANNED' THEN TIMESTAMP(
                DATE(ELT(1+(serial_no-1) DIV 12,'2026-12-16','2026-12-17','2026-12-18','2026-12-21','2026-12-22')),
                MAKETIME(16+MOD(serial_no-1,3),30,0))
            ELSE TIMESTAMP(opened_on+INTERVAL (2+7*(step_no-1)) DAY,
                   MAKETIME(16+MOD(serial_no+step_no,2),30,0)) END AS start_time,
       CASE WHEN state_code='PLANNED' AND round_no<>3 THEN 'TBD'
            WHEN state_code='PLANNED' THEN IF(seat_no=3,'HOME','SCHOOL')
            WHEN kind IN ('WEB_TEST','DOCUMENT','INTERVIEW_1') THEN 'HOME'
            WHEN kind='OTHER' THEN 'OTHER' ELSE 'COMPANY' END AS venue
FROM steps s;

INSERT INTO selection_step
    (selection_id,application_id,sort_no,selection_kind,other_name,starts_at,ends_at,schedule_note,
     state_code,judged,result_code,venue_code,venue_detail)
SELECT selection_id,application_id,step_no,kind,
       IF(kind='OTHER',IF(course_no=4,'3DCG作品講評','ポートフォリオ審査'),NULL),
       start_time,start_time+INTERVAL 30 MINUTE,
       CASE WHEN kind='CONSIDER' THEN '募集要項とポートフォリオの提出条件を確認'
            WHEN start_time IS NULL THEN '担当者と日程調整中'
            WHEN venue='SCHOOL' THEN '接続テスト後、採用担当者とのオンライン面接'
            WHEN kind='DOCUMENT' THEN '履歴書と制作物のURLを提出'
            WHEN kind='FINAL' THEN '配属部門の責任者と面接' END,
       state_code,kind NOT IN ('CONSIDER','BRIEFING'),
       CASE WHEN state_code='PLANNED' THEN 'UNKNOWN'
            WHEN kind='BRIEFING' THEN 'NA'
            WHEN phase='REJECTED' AND step_no=last_step THEN 'FAILED'
            WHEN phase='SELECTING' AND step_no=last_step THEN 'UNKNOWN'
            ELSE 'PASSED' END,
       venue,CASE venue WHEN 'COMPANY' THEN CONCAT(district,' 本社受付')
                        WHEN 'HOME' THEN '自宅からオンライン参加'
                        WHEN 'OTHER' THEN '合同作品審査会場' END
FROM fixture_step;

-- 通過のみで内定扱いにしない。不合格は実施済みの不通過選考、内定は最終面接後の通知に対応。
CREATE TEMPORARY TABLE fixture_progress AS
SELECT f.application_id,n.n AS seq,
       CASE n.n WHEN 1 THEN 'APPLIED' WHEN 2 THEN 'SELECTING'
            WHEN 3 THEN IF(f.phase IN ('REJECTED','CANCELLED') OR f.last_step=4,f.phase,'INFORMAL_OFFER')
            WHEN 4 THEN 'OFFER' ELSE 'WITHDRAWN' END AS code,
       CASE n.n WHEN 1 THEN TIMESTAMP(f.opened_on+INTERVAL 1 DAY,'10:00')
            WHEN 2 THEN TIMESTAMP(f.opened_on+INTERVAL 2 DAY,'10:00')
            ELSE TIMESTAMP(DATE(f.start_time)+INTERVAL (1+3*(n.n-3)) DAY,'12:00') END AS recorded_at,
       IF(n.n=3 AND f.phase NOT IN ('CANCELLED','WITHDRAWN'),f.selection_id,NULL) AS selection_id
FROM fixture_step f JOIN fixture_n n ON n.n BETWEEN 1 AND
    CASE f.phase WHEN 'CONSIDERING' THEN 0 WHEN 'APPLIED' THEN 1 WHEN 'SELECTING' THEN 2
        WHEN 'OFFER' THEN 4 WHEN 'WITHDRAWN' THEN IF(f.last_step=4,3,5) ELSE 3 END
WHERE f.step_no=f.last_step;
INSERT INTO application_progress (application_id,sequence_no,progress_code,recorded_at,selection_id)
SELECT application_id,seq,code,recorded_at,selection_id FROM fixture_progress ORDER BY application_id,seq;

INSERT INTO selection_qa (selection_id,sort_no,question_text,answer_text)
SELECT selection_id,1,CONCAT(role_name,'として、制作時にどんな課題を解決しましたか。'),
       ELT(course_no+1,
        '二重登録の原因を調べ、受付番号の一意制約と再送時のテストを追加しました。',
        '低速端末で描画時間を計測し、画面外のオブジェクトを描画対象から外しました。',
        '無音でも内容が伝わるよう、字幕を読む時間とカットの長さを調整しました。',
        '通信が途切れても入力が消えないよう、下書きの保存と再送確認を実装しました。',
        '実写の光源と影の方向を照合してから、合成素材の反射と粒子を調整しました。',
        '小さく表示したときも人物を区別できるよう、輪郭と明暗の差を見直しました。')
FROM fixture_step WHERE kind='INTERVIEW_1' AND state_code='DONE';
INSERT INTO selection_qa (selection_id,sort_no,question_text,answer_text)
SELECT selection_id,IF(kind='INTERVIEW_1',2,1),
       IF(kind='FINAL','入社後に挑戦したい仕事は何ですか。','チームでの役割を教えてください。'),
       IF(kind='FINAL',CONCAT(task_name,'に携わり、利用者の声を改善につなげたいです。'),
          ELT(seat_no+1,'進行表を更新し、遅れている作業を分担しました。','発表資料の構成と実演を担当しました。',
              'レビュー結果を整理して再現手順を伝えました。','試作品を作り、利用者に操作を依頼しました。',
              '制作物を統合し、提出前のチェックリストを整えました。'))
FROM fixture_step WHERE state_code='DONE' AND kind IN ('INTERVIEW_1','FINAL');

-- 同じ部屋の30分枠を1時間刻みで配置。学校会場の予定には必ず対応する予約がある。
INSERT INTO school_booking (selection_id,room_id,day_date,starts_at,ends_at,booked_by)
SELECT selection_id,@fixture_base+17+MOD((serial_no-1) DIV 3,4),DATE(start_time),
       TIME(start_time),TIME(start_time+INTERVAL 30 MINUTE),
       IF(MOD(serial_no,2)=1,student_id,@fixture_base+1001+course_no)
FROM fixture_step WHERE venue='SCHOOL';
