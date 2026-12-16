-- 学校暦導入済みDB向け。書き込みを停止してバックアップ後、ddl/から実行する。
-- 既存の選考と予約には触れず、予約の差し替え手続きだけを更新する。
SET NAMES utf8mb4;
DROP PROCEDURE IF EXISTS replace_school_booking;
SOURCE schema/booking_rules.sql
