<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="attendanceUrl" value="/app/attendance/index"/>
<c:set var="f" value="${attendance.filter}"/>
<c:set var="names" value="${{'classes':'授業別入力','notices':'事前連絡','history':'出欠履歴・訂正'}}"/>
<c:set var="labels" value="${{'PRESENT':'出席','ABSENT':'欠席','LATE':'遅刻','EARLY':'早退','EXCUSED':'公欠'}}"/>
<c:set var="kinds" value="${{'OPEN':'開校','CLOSED':'休校','HOLIDAY':'休日','VACATION':'長期休暇','UNSET':'日程未設定'}}"/>
<c:choose>
  <c:when test="${not empty formError}">
    <p role="alert" class="alert alert-error alert-soft mb-5"><c:out value="${formError}"/></p>
    <a class="btn" href="${attendanceUrl}">出欠管理へ戻る</a>
  </c:when>
  <c:otherwise>
    <div class="space-y-5" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none"
         hx-push-url="true" hx-sync="#dashboard-menu:replace">
      <nav aria-label="出欠メニュー" class="tabs tabs-border flex-wrap">
        <c:forEach var="key" items="${['classes','notices','history']}">
          <a class="tab px-2 font-bold sm:px-4 ${f.tab == key ? 'tab-active' : ''}"
             aria-current="${f.tab == key ? 'page' : 'false'}" href="${attendanceUrl}?tab=${key}&amp;date=${f.date}&amp;scope=${f.scope}">${names[key]}</a>
        </c:forEach>
        <a class="tab px-2 font-bold sm:px-4" href="<c:url value='/app/academic/students'/>?section=attendance">生徒別の出欠</a>
        <a class="tab px-2 font-bold sm:px-4" href="<c:url value='/app/academic/outlook'/>">出席見込み</a>
      </nav>
      <c:if test="${not empty message}"><p role="status" class="alert alert-success alert-soft"><c:out value="${message}"/></p></c:if>
      <c:if test="${empty attendance.entries}">
        <form method="get" action="${attendanceUrl}" class="flex flex-wrap items-end gap-3 text-sm">
          <input type="hidden" name="tab" value="${f.tab}">
          <label class="font-semibold">対象日
            <input type="date" name="date" class="input mt-1 block w-auto" value="${f.date}" min="1000-04-01" max="9999-03-31" required>
          </label>
          <c:if test="${f.tab != 'notices'}">
            <label class="font-semibold">対象授業
              <select class="select mt-1 block w-auto" name="scope">
                <option value="mine" ${f.scope == 'mine' ? 'selected' : ''}>自分の担当</option>
                <option value="all" ${f.scope == 'all' ? 'selected' : ''}>全コース</option>
              </select>
            </label>
            <label class="font-semibold">並び順
              <select class="select mt-1 block w-auto" name="order">
                <option value="time">開始時刻順</option>
                <option value="course" ${f.order == 'course' ? 'selected' : ''}>コース順</option>
              </select>
            </label>
          </c:if>
          <label class="min-w-0 font-semibold">${f.tab == 'notices' ? '学籍番号・氏名' : '科目・クラス・教員・教室'}
            <input type="search" class="input mt-1 block w-full" name="q" value="<c:out value='${f.query}'/>">
          </label>
          <button class="btn" type="submit">検索</button>
        </form>
      </c:if>
      <h2 class="flex flex-wrap items-center gap-3 text-lg font-bold tabular-nums">
        <time datetime="${f.date}">${f.date}</time>
        <span class="text-sm text-base-content/75">${attendance.getSchoolYear()}年度　${kinds[attendance.dayKind]}</span>
      </h2>
      <c:choose>
        <c:when test="${f.tab == 'notices'}"><%@ include file="notices.jspf" %></c:when>
        <c:when test="${not empty attendance.entries}"><%@ include file="entry.jspf" %></c:when>
        <c:otherwise><%@ include file="lessons.jspf" %></c:otherwise>
      </c:choose>
    </div>
  </c:otherwise>
</c:choose>
