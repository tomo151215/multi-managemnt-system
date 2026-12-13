<%@ tag pageEncoding="UTF-8" body-content="scriptless" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ attribute name="id" required="true" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="show" type="java.lang.Boolean" %>
<dialog id="${id}" class="modal workspace-dialog" aria-labelledby="${id}-heading" ${show ? 'data-open-on-load' : ''}>
  <div class="modal-box">
    <div class="dialog-head">
      <h2 id="${id}-heading"><c:out value="${title}"/></h2>
      <form method="dialog" hx-boost="false"><button class="btn btn-ghost btn-circle text-xl" aria-label="閉じる">×</button></form>
    </div>
    <div class="dialog-body"><jsp:doBody/></div>
  </div>
</dialog>
