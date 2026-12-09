-- カレンダー予定（calendar_item）
INSERT INTO calendar_item (day_date, item_name, item_kind)
SELECT day_date,holiday_name,'祝休日' FROM fixture_holiday
UNION ALL SELECT day_date,'月間授業予定のお知らせ','連絡' FROM school_day WHERE day_kind='OPEN' AND DAY(day_date)=1
UNION ALL SELECT day_date,'交流週間のお知らせ','行事' FROM school_day WHERE day_kind='OPEN' AND DAY(day_date)=1 AND MONTH(day_date)=6;
