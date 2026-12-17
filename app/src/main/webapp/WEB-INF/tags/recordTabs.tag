<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ attribute name="area" required="true" %>
<%@ attribute name="current" required="true" %>
<%-- 同じメニューの中で一覧・入力・個人別を移動する。対象生徒は決め打ちしない。 --%>
<nav class="tabs tabs-border flex-wrap" aria-label="${area == 'attendance' ? '出欠メニュー' : '成績管理'}"
     hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none" hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <c:choose>
    <c:when test="${area == 'attendance'}">
      <c:set var="links" value="${[['classes','授業別入力'],['notices','事前連絡'],['history','出欠履歴・訂正'],
          ['attendance','生徒別の出欠'],['outlook','出席見込み']]}"/>
    </c:when>
    <c:otherwise>
      <c:set var="links" value="${[['index','成績一覧'],['registration','成績登録・訂正'],['grades','生徒別の履修・成績']]}"/>
    </c:otherwise>
  </c:choose>
  <c:forEach var="item" items="${links}">
    <c:set var="key" value="${item[0]}"/>
    <c:choose>
      <c:when test="${key == area}">
        <c:url var="link" value="/app/academic/students"><c:param name="section" value="${area}"/></c:url>
      </c:when>
      <c:when test="${key == 'outlook'}">
        <c:url var="link" value="/app/academic/outlook"/>
      </c:when>
      <c:when test="${area == 'attendance'}">
        <c:url var="link" value="/app/attendance/index">
          <c:param name="tab" value="${key}"/>
          <c:if test="${not empty attendance}">
            <c:param name="date" value="${attendance.filter.date}"/>
            <c:param name="scope" value="${attendance.filter.scope}"/>
            <c:param name="order" value="${attendance.filter.order}"/>
          </c:if>
        </c:url>
      </c:when>
      <c:otherwise>
        <c:url var="link" value="/app/grades/index">
          <c:param name="tab" value="${key}"/>
          <c:forEach var="entry" items="${gradeContext}">
            <c:if test="${entry.key != 'tab' and entry.key != 'page' and !(entry.key == 'term' and filters.term == 3)
                  and !(entry.key == 'state' and (filters.state == 'UNAVAILABLE' or filters.state == 'INCOMPLETE'))}">
              <c:param name="${entry.key}" value="${entry.value}"/>
            </c:if>
          </c:forEach>
        </c:url>
      </c:otherwise>
    </c:choose>
    <a class="tab min-h-11 ${current == key ? 'tab-active' : ''}" aria-current="${current == key ? 'page' : 'false'}"
       href="<c:out value='${link}'/>"><c:out value="${item[1]}"/></a>
  </c:forEach>
</nav>
