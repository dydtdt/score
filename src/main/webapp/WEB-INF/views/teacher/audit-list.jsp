<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<c:set var="pageTitle" value="成绩变更记录"/>
<c:set var="pageHint" value="业务规则：成绩的新增 / 修改 / 清空都会留下操作人与修改前后的值，可追溯到人"/>
<c:set var="active" value="audit"/>
<%@ include file="../common/header.jsp" %>

<div class="card">
    <div class="card-header">
        <div>
            <h3>审计日志</h3>
            <div class="desc">共 ${page.total} 条记录，按时间倒序（最新在前）</div>
        </div>
        <a class="btn btn-ghost btn-sm" href="${ctx}/teacher/scores">去成绩录入</a>
    </div>

    <form class="filter-bar" method="get" action="${ctx}/teacher/audit">
        <div class="form-group grow">
            <label for="keyword">关键字</label>
            <input type="search" id="keyword" name="keyword" value="<c:out value='${keyword}'/>"
                   placeholder="按学号 / 姓名 / 操作人 / 课程名搜索">
        </div>
        <button class="btn btn-primary" type="submit">查询</button>
        <a class="btn btn-ghost" href="${ctx}/teacher/audit">重置</a>
    </form>

    <c:choose>
        <c:when test="${page.total == 0}">
            <div class="empty">
                <div class="icon">🕘</div>
                <p>还没有成绩变更记录</p>
                <p class="hint-line">去「成绩录入」保存一次成绩，这里就会出现审计记录</p>
            </div>
        </c:when>
        <c:otherwise>
            <div class="table-wrap">
                <table class="data">
                    <thead>
                    <tr>
                        <th style="width:60px;">序号</th>
                        <th>操作时间</th>
                        <th>学号</th>
                        <th>姓名</th>
                        <th>班级</th>
                        <th>课程</th>
                        <th class="center">动作</th>
                        <th class="center">修改前</th>
                        <th class="center">修改后</th>
                        <th>操作人</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach items="${page.list}" var="a" varStatus="st">
                        <tr>
                            <td class="muted">${page.offset + st.index + 1}</td>
                            <td class="mono nowrap">${a.operateTime}</td>
                            <td class="mono"><c:out value="${a.sno}"/></td>
                            <td><c:out value="${a.sname}"/></td>
                            <td><c:out value="${a.className}"/></td>
                            <td><c:out value="${a.cname}"/></td>
                            <td class="center">
                                <span class="badge ${a.action == 'CREATE' ? 'badge-pass' : (a.action == 'UPDATE' ? 'badge-warn' : 'badge-fail')}">
                                    <c:out value="${a.actionText}"/>
                                </span>
                            </td>
                            <td class="center mono">${a.oldScoreText}</td>
                            <td class="center mono"><b>${a.newScoreText}</b></td>
                            <td><c:out value="${a.operatorName}"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </div>

            <div class="pagination">
                <div>第 ${page.pageNum} / ${page.totalPages} 页，共 ${page.total} 条</div>
                <div class="pages">
                    <c:url var="prevUrl" value="/teacher/audit">
                        <c:param name="keyword" value="${keyword}"/>
                        <c:param name="page" value="${page.prevPage}"/>
                    </c:url>
                    <c:url var="nextUrl" value="/teacher/audit">
                        <c:param name="keyword" value="${keyword}"/>
                        <c:param name="page" value="${page.nextPage}"/>
                    </c:url>
                    <c:choose>
                        <c:when test="${page.hasPrev}"><a href="${prevUrl}">上一页</a></c:when>
                        <c:otherwise><span class="disabled">上一页</span></c:otherwise>
                    </c:choose>
                    <span class="current">${page.pageNum}</span>
                    <c:choose>
                        <c:when test="${page.hasNext}"><a href="${nextUrl}">下一页</a></c:when>
                        <c:otherwise><span class="disabled">下一页</span></c:otherwise>
                    </c:choose>
                </div>
            </div>
        </c:otherwise>
    </c:choose>
</div>

<%@ include file="../common/footer.jsp" %>
