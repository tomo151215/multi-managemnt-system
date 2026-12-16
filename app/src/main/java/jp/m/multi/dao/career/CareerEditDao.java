package jp.m.multi.dao.career;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;
import jp.m.multi.dto.career.CareerForm;

public final class CareerEditDao {
    private static void changed(int rows) {
        if (rows!=1) throw new IllegalArgumentException("別の操作で更新されました。再読み込みして確認してください。");
    }

    public void master(Connection c, CareerForm form, String action) throws SQLException {
        long id = form.number("company");
        String name = form.text("name",180,true);
        if (action.equals("company")) {
            String kana = form.text("kana",180,true);
            String site = form.website();
            if (id==0) {
                update(c,"INSERT INTO company(company_name,name_kana,website) VALUES (?,?,?)",name,kana,site);
            } else {
                changed(update(c,"""
                        UPDATE company SET company_name=?,name_kana=?,website=?,row_version=row_version+1
                        WHERE company_id=? AND row_version=?
                        """,name,kana,site,id,form.number("version")));
            }
        } else {
            long office = form.number("office");
            String prefecture = form.text("prefecture",20,true);
            String address = form.text("address",500,true);
            if (office==0) {
                update(c,"INSERT INTO company_office(company_id,office_name,prefecture,address) VALUES(?,?,?,?)",
                        id,name,prefecture,address);
            } else {
                changed(update(c,"""
                        UPDATE company_office SET office_name=?,prefecture=?,address=?,row_version=row_version+1
                        WHERE office_id=? AND company_id=? AND row_version=?
                        """,name,prefecture,address,office,id,form.number("version")));
            }
        }
    }

