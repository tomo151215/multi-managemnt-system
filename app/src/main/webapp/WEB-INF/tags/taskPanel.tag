<%@ tag pageEncoding="UTF-8" body-content="scriptless" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ attribute name="id" required="true" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="buttonClass" %>
<%-- 1つの操作とその作業欄を対にする。id は固定文字列または数値IDを付けた固定接頭辞。 --%>
<button type="button" class="btn min-h-11 ${buttonClass}" data-dialog="${id}"
        aria-controls="${id}" aria-haspopup="dialog"><c:out value="${title}"/></button>
<ui:panel id="${id}" title="${title}">
    <jsp:doBody/>
</ui:panel>
