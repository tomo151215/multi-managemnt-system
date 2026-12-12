<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<section class="space-y-6">
  <%@ include file="students/filters.jspf" %>
  <%@ include file="students/list.jspf" %>
</section>

<%@ include file="students/detail.jspf" %>
<%@ include file="students/pdf-export.jspf" %>
