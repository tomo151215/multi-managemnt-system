-- ddl から空の現行スキーマに同一セッションで投入し、検査完了後にコミットする。
SOURCE seed/00_prepare.sql
SOURCE seed/01_passwords.sql
SOURCE seed/02_people.sql
SOURCE seed/03_academics.sql
SOURCE seed/04_calendar.sql
SOURCE seed/05_timetable.sql
SOURCE seed/06_attendance.sql
SOURCE seed/07_qualifications.sql
SOURCE seed/08_employers.sql
SOURCE seed/09_career.sql
SOURCE seed/10_resumes.sql
SOURCE verify/seed.sql
