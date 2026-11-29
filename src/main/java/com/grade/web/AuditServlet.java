package com.grade.web;

import com.grade.dao.ScoreAuditDao;
import com.grade.model.ScoreAudit;
import com.grade.util.Page;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * 教师后台：成绩变更记录（审计日志）。
 * <p>对应业务规则「成绩修改必须记录修改人」，任何新增 / 修改 / 清空都会在这里留痕。
 */
public class AuditServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    private final ScoreAuditDao auditDao = new ScoreAuditDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String keyword = trimParam(req, "keyword");
        int pageNum = Page.normalize(trimParam(req, "page"), 1, 1, 100000);
        int pageSize = 15;

        Page<ScoreAudit> page = new Page<ScoreAudit>(pageNum, pageSize);
        page.setTotal(auditDao.count(keyword));
        if (page.getPageNum() > page.getTotalPages()) {
            page.setPageNum(page.getTotalPages());
        }
        List<ScoreAudit> list = auditDao.findPage(keyword, page.getOffset(), pageSize);
        page.setList(list);

        req.setAttribute("page", page);
        req.setAttribute("keyword", keyword);
        req.setAttribute("active", "audit");
        forward(req, resp, "teacher/audit-list.jsp");
    }
}