    public long student(Connection c,long owner,long actor,CareerForm f,String operation) throws SQLException {
        if (!query(c,"""
                SELECT 1 FROM student_membership m JOIN school_term t USING(term_id)
                WHERE m.student_id=? AND m.status_code='LEAVE' AND CURRENT_DATE BETWEEN t.starts_on AND t.ends_on FOR SHARE
                """,r -> true,owner).isEmpty())
            throw new IllegalArgumentException("休学中は新しい就職活動を記録できません。");
        if (operation.equals("create")) {
            long company=f.number("company");
            if(company==0) {
                if (!query(c,"SELECT company_id FROM company WHERE company_name=? AND name_kana=? FOR UPDATE",
                        r -> r.getLong(1),f.text("name",180,true),f.text("kana",180,true)).isEmpty())
                    throw new IllegalArgumentException("この企業は登録済みです。企業名を検索して候補から選択してください。");
                master(c,f,"company");
                company=query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)).getFirst();
            } else if (query(c,"SELECT company_id FROM company WHERE company_id=? FOR UPDATE",
                    r -> r.getLong(1),company).isEmpty()) {
                throw new IllegalArgumentException("応募先企業を選び直してください。");
            }
            long office = officeForApplication(c,company,f);
            update(c,"""
                    INSERT INTO job_application(student_id,company_id,office_id,request_token,opened_on,memo)
                    VALUES (?,?,?,UUID_TO_BIN(?),CURRENT_DATE,?)
                    """,owner,company,office==0 ? null : office,f.requestToken(),
                    f.text("memo",65535,false));
            return query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)).getFirst();
        }
        long app = f.number("application");
        // どの編集も同じ案件を先にロックし、対象者・元の版を同時に検査する。
        changed(update(c,"UPDATE job_application SET row_version=row_version+1 WHERE application_id=? AND student_id=? AND row_version=?",
                app,owner,f.number("version")));
        var history=query(c,"SELECT progress_code FROM application_progress WHERE application_id=? ORDER BY sequence_no FOR UPDATE",
                r -> r.getString(1),app);
        String current = history.isEmpty() ? "CONSIDERING" : history.getLast();
        if (Set.of("REJECTED","WITHDRAWN","CANCELLED").contains(current))
            throw new IllegalArgumentException("終了した案件です。再応募する場合は新しい案件を作成してください。");
        switch (operation) {
            case "memo" -> update(c,"UPDATE job_application SET memo=? WHERE application_id=?",f.text("memo",65535,false),app);
            case "apply","informal","offer","withdraw","cancel" -> {
                String state = switch (operation) {
                    case "apply" -> "APPLIED";
                    case "informal" -> "INFORMAL_OFFER";
                    case "offer" -> "OFFER";
                    case "withdraw" -> "WITHDRAWN";
                    default -> "CANCELLED";
                };
                if (history.isEmpty()!=operation.equals("apply")) throw new IllegalArgumentException("実応募の有無を確認してください。");
                progress(c,app,history.size()+1,state,null);
            }
            case "step" -> {
                step(c,app,owner,actor,f);
                if (current.equals("APPLIED")) progress(c,app,history.size()+1,"SELECTING",null);
            }
            case "remove" -> changed(update(c,"""
                    DELETE FROM selection_step WHERE selection_id=? AND application_id=? AND row_version=? AND state_code='PLANNED'
                    """,f.number("step"),app,f.number("stepVersion")));
            case "question" -> {
                long step = f.number("step");
                if (query(c,"SELECT 1 FROM selection_step WHERE application_id=? AND selection_id=? FOR UPDATE",
                        r -> true,app,step).isEmpty()) throw new SecurityException();
                String question=f.text("question",65535,true);
                String answer=f.text("answer",65535,false);
                if (f.number("qa")==0) {
                    int order = query(c,"SELECT COALESCE(MAX(sort_no),0)+1 FROM selection_qa WHERE selection_id=?",
                            r->r.getInt(1),step).getFirst();
                    update(c,"INSERT INTO selection_qa(selection_id,sort_no,question_text,answer_text) VALUES(?,?,?,?)",
                            step,order,question,answer);
                } else {
                    changed(update(c,"""
                            UPDATE selection_qa SET sort_no=?,question_text=?,answer_text=?,row_version=row_version+1
                            WHERE selection_id=? AND qa_id=? AND row_version=?
                            """,f.order(),question,answer,step,f.number("qa"),f.number("qaVersion")));
                }
            }
            case "result" -> {
                String result=f.value("result","");
                boolean close="yes".equals(f.value("close",""));
                if (!Set.of("UNKNOWN","PASSED","FAILED","NA").contains(result) || (close && !result.equals("FAILED"))
                        || (history.isEmpty() && Set.of("PASSED","FAILED").contains(result)))
                    throw new IllegalArgumentException("実応募と選考結果の組み合わせを確認してください。");
                long step=f.number("step");
                // 終了した案件では未実施の予約だけを取り消すため、未来の予約を実施済みにしない。
                if (!query(c,"""
                        SELECT s.selection_id FROM selection_step s JOIN school_booking b USING(selection_id)
                        WHERE s.application_id=? AND s.selection_id=? AND s.state_code='PLANNED'
                          AND s.starts_at>CURRENT_TIMESTAMP(6) FOR UPDATE
                        """, r -> r.getLong(1),app,step).isEmpty())
                    throw new IllegalArgumentException("予約した選考の開始時刻を過ぎてから結果を登録してください。");
                changed(update(c,"""
                        UPDATE selection_step SET state_code='DONE',result_code=?,
                          judged=IF(?='UNKNOWN',judged,COALESCE(judged,?<>'NA')),row_version=row_version+1
                        WHERE application_id=? AND selection_id=? AND row_version=?
                        """,result,result,result,app,step,f.number("stepVersion")));
                if (close || current.equals("APPLIED"))
                    progress(c,app,history.size()+1,close ? "REJECTED" : "SELECTING",step);
            }
            default -> throw new IllegalArgumentException("操作を選択してください。");
        }
        return app;
    }

    // 呼出元が企業行をロック済み。既存事業所への参照と新規登録を同一の取引で扱う。
    private long officeForApplication(Connection c,long company,CareerForm f) throws SQLException {
        String selected=f.value("office","");
        long id=selected.isEmpty() ? 0 : Long.parseLong(selected);
        String name=f.text("officeName",180,false);
        String prefecture=f.text("prefecture",20,false);
        String address=f.text("address",500,false);
        if (id!=0) {
            if (name!=null || prefecture!=null || address!=null ||
                    query(c,"SELECT office_id FROM company_office WHERE company_id=? AND office_id=? FOR SHARE",
                            r->r.getLong(1),company,id).isEmpty())
                throw new IllegalArgumentException("選択した企業の事業所を指定してください。");
            return id;
        }
        if (name==null && prefecture==null && address==null) return 0;
        if (name==null || prefecture==null || address==null)
            throw new IllegalArgumentException("新しい事業所の名称・都道府県・所在地を入力してください。");
        var found=query(c,"""
                SELECT office_id FROM company_office
                WHERE company_id=? AND office_name=? AND prefecture=? AND address=? FOR UPDATE
                """,r->r.getLong(1),company,name,prefecture,address);
        if (!found.isEmpty()) return found.getFirst();
        update(c,"INSERT INTO company_office(company_id,office_name,prefecture,address) VALUES(?,?,?,?)",
                company,name,prefecture,address);
        return query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)).getFirst();
    }

    private void progress(Connection c,long id,int seq,String code,Long step) throws SQLException {
        // tr_application_progress_bi/ai が遷移を検査し、終了時は未実施選考と付随する予約を取り消す。
        update(c,"""
                INSERT INTO application_progress(application_id,sequence_no,progress_code,recorded_at,selection_id)
                VALUES(?,?,?,NOW(6),?)
                """,id,seq,code,step);
    }

    private void step(Connection c,long app,long owner,long actor,CareerForm f) throws SQLException {
        long step = f.number("step");
        String kind=f.value("kind","");
        String venue=f.value("venue","");
        var start=f.date("starts");
        var end=f.date("ends");
        if (start!=null && end!=null && !start.isBefore(end))
            throw new IllegalArgumentException("選考終了は開始より後にしてください。");
        // 登録日の在籍だけでなく、予定の差し替えと終了のみ判明している場合も検査する。
        if (start!=null || end!=null) {
            var first=(start==null ? end : start).toLocalDate();
            var last=(end==null ? start : start==null ? end : end.minusNanos(1)).toLocalDate();
            if (!query(c,"""
                    SELECT 1 FROM student_membership m JOIN school_term t USING(term_id)
                    WHERE m.student_id=? AND m.status_code='LEAVE'
                      AND t.starts_on<=? AND t.ends_on>=? FOR SHARE
                    """,r->true,owner,last,first).isEmpty())
                throw new IllegalArgumentException("休学期間に重なる選考予定は登録できません。");
        }
        String other=kind.equals("OTHER") ? f.text("other",150,true) : null;
        String note=f.text("note",255,false);
        String place=f.text("location",255,false);
        boolean booking="SCHOOL".equals(venue) && start!=null && end!=null;
        long room=Long.parseLong(f.value("room","0"));
        if (booking && (room<=0 || !start.toLocalDate().equals(end.toLocalDate())
                || start.getDayOfWeek().getValue()>5 || start.getSecond()!=0 || end.getSecond()!=0
                || start.getNano()!=0 || end.getNano()!=0))
            throw new IllegalArgumentException("学校での選考には同じ平日の日時と空いている教室が必要です。");
        if (!booking && room!=0) throw new IllegalArgumentException("学校会場の開始・終了日時を確認してください。");
        boolean keep=false;
        if (step!=0) {
            // 旧予約を削除する前に、本人の案件・対象の版と実施状態を再確認する。
            var existing=query(c,"""
                    SELECT b.room_id,s.starts_at,s.ends_at FROM selection_step s
                    LEFT JOIN school_booking b USING(selection_id)
                    WHERE s.selection_id=? AND s.application_id=? AND s.row_version=? AND s.state_code='PLANNED'
                    FOR UPDATE
                    """, r -> booking && room==r.getLong(1)
                            && start.equals(r.getObject(2,java.time.LocalDateTime.class))
                            && end.equals(r.getObject(3,java.time.LocalDateTime.class)),step,app,f.number("stepVersion"));
            if (existing.isEmpty()) throw new IllegalArgumentException("選考が更新されました。予定を確認してください。");
            keep=existing.getFirst();
            if (!keep) update(c,"DELETE FROM school_booking WHERE selection_id=?",step);
        }
        // 新しい選考の位置は登録済みの選考IDで指定し、同一案件のロック下で決める。
        String after=f.value("after","");
        int order=after.isEmpty() ? f.order() : insertionOrder(c,app,step,Long.parseLong(after));
        if (step==0) {
            update(c,"""
                    INSERT INTO selection_step(application_id,sort_no,selection_kind,other_name,starts_at,ends_at,schedule_note,
                        state_code,result_code,venue_code,venue_detail) VALUES(?,?,?,?,?,?,?,'PLANNED','UNKNOWN',?,?)
                    """,app,order,kind,other,start,end,note,venue,place);
        } else {
            changed(update(c,"""
                    UPDATE selection_step SET sort_no=?,selection_kind=?,other_name=?,starts_at=?,ends_at=?,
                            schedule_note=?,venue_code=?,venue_detail=?,row_version=row_version+1
                    WHERE selection_id=? AND application_id=? AND row_version=? AND state_code='PLANNED'
                    """,order,kind,other,start,end,note,venue,place,step,app,f.number("stepVersion")));
        }
        // 予約の挿入に失敗した場合は、削除・選考順・予定の変更を含めて呼出元で取り消す。
        if (booking && !keep) {
            if(step==0) step=query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)).getFirst();
            changed(update(c,"""
                    INSERT INTO school_booking(selection_id,room_id,day_date,starts_at,ends_at,booked_by)
                    VALUES(?,?,?,?,?,?)
                    """,step,room,start.toLocalDate(),start.toLocalTime(),end.toLocalTime(),actor));
        }
    }

    static int insertionOrder(Connection c,long app,long step,long after) throws SQLException {
        record Position(long id,long order) {}
        var rows=query(c,"SELECT selection_id,sort_no FROM selection_step WHERE application_id=? ORDER BY sort_no FOR UPDATE",
                r->new Position(r.getLong(1),r.getLong(2)),app);
        var ids=rows.stream().map(Position::id).filter(id->id!=step).toList();
        int position=after==0?0:ids.indexOf(after)+1;
        if(after!=0 && position==0) throw new IllegalArgumentException("挿入位置を選び直してください。");
        if(step!=0 && rows.stream().noneMatch(p->p.id()==step)) throw new SecurityException();
        // 既存番号は INT UNSIGNED で飛び番も許される。元と変更後の両方で未使用の番号だけを一時利用する。
        var used=rows.stream().map(Position::order).collect(java.util.stream.Collectors.toSet());
        long temporary=rows.size()+2L;
        var changedRows=new java.util.LinkedHashMap<Long,Integer>();
        int index=0;
        for(var row:rows) {
            int order;
            if(row.id()==step) order=position+1;
            else {
                order=index<position ? index+1 : index+2;
                index++;
            }
            if(order==row.order()) continue;
            while(used.contains(temporary)) temporary++;
            update(c,"UPDATE selection_step SET sort_no=? WHERE selection_id=?",temporary++,row.id());
            if(row.id()!=step) changedRows.put(row.id(),order);
        }
        // 編集中の行は呼び出し元で版を照合してから更新する。
        for(var row:changedRows.entrySet()) {
            update(c,"UPDATE selection_step SET sort_no=?,row_version=row_version+1 WHERE selection_id=?",
                    row.getValue(),row.getKey());
        }
        return position+1;
    }
}
