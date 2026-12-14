<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="currentTab" value="${empty param.tab ? 'index' : param.tab}" />
<c:url var="settingsUrl" value="/app/settings/index" />
<c:url var="schoolUrl" value="/app/settings/school" />
<%@ include file="tabs.jspf" %>
<c:choose>
    <c:when test="${currentTab == 'account'}">
        <%@ include file="account.jspf" %>
    </c:when>
    <c:otherwise>
        <c:set var="school" value="${settings.school}" />
        <c:if test="${not empty settingsNotice}">
            <p class="alert alert-success alert-soft mb-5" role="status"><c:out value="${settingsNotice}" />
                <c:if test="${not empty registeredYear}">
                    <a class="link" href="<c:url value='/app/timetable/index'/>?tab=year&amp;date=${registeredYear}-04-01">${registeredYear}年度のカレンダーを確認</a>
                </c:if>
            </p>
        </c:if>
        <c:if test="${not empty settingsError}">
            <p class="alert alert-error alert-soft mb-5" role="alert"><c:out value="${settingsError}" /></p>
        </c:if>
        <c:if test="${currentTab == 'curriculum' or currentTab == 'classroom' or currentTab == 'certificate'}">
            <c:url var="editMasterUrl" value="/app/settings/master-edit" />
            <a class="btn btn-outline mb-5 min-h-11 h-auto whitespace-normal py-2"
               href="${editMasterUrl}?kind=${currentTab == 'curriculum' ? 'department' : currentTab == 'classroom' ? 'room' : 'qualification'}">
                ${currentTab == 'curriculum' ? '学科・コース・年度クラス・科目' : currentTab == 'classroom' ? '教室名・用途' : '資格名'}の確認・訂正
            </a>
        </c:if>
        <c:choose>
            <c:when test="${currentTab == 'index'}"><%@ include file="school.jspf" %></c:when>
            <c:when test="${currentTab == 'certificate'}"><%@ include file="certificate.jspf" %></c:when>
            <c:when test="${currentTab == 'curriculum'}"><%@ include file="curriculum.jspf" %></c:when>
            <c:when test="${currentTab == 'classroom'}"><%@ include file="classroom.jspf" %></c:when>
            <c:when test="${currentTab == 'timetable'}"><%@ include file="timetable.jspf" %></c:when>
        </c:choose>
        <c:if test="${currentTab == 'index' or currentTab == 'certificate' or currentTab == 'classroom'}">
            <%@ include file="add.jspf" %>
        </c:if>
        <c:choose>
            <c:when test="${empty settings.table.rows}">
                <p class="mt-4 text-sm">設定未完了です。登録されている項目はありません。</p>
            </c:when>
            <c:otherwise>
                <div class="mt-4 overflow-auto rounded-field border border-base-300" tabindex="0" role="region" aria-labelledby="settings-heading">
                    <table class="table table-zebra whitespace-nowrap tabular-nums" data-no-translate>
                        <thead class="text-sm text-base-content"><tr>
                            <c:forEach var="label" items="${settings.table.headers}"><th scope="col"><c:out value="${label}" /></th></c:forEach>
                        </tr></thead>
                        <tbody>
                            <c:forEach var="row" items="${settings.table.rows}">
                                <tr><c:forEach var="cell" items="${row}"><td><c:out value="${cell}" default="未設定" /></td></c:forEach></tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </c:otherwise>
</c:choose>
