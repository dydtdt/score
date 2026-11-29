package com.grade.listener;

import com.grade.util.DbUtil;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 应用启动监听器。
 * <p>
 * 启动时尝试初始化数据库（建表 + 演示数据）；<b>数据库连不上不会让部署失败</b>，
 * 只记录一条明确的错误日志，应用照常启动，具体状态可通过 {@code /health} 查看。
 * 这样「部署成功」与「数据库可用」两件事解耦，排错时不会因为一个 503 连页面都打不开。
 * <p>
 * 停止时主动关闭 MySQL 驱动里的清理线程并注销 JDBC 驱动，避免 Tomcat 热部署时报
 * “IllegalStateException: 此 Web 应用程序实例已停止” 的内存泄漏警告。
 */
public class AppContextListener implements ServletContextListener {

    private static final Logger LOGGER = Logger.getLogger(AppContextListener.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try {
            DbUtil.initIfNeeded();
            LOGGER.info("成绩管理系统启动完成，数据库连接：" + DbUtil.describe());
            sce.getServletContext().log("成绩管理系统启动完成，数据库连接：" + DbUtil.describe());
        } catch (Throwable e) {
            // 不抛出：数据库问题不应导致整个 Web 应用部署失败
            String tip = "数据库初始化失败（应用仍已启动，但数据相关页面不可用）。"
                    + "排查：1) MySQL 是否启动；2) grade_db 是否已创建；"
                    + "3) 连接信息是否注入（GRADE_DB_PASSWORD 环境变量或本机 db-local.properties）；"
                    + "4) 访问 /health 查看 database 字段。原始错误：" + e.getMessage();
            LOGGER.log(Level.SEVERE, tip, e);
            sce.getServletContext().log(tip, e);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // 1) 关闭 MySQL 驱动的 AbandonedConnectionCleanupThread，避免线程持有已停止的 WebApp
        try {
            Class<?> cleanup = Class.forName("com.mysql.cj.jdbc.AbandonedConnectionCleanupThread");
            cleanup.getMethod("checkedShutdown").invoke(null);
            LOGGER.info("MySQL AbandonedConnectionCleanupThread 已关闭");
        } catch (Throwable ignore) {
            // 未使用 MySQL 驱动或版本不支持时忽略
        }

        // 2) 注销由本 WebApp 类加载器加载的 JDBC 驱动，避免类加载器泄漏
        ClassLoader appLoader = getClass().getClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == appLoader) {
                try {
                    DriverManager.deregisterDriver(driver);
                    LOGGER.info("已注销 JDBC 驱动：" + driver.getClass().getName());
                } catch (SQLException e) {
                    LOGGER.log(Level.WARNING, "注销 JDBC 驱动失败", e);
                }
            }
        }
    }
}
