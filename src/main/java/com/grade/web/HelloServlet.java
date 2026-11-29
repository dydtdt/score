package com.grade.web;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.Logger;

/**
 * 实验一要求的 Servlet 示例：响应 /hello。
 * <p>
 * 演示要点：
 * <ul>
 *   <li>在 {@code init} / {@code service} / {@code destroy} 各写一条日志，观察 Servlet 生命周期；</li>
 *   <li>在 doGet 中接收可选参数 name，返回服务器时间与自定义信息；</li>
 *   <li>显式设置响应内容类型与字符编码，避免中文乱码。</li>
 * </ul>
 */
public class HelloServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER = Logger.getLogger(HelloServlet.class.getName());

    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    private volatile long initTime;

    @Override
    public void init() throws ServletException {
        initTime = System.currentTimeMillis();
        LOGGER.info("[HelloServlet] init() —— 容器创建 Servlet 实例，只执行一次");
        log("init() 执行，实例创建时间：" + TIME_FORMAT.format(new Date(initTime)));
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        LOGGER.info("[HelloServlet] service() —— 每次请求都会进入，方法：" + req.getMethod());
        super.service(req, resp);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        // 1) 先设置内容类型与编码，再输出，避免中文乱码
        resp.setContentType("text/html;charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");

        String name = req.getParameter("name");
        if (name == null || name.trim().isEmpty()) {
            name = "同学";
        }
        long now = System.currentTimeMillis();

        PrintWriter out = resp.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">");
        out.println("<title>/hello · Servlet 生命周期演示</title>");
        out.println("<style>body{font-family:'Microsoft YaHei',sans-serif;background:#f4f6fb;color:#1f2937;"
                + "padding:40px;line-height:1.9}.card{max-width:720px;margin:0 auto;background:#fff;"
                + "border:1px solid #e5e7eb;border-radius:14px;padding:28px 32px;"
                + "box-shadow:0 10px 30px -18px rgba(16,24,40,.3)}h1{font-size:20px;margin:0 0 18px}"
                + "code{background:#eef2ff;color:#3730a3;padding:2px 6px;border-radius:5px}"
                + "li{margin:4px 0}.tip{margin-top:18px;padding:12px 14px;background:#eef2ff;"
                + "border-radius:9px;color:#3730a3;font-size:13px}</style></head><body><div class=\"card\">");
        out.println("<h1>Hello，" + escape(name) + "！</h1>");
        out.println("<p>服务器当前时间：<b>" + TIME_FORMAT.format(new Date(now)) + "</b></p>");
        out.println("<p>自定义信息：这是班级学生成绩管理系统的 <code>/hello</code> 演示 Servlet，"
                + "技术基线为 JavaEE8（<code>javax.servlet.*</code>）+ Tomcat 9 + JDK 8。</p>");
        out.println("<ul>");
        out.println("<li>请求方式：" + req.getMethod() + "</li>");
        out.println("<li>请求路径：" + req.getRequestURI() + "</li>");
        out.println("<li>请求参数 name：" + escape(req.getParameter("name") == null ? "（未传）" : req.getParameter("name")) + "</li>");
        out.println("<li>Servlet 实例已存活：" + ((now - initTime) / 1000) + " 秒（多次刷新不会重新 init）</li>");
        out.println("<li>客户端 IP：" + req.getRemoteAddr() + "</li>");
        out.println("</ul>");
        out.println("<div class=\"tip\">生命周期：init() 只执行一次 → service() 每次请求执行 → "
                + "destroy() 在应用卸载或容器关闭时执行。日志可在 Tomcat 控制台与 logs 目录查看。</div>");
        out.println("</div></body></html>");
    }

    @Override
    public void destroy() {
        LOGGER.info("[HelloServlet] destroy() —— 容器销毁 Servlet 实例，释放资源");
        log("destroy() 执行，实例存活时间：" + ((System.currentTimeMillis() - initTime) / 1000) + " 秒");
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
