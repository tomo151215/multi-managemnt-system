package jp.m.multi.action.timetable;

import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.Arrays;
import jp.m.multi.dto.timetable.WeeklyPage.Review;

/** 週版が同じ複数タブでも、確認画面への遷移と確定を変更内容の版で照合する。 */
final class WeeklyReviews {
    private static final String KEY = WeeklyReviews.class.getName();
    private WeeklyReviews() { }

    private static ArrayList<Review> pending(HttpSession session) {
        return session.getAttribute(KEY) instanceof Review[] items
                ? new ArrayList<>(Arrays.asList(items)) : new ArrayList<>();
    }

    static void remember(HttpSession session, Review review) {
        synchronized (session) {
            var items = pending(session);
            items.removeIf(old -> old.revision().equals(review.revision()));
            if (items.size()>=16) items.removeFirst();
            items.add(review);
            session.setAttribute(KEY,items.toArray(Review[]::new));
        }
    }

    static Review lookup(HttpSession session, long term, long template, String revision, boolean consume) {
        synchronized (session) {
            var items=pending(session);
            var review=items.stream().filter(r -> r.edit().term()==term && r.edit().template()==template
                    && r.revision().equals(revision)).findFirst().orElseThrow(() ->
                    new IllegalArgumentException("確認した内容が見つかりません。変更内容を再確認してください。"));
            if (consume) {
                items.remove(review);
                session.setAttribute(KEY,items.toArray(Review[]::new));
            }
            return review;
        }
    }
}
