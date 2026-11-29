package com.grade.web;

import com.grade.util.DbUtil;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查端点（实验七「部署加固」要求）。
 * <p>
 * 返回一段 JSON，内容包括：应用状态、Java/容器版本、数据库连通性、JDBC 驱动与连接串。
 * 便于部署后一条命令确认服务是否真正可用：
 * <pre>
 *   curl http://localhost:8080/grade-manager/health
 * </pre>
 * 数据库不可用时返回 HTTP 503。
 */
public class HealthServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final long START_TIME = System.currentTimeMillis();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        boolean dbUp = DbUtil.ping();
        long uptime = (System.currentTimeMillis() - START_TIME) / 1000;

        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("status", dbUp ? "UP" : "DOWN");
        data.put("app", "grade-manager");
        data.put("version", "1.0.0");
        data.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        data.put("uptimeSeconds", Long.valueOf(uptime));
        data.put("javaVersion", System.getProperty("java.version"));
        data.put("javaVendor", System.getProperty("java.vendor"));
        data.put("servletVersion", getServletContext().getMajorVersion() + "."
                + getServletContext().getMinorVersion() + " (javax.servlet)");
        data.put("container", getServletContext().getServerInfo());
        data.put("database", dbUp ? "UP" : "DOWN");
        data.put("jdbcDriver", DbUtil.getDriver());
        data.put("jdbcUrl", DbUtil.getUrl());
        data.put("autoInit", Boolean.valueOf(DbUtil.isAutoInit()));
        data.put("localConfigOverride", Boolean.valueOf(DbUtil.isLocalOverride()));
        data.put("contextPath", req.getContextPath().isEmpty() ? "/" : req.getContextPath());

        resp.setContentType("application/json;charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");
        resp.setStatus(dbUp ? HttpServletResponse.SC_OK : HttpServletResponse.SC_SERVICE_UNAVAILABLE);

        PrintWriter out = resp.getWriter();
        out.print(toJson(data));
        out.flush();
    }

    /** 极简 JSON 输出，避免为健康检查再引入 JSON 库 */
    private String toJson(Map<String, Object> data) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        int i = 0;
        for (Map.Entry<String, Object> e : data.entrySet()) {
            Object v = e.getValue();
            sb.append("  \"").append(e.getKey()).append("\": ");
            if (v instanceof Boolean || v instanceof Number) {
                sb.append(v);
            } else {
                sb.append('"').append(escape(String.valueOf(v))).append('"');
            }
            if (++i < data.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        sb.append("}\n");
        return sb.toString();
    }

    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
