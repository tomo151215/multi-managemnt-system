package jp.m.multi.action.documents;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.StringReader;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import jp.m.multi.action.CreateToken;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.documents.DocumentPage.Entry;
import jp.m.multi.dto.documents.DocumentPage.Resume;
import jp.m.multi.service.documents.DocumentService;
import jp.m.multi.service.documents.ResumePhotos;
import jp.m.multi.util.Web;

public class ResumePostAction extends DocumentAction {
    @Override
    void handle(HttpServletRequest request, HttpServletResponse response,
            DocumentService service, LoginUserDto actor, long student) throws ServletException, IOException, SQLException {
        if (request.getContentType() == null || !request.getContentType().regionMatches(true, 0, "multipart/form-data", 0, 19))
            throw new IllegalArgumentException("履歴書の編集画面から保存してください。");
        Resume draft = new Resume(nonnegative(value(request, "resume")), nonnegative(value(request, "version")),
                value(request, "title"), date(request, "writtenOn"), value(request, "fullName"), value(request, "nameKana"),
                date(request, "birthDate"), value(request, "gender"), value(request, "postalCode"), value(request, "address"),
                value(request, "addressKana"), value(request, "phone"), value(request, "email"), value(request, "motivation"),
                value(request, "selfPr"), value(request, "preferences"), entries(request));
        if (draft.id()==0) CreateToken.consume(request,"resume",student);
        long savedId;
        try {
            byte[] image = null;
            var photos = request.getParts().stream().filter(part -> part.getSubmittedFileName() != null).toList();
            if (photos.size() > 1 || (!photos.isEmpty() && !photos.getFirst().getName().equals("photo")))
                throw new IllegalArgumentException("履歴書の写真は1枚だけ指定してください。");
            var photo = photos.isEmpty() ? null : photos.getFirst();
            if (photo != null && photo.getSubmittedFileName() != null && !photo.getSubmittedFileName().isBlank()) {
                if (photo.getSize() > ResumePhotos.MAX_BYTES) throw new IllegalArgumentException(ResumePhotos.LIMIT);
                try (var input = photo.getInputStream()) {
                    image = input.readNBytes(ResumePhotos.MAX_BYTES + 1);
                }
            }
            savedId = service.save(actor, student, draft, image);
        } catch (IllegalArgumentException error) {
            var page = service.load(actor, student, draft.id(), null, null);
            request.setAttribute("resumeError", error.getMessage());
            request.setAttribute("submittedResume", draft);
            render(request, response, page);
            return;
        }
        request.getSession().setAttribute("savedResumeOwner", student);
        String preview = "1".equals(request.getParameter("preview")) ? "&resume=" + savedId + "&preview=1" : "";
        Web.redirectPage(request, response, "/app/documents/index?student=" + student + "&tab=documents" + preview);
    }

    private static String value(HttpServletRequest request, String key) {
        String input = Web.singleParameter(request, key);
        if (input == null) throw new IllegalArgumentException("入力項目が不足または重複しています。画面を開き直してください。");
        return input.isBlank() ? null : input;
    }

    private static LocalDate date(HttpServletRequest request, String key) {
        String input = value(request, key);
        if (input == null) return null;
        try {
            LocalDate date = LocalDate.parse(input);
            if (date.getYear() >= 1000 && date.getYear() <= 9999) return date;
        } catch (DateTimeParseException ignored) { }
        throw new IllegalArgumentException("記載日・生年月日は正しい年月日で入力してください。");
    }

    private static long nonnegative(String input) {
        try {
            long value = Long.parseLong(input);
            if (value >= 0) return value;
        } catch (NumberFormatException ignored) { }
        throw new IllegalArgumentException("履歴書の識別情報を確認できません。一覧から開き直してください。");
    }

    private static Integer number(String input) {
        if (input.isBlank()) return null;
        try {
            return Integer.valueOf(input);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("経歴の年・月は数字で入力してください。");
        }
    }

    static List<Entry> entries(HttpServletRequest request) {
        if (request.getParameterValues("entriesJson") != null) {
            for (String key : List.of("entryId", "entryVersion", "entryKind", "entryYear", "entryMonth", "entryText", "remove")) {
                if (request.getParameterValues(key) != null) {
                    throw new IllegalArgumentException("経歴の入力が重複しています。");
                }
            }
            return parseEntries(Web.singleParameter(request, "entriesJson"));
        }
        // JavaScriptを使用しない場合も、同じ入力規則と所有者・更新版の検査を適用する。
        String[] ids = request.getParameterValues("entryId");
        String[] versions = request.getParameterValues("entryVersion");
        String[] kinds = request.getParameterValues("entryKind");
        String[] years = request.getParameterValues("entryYear");
        String[] months = request.getParameterValues("entryMonth");
        String[] contents = request.getParameterValues("entryText");
        for (String[] field : new String[][] {versions, kinds, years, months, contents}) {
            if (ids == null || field == null || field.length != ids.length) {
                throw new IllegalArgumentException("経歴に不足または重複した項目があります。画面を開き直してください。");
            }
        }
        String[] removed = request.getParameterValues("remove");
        List<String> removals = removed == null ? List.of() : Arrays.asList(removed);
        List<Entry> result = new ArrayList<>();
        for (int i = 0; i < ids.length; i++) {
            result.add(new Entry(nonnegative(ids[i]), nonnegative(versions[i]), kinds[i], number(years[i]),
                    number(months[i]), contents[i].isBlank() ? null : contents[i], removals.contains(ids[i])));
        }
        return result;
    }

    static List<Entry> parseEntries(String json) {
        String invalid = "経歴の入力形式が正しくありません。画面を開き直してください。";
        if (json == null) throw new IllegalArgumentException(invalid);
        try (var reader = new JsonReader(new StringReader(json))) {
            reader.setStrictness(Strictness.STRICT);
            reader.beginArray();
            var result = new ArrayList<Entry>();
            while (reader.hasNext()) {
                reader.beginArray();
                // ID・版・区分・年・月・内容の6文字列に続き、明示的な削除指定だけを受け付ける。
                String[] fields = new String[6];
                for (int i = 0; i < fields.length; i++) {
                    if (reader.peek() != JsonToken.STRING) throw new IllegalArgumentException(invalid);
                    fields[i] = reader.nextString();
                }
                if (reader.peek() != JsonToken.BOOLEAN) throw new IllegalArgumentException(invalid);
                result.add(new Entry(nonnegative(fields[0]), nonnegative(fields[1]), fields[2], number(fields[3]),
                        number(fields[4]), fields[5].isBlank() ? null : fields[5], reader.nextBoolean()));
                reader.endArray();
            }
            reader.endArray();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException(invalid);
            return result;
        } catch (IOException | IllegalStateException e) {
            throw new IllegalArgumentException(invalid);
        }
    }
}
