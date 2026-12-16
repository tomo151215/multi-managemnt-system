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
    <c:url var="filteredUrl" value="/app/attendance/index">
      <c:param name="tab" value="${f.tab}"/>
      <c:param name="date" value="${f.date}"/>
      <c:param name="scope" value="${f.scope}"/>
      <c:param name="order" value="${f.order}"/>
      <c:if test="${not empty f.query}"><c:param name="q" value="${f.query}"/></c:if>
    </c:url>
    <div class="staff-attendance workspace-stack" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none"
         hx-push-url="true" hx-sync="#dashboard-menu:replace">
      <nav aria-label="出欠メニュー" class="workspace-head roll-nav">
        <div class="tabs tabs-border">
          <c:forEach var="key" items="${['classes','notices','history']}">
            <a class="tab ${f.tab == key ? 'tab-active' : ''}" aria-current="${f.tab == key ? 'page' : 'false'}"
               href="${attendanceUrl}?tab=${key}&amp;date=${f.date}&amp;scope=${f.scope}&amp;order=${f.order}">${names[key]}</a>
          </c:forEach>
        </div>
        <div class="flex flex-wrap gap-x-4 text-sm font-semibold">
          <a class="link underline-offset-4" href="<c:url value='/app/academic/students'/>?section=attendance">生徒別の出欠</a>
          <a class="link underline-offset-4" href="<c:url value='/app/academic/outlook'/>">出席見込み</a>
        </div>
      </nav>
      <c:if test="${not empty message}"><p role="status" class="ink font-semibold" data-kind="OPEN"><c:out value="${message}"/></p></c:if>
      <c:choose>
        <c:when test="${not empty attendance.entries}"><%@ include file="entry.jspf" %></c:when>
        <c:otherwise>
          <section class="workspace-panel" aria-labelledby="roll-date">
            <header class="workspace-head">
              <h2 id="roll-date"><time datetime="${f.date}">${f.date}</time></h2>
              <p class="flex flex-wrap gap-x-3 text-sm"><span>${attendance.getSchoolYear()}年度</span>
                <strong class="ink" data-kind="${attendance.dayKind}">${kinds[attendance.dayKind]}</strong>
              </p>
            </header>
            <form method="get" action="${attendanceUrl}" class="roll-filters text-sm font-semibold">
              <input type="hidden" name="tab" value="${f.tab}">
              <div>
                <label for="roll-filter-date">対象日</label>
                <input id="roll-filter-date" type="date" name="date" class="input mt-1 block w-full" value="${f.date}" min="1000-04-01" max="9999-03-31" required>
              </div>
              <c:choose>
                <c:when test="${f.tab == 'notices'}">
                  <input type="hidden" name="scope" value="${f.scope}">
                  <input type="hidden" name="order" value="${f.order}">
                </c:when>
                <c:otherwise>
                  <label>対象授業
                    <select class="select mt-1 block w-full" name="scope">
                      <option value="mine" ${f.scope == 'mine' ? 'selected' : ''}>自分の担当</option>
                      <option value="all" ${f.scope == 'all' ? 'selected' : ''}>全コース</option>
                    </select>
                  </label>
                  <label>並び順
                    <select class="select mt-1 block w-full" name="order">
                      <option value="time">開始時刻順</option>
                      <option value="course" ${f.order == 'course' ? 'selected' : ''}>コース順</option>
                    </select>
                  </label>
                </c:otherwise>
              </c:choose>
              <label class="roll-query">${f.tab == 'notices' ? '学籍番号・氏名' : '科目・クラス・教員・教室'}
                <input type="search" class="input mt-1 block w-full" name="q" value="<c:out value='${f.query}'/>">
              </label>
              <button class="btn" type="submit">検索</button>
            </form>
            <c:choose>
              <c:when test="${f.tab == 'notices'}"><%@ include file="notices.jspf" %></c:when>
              <c:otherwise><%@ include file="lessons.jspf" %></c:otherwise>
            </c:choose>
          </section>
        </c:otherwise>
      </c:choose>
    </div>
  </c:otherwise>
</c:choose>
