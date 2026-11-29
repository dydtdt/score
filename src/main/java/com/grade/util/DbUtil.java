package com.grade.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 数据库工具类（技术基线：MySQL 8）。
 * <p>
 * 职责：
 * <ol>
 *   <li>从 classpath 的 db.properties 读取连接参数，并把 <code>${名称:默认值}</code>
 *       占位符解析成「系统属性 → 环境变量 → 默认值」的实际值，实现配置外置；</li>
 *   <li>对外提供 {@link #getConnection()} 与健康检查 {@link #ping()}；</li>
 *   <li>应用启动时按需执行建表脚本与演示数据脚本（幂等，不会重复导入）。</li>
 * </ol>
 */
public final class DbUtil {

    private static final String CONFIG_FILE = "db.properties";
    /** 可选的本机私有覆盖文件（已在 .gitignore 中排除，绝不进仓库），用于本地填密码 */
    private static final String LOCAL_CONFIG_FILE = "db-local.properties";
    private static final String SCHEMA_SCRIPT = "db/schema.sql";
    private static final String DATA_SCRIPT = "db/data.sql";

    /** 匹配 ${NAME} 或 ${NAME:defaultValue} */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_.-]+)(?::([^}]*))?}");

    private static String url;
    private static String username;
    private static String password;
    private static String driver;
    private static boolean autoInit;
    private static boolean localOverride;

    static {
        try {
            loadConfig();
        } catch (Exception e) {
            throw new ExceptionInInitializerError("数据库配置加载失败：" + e.getMessage());
        }
    }

    private DbUtil() {
    }

    private static void loadConfig() throws IOException, ClassNotFoundException {
        Properties props = new Properties();
        try (InputStream in = DbUtil.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (in == null) {
                throw new IOException("classpath 根目录下找不到 " + CONFIG_FILE);
            }
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        // 本机私有覆盖（可选）：存在 db-local.properties 时用它覆盖模板中的值，
        // 方便本地开发直接填密码，同时保证密码不进 Git 仓库。
        try (InputStream in = DbUtil.class.getClassLoader().getResourceAsStream(LOCAL_CONFIG_FILE)) {
            if (in != null) {
                Properties local = new Properties();
                local.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                props.putAll(local);
                localOverride = true;
            }
        }
        driver = resolve(props.getProperty("db.driver", "com.mysql.cj.jdbc.Driver")).trim();
        url = resolve(props.getProperty("db.url", "")).trim();
        username = resolve(props.getProperty("db.username", "root")).trim();
        password = resolve(props.getProperty("db.password", ""));
        autoInit = Boolean.parseBoolean(resolve(props.getProperty("db.autoInit", "true")).trim());
        Class.forName(driver);
    }

    /**
     * 解析 ${NAME:defaultValue}：优先 JVM 系统属性，其次环境变量，最后默认值。
     * 这样数据库密码、连接串、是否初始化都可以用环境变量注入，不必写进仓库。
     */
    private static String resolve(String raw) {
        if (raw == null || raw.indexOf('$') < 0) {
            return raw;
        }
        Matcher m = PLACEHOLDER.matcher(raw);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String name = m.group(1);
            String defaultValue = m.group(2) == null ? "" : m.group(2);
            String value = System.getProperty(name);
            if (value == null || value.isEmpty()) {
                value = System.getenv(name);
            }
            if (value == null || value.isEmpty()) {
                value = defaultValue;
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    /** 健康检查用：能拿到连接且 ping 得通即视为数据库正常 */
    public static boolean ping() {
        try (Connection conn = getConnection()) {
            return conn.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * 应用启动时调用：表不存在则建表；表为空则导入演示数据。
     * 重复启动不会产生任何副作用。
     */
    public static synchronized void initIfNeeded() {
        if (!autoInit) {
            return;
        }
        if (!tableExists("t_student")) {
            runScript(SCHEMA_SCRIPT);
        }
        if (countRows("t_student") == 0) {
            runScript(DATA_SCRIPT);
        }
    }

    /** 供健康检查/日志展示，不包含密码 */
    public static String describe() {
        return driver + " -> " + url + " (user=" + username + ")";
    }

    public static String getDriver() {
        return driver;
    }

    public static String getUrl() {
        return url;
    }

    public static boolean isAutoInit() {
        return autoInit;
    }

    /** 是否加载了本机私有覆盖文件 db-local.properties */
    public static boolean isLocalOverride() {
        return localOverride;
    }

    private static boolean tableExists(String table) {
        try (Connection conn = getConnection();
             ResultSet rs = conn.getMetaData().getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) {
            return rs.next();
        } catch (SQLException e) {
            throw new DataAccessException("检查数据表是否存在失败：" + table, e);
        }
    }

    private static long countRows(String table) {
        try (Connection conn = getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new DataAccessException("统计表行数失败：" + table, e);
        }
    }

    /**
     * 逐个分号执行 SQL 脚本（自动跳过 -- 注释行）。
     */
    private static void runScript(String resource) {
        String script = readResource(resource);
        StringBuilder clean = new StringBuilder();
        for (String line : script.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            clean.append(line).append('\n');
        }
        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            for (String sql : clean.toString().split(";")) {
                if (sql.trim().isEmpty()) {
                    continue;
                }
                st.execute(sql);
            }
        } catch (SQLException e) {
            throw new DataAccessException("执行初始化脚本失败：" + resource, e);
        }
    }

    private static String readResource(String resource) {
        try (InputStream in = DbUtil.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("找不到脚本文件：" + resource);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取脚本文件失败：" + resource, e);
        }
    }
}
