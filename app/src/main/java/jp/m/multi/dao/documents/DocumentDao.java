package jp.m.multi.dao.documents;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import jp.m.multi.dto.documents.DocumentPage.*;

public final class DocumentDao {
    public Contact contact(Connection c) throws SQLException {
        return query(c, """
                SELECT CONCAT(t.family_name, ' ', t.given_name), a.school_email,
                       a.is_active AND t.is_active AND t.employment_status <> 'RETIRED'
                FROM school_setting s JOIN staff t ON s.certificate_staff_id = t.staff_id
                JOIN account a ON a.account_id = t.account_id AND a.account_type = t.account_type
                WHERE s.setting_id = 1
                """, r -> new Contact(r.getString(1), r.getString(2), r.getBoolean(3)))
                .stream().findFirst().orElse(null);
    }

    public List<Summary> list(Connection c, long student, String search, String sort) throws SQLException {
        String order = "title".equals(sort) ? "title, resume_id DESC" : "written_on DESC, resume_id DESC";
        return query(c, "SELECT resume_id, title, written_on FROM resume WHERE student_id = ? "
                + "AND LOCATE(?, title) > 0 ORDER BY " + order,
                r -> new Summary(r.getLong(1), r.getString(2), r.getObject(3, LocalDate.class)), student, search);
    }

    public Resume read(Connection c, long student, long id) throws SQLException {
        List<Entry> entries = query(c, """
                SELECT e.entry_id, e.row_version, e.entry_kind, e.entry_year, e.entry_month, e.entry_text
                FROM resume_entry e JOIN resume r USING(resume_id)
                WHERE r.student_id = ? AND r.resume_id = ? ORDER BY e.sort_no
                """, r -> new Entry(r.getLong(1), r.getLong(2), r.getString(3),
                r.getObject(4, Integer.class), r.getObject(5, Integer.class), r.getString(6), false), student, id);
        return query(c, """
                SELECT resume_id, row_version, title, written_on, full_name, name_kana, birth_date,
                       gender, postal_code, address, address_kana, phone, email, motivation, self_pr, preferences
                FROM resume WHERE student_id = ? AND resume_id = ?
                """, r -> new Resume(r.getLong(1), r.getLong(2), r.getString(3), r.getObject(4, LocalDate.class),
                r.getString(5), r.getString(6), r.getObject(7, LocalDate.class), r.getString(8), r.getString(9),
                r.getString(10), r.getString(11), r.getString(12), r.getString(13), r.getString(14),
                r.getString(15), r.getString(16), entries), student, id).stream().findFirst().orElse(null);
    }

    public Photo photo(Connection c, long student, long resume) throws SQLException {
        return query(c, """
                SELECT p.storage_key,p.media_type,p.byte_size FROM resume r
                JOIN resume_photo p ON r.student_id=p.student_id AND r.photo_id=p.photo_id
                WHERE r.student_id=? AND r.resume_id=?
                """, r -> new Photo(r.getString(1), r.getString(2), r.getLong(3)), student, resume)
                .stream().findFirst().orElse(null);
    }

    public String schoolName(Connection c) throws SQLException {
        return query(c, "SELECT school_name FROM school_setting WHERE setting_id=1", r -> r.getString(1))
                .stream().findFirst().orElse(null);
    }

    /** 本体・写真・明細は同一トランザクションで保存する。未添付時は既存の写真を保持。 */
    public long save(Connection c, long student, Resume draft, Photo photo) throws SQLException {
        long id = draft.id();
        if (id == 0) {
            update(c, """
                    INSERT INTO resume (student_id,title,written_on,full_name,name_kana,birth_date,gender,
                        postal_code,address,address_kana,phone,email,motivation,self_pr,preferences)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """, student, draft.title(), draft.writtenOn(), draft.fullName(), draft.nameKana(), draft.birthDate(),
                    draft.gender(), draft.postalCode(), draft.address(), draft.addressKana(), draft.phone(),
                    draft.email(), draft.motivation(), draft.selfPr(), draft.preferences());
            id = query(c, "SELECT LAST_INSERT_ID()", r -> r.getLong(1)).getFirst();
        } else {
            check(update(c, """
                    UPDATE resume SET title=?,written_on=?,full_name=?,name_kana=?,birth_date=?,gender=?,
                           postal_code=?,address=?,address_kana=?,phone=?,email=?,motivation=?,self_pr=?,preferences=?,
                           row_version=row_version+1 WHERE student_id=? AND resume_id=? AND row_version=?
                    """, draft.title(), draft.writtenOn(), draft.fullName(), draft.nameKana(), draft.birthDate(),
                    draft.gender(), draft.postalCode(), draft.address(), draft.addressKana(), draft.phone(),
                    draft.email(), draft.motivation(), draft.selfPr(), draft.preferences(), student, id, draft.version()));
        }
        if (photo != null) {
            check(update(c, "INSERT INTO resume_photo(student_id,storage_key,media_type,byte_size) VALUES (?,?,?,?)",
                    student, photo.key(), photo.mediaType(), photo.bytes()));
            check(update(c, "UPDATE resume SET photo_id=LAST_INSERT_ID() WHERE student_id=? AND resume_id=?", student, id));
        }
        record Stored(long id, long sort) { }
        var previous = query(c, "SELECT entry_id,sort_no FROM resume_entry WHERE resume_id=? FOR UPDATE",
                r -> new Stored(r.getLong(1), r.getLong(2)), id);
        long sort = previous.stream().mapToLong(Stored::sort).max().orElse(0);
        var remaining = new HashSet<Long>();
        previous.forEach(row -> remaining.add(row.id()));
        for (Entry row : draft.entries()) {
            if (row.id() == 0) {
                if (row.remove() || (row.year() == null && row.month() == null && row.content() == null)) continue;
                check(update(c, """
                        INSERT INTO resume_entry(resume_id,sort_no,entry_kind,entry_year,entry_month,entry_text)
                        VALUES (?,?,?,?,?,?)
                        """, id, ++sort, row.kind(), row.year(), row.month(), row.content()));
            } else if (!remaining.remove(row.id())) {
                throw new IllegalArgumentException("経歴が一致しません。履歴書を開き直してください。");
            } else if (row.remove()) {
                check(update(c, "DELETE FROM resume_entry WHERE resume_id=? AND entry_id=? AND row_version=?",
                        id, row.id(), row.version()));
            } else {
                check(update(c, """
                        UPDATE resume_entry SET entry_kind=?,entry_year=?,entry_month=?,entry_text=?,row_version=row_version+1
                        WHERE resume_id=? AND entry_id=? AND row_version=?
                        """, row.kind(), row.year(), row.month(), row.content(), id, row.id(), row.version()));
            }
        }
        if (!remaining.isEmpty()) {
            throw new IllegalArgumentException("経歴が変更されています。履歴書を開き直してください。");
        }
        return id;
    }

    private static void check(int count) {
        if (count != 1) throw new IllegalArgumentException("履歴書が変更されています。一覧から最新の内容を開き直してください。");
    }
}
