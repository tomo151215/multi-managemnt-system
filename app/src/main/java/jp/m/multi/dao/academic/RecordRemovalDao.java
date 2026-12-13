package jp.m.multi.dao.academic;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.NoSuchElementException;

import jp.m.multi.dto.academic.RecordRemoval.Item;
import jp.m.multi.dto.academic.RecordRemoval.Target;
import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;

/** 要件12.3。確認と削除が同じ範囲を参照するよう、子から親の順で列挙する。 */
public final class RecordRemovalDao {
    private static final String OWN_APPLICATION =
            "application_id IN (SELECT application_id FROM job_application WHERE student_id=?)";
    private static final String OWN_STEP =
            "selection_id IN (SELECT selection_id FROM selection_step WHERE "+OWN_APPLICATION+")";

    private enum Part {
        ENTRIES("履歴書の経歴","resume_entry","entry_id,row_version",
                "resume_id IN (SELECT resume_id FROM resume WHERE student_id=?)"),
        RESUMES("履歴書","resume","resume_id,row_version"),
        PHOTOS("履歴書写真の登録","resume_photo","photo_id,storage_key,row_version"),
        BOOKINGS("選考会場の予約","school_booking","selection_id,row_version",OWN_STEP),
        QUESTIONS("質問・回答","selection_qa","qa_id,row_version",OWN_STEP),
        PROGRESS("進捗履歴","application_progress","application_id,sequence_no,row_version",OWN_APPLICATION),
        STEPS("選考","selection_step","selection_id,row_version",OWN_APPLICATION),
        APPLICATIONS("応募案件","job_application","application_id,row_version"),
        ATTEMPTS("資格の受験記録","qualification_attempt","attempt_id,row_version"),
        GRADES("学期評価点","term_grade","offering_id,row_version"),
        ATTENDANCE("出欠","attendance","lesson_id,row_version"),
        ROSTER("授業名簿の本人分","lesson_student","lesson_id,offering_id,layout_id,row_no,col_no"),
        POSITIONS("座席割当履歴","seat_assignment","assignment_id,row_version"),
        PERIODS("時限別の事前連絡","notice_period","day_date,period_id,row_version"),
        NOTICES("事前連絡の日付","notice_day","day_date,row_version"),
        ENROLLMENT("履修","enrollment","offering_id,row_version"),
        MEMBERSHIP("所属","student_membership","term_id,term_curriculum_id,row_version"),
        EXIT("卒業・退学","student_exit","student_id,row_version"),
        STUDENT("生徒基本情報","student","student_id,row_version"),
        ACCOUNT("本人アカウント","account","account_id,updated_at","account_id=? AND account_type='STUDENT'");

        final String label,table,columns,condition;
        Part(String label,String table,String columns) { this(label,table,columns,"student_id=?"); }
        Part(String label,String table,String columns,String condition) {
            this.label=label;
            this.table=table;
            this.columns=columns;
            this.condition=condition;
        }

        long key(Target t) { return this==ACCOUNT ? t.account() : t.student(); }
    }

    public Target target(Connection c,long student,boolean lock) throws SQLException {
        return query(c,"""
                SELECT s.student_id,s.account_id,s.student_number,CONCAT(s.family_name,' ',s.given_name),
                       x.exit_on,x.exit_kind,(a.is_active OR s.is_active),s.photo_key
                FROM student s JOIN account a USING(account_id) LEFT JOIN student_exit x USING(student_id)
                WHERE s.student_id=? AND a.account_type='STUDENT'
                """+(lock?" FOR UPDATE":""),r->new Target(r.getLong(1),r.getLong(2),r.getString(3),
                    r.getString(4),r.getObject(5,LocalDate.class),r.getString(6),r.getBoolean(7),r.getString(8)),student)
                .stream().findFirst().orElseThrow(NoSuchElementException::new);
    }

    public List<String> photoKeys(Connection c,long student) throws SQLException {
        return query(c,"SELECT storage_key FROM resume_photo WHERE student_id=? ORDER BY photo_id",
                r->r.getString(1),student);
    }

    /** 同件数の差し替えも検出。パスワードや本文を読み取らない。 */
    public List<Item> snapshot(Connection c,Target target,MessageDigest digest,boolean lock) throws SQLException {
        var items=new ArrayList<Item>();
        for(Part p:Part.values()) {
            digest.update(p.table.getBytes(StandardCharsets.UTF_8));
            String sql="SELECT "+p.columns+" FROM "+p.table+" WHERE "+p.condition+" ORDER BY "+p.columns
                    +(lock?" FOR UPDATE":"");
            int count=0;
            try(var st=c.prepareStatement(sql)) {
                st.setLong(1,p.key(target));
                try(var rows=st.executeQuery()) {
                    int columns=rows.getMetaData().getColumnCount();
                    while(rows.next()) {
                        count++;
                        for(int i=1;i<=columns;i++) {
                            digest.update((byte)0);
                            String value=rows.getString(i);
                            if(value!=null) digest.update(value.getBytes(StandardCharsets.UTF_8));
                        }
                    }
                }
            }
            items.add(new Item(p.label,count));
        }
        return List.copyOf(items);
    }

    public void remove(Connection c,Target target,List<Item> expected) throws SQLException {
        int index=0;
        for(Part part:Part.values()) {
            int deleted=update(c,"DELETE FROM "+part.table+" WHERE "+part.condition,part.key(target));
            if(deleted!=expected.get(index++).count())
                throw new ConcurrentModificationException("対象件数が変わったため全件取り消しました。");
        }
    }
}
