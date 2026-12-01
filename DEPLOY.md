# DEPLOY.md —— 班级学生成绩管理系统部署手册

> 目标：**一个没有参与开发的人**，照着本文档从上到下执行，就能在 10 分钟内把系统跑起来并验证通过。
> 技术基线：**JavaEE8（`javax.*`）+ Tomcat 9 + JDK 8 + Maven 3.8+ + MySQL 8**。
> ⚠️ 不要用 Tomcat 10/11，不要引入 `jakarta.*`，本项目不使用 Jakarta EE 9+。

---

## 0. 环境前提

| 组件 | 版本要求 | 检查命令 |
| --- | --- | --- |
| JDK | **1.8**（8u202 也可） | `java -version` |
| Maven | 3.8+ | `mvn -v` |
| MySQL | **8.0+** | `mysql --version`（或 Docker 提供） |
| Tomcat | **9.0.x** | 解压目录下 `bin/version.bat` |
| 端口 | 8080（应用）、3306（MySQL） | `netstat -ano \| findstr :8080` |

### 0.1 一键自检（强烈建议先跑）

`at
tools\check-env.bat
`

它会在你丢 WAR 之前检查 5 件事，任何一项 [FAIL] 都不要继续往下做：

1. `JAVA_HOME` 是否有 java（有 javac 才能自己构建）；
2. **`%CATALINA_HOME%\lib\servlet-api.jar` 里是否含 `javax/servlet`**——这是最容易踩的坑：
   Tomcat 10/11 只提供 `jakarta.servlet`，本 WAR 放上去会立刻报
   `NoClassDefFoundError: javax/servlet/ServletContextListener`，页面 404；
3. `target\grade-manager.war` 是否已构建；
4. 3306 是否在监听；
5. 提醒建库与注入账号密码。

容器方式（推荐给"零环境"的验收人）：只需 **Docker Desktop**，其余全部由镜像提供。

---

## 1. 数据库初始化

### 方式 A：已有 MySQL 8

```sql
-- 1) 建库（必须 utf8mb4，否则中文会乱码）
CREATE DATABASE IF NOT EXISTS grade_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

-- 2) 建表 + 演示数据（二选一）
--    ① 手工执行脚本：
--    mysql -uroot -p grade_db < src/main/resources/db/schema.sql
--    mysql -uroot -p grade_db < src/main/resources/db/data.sql
--    ② 什么都不做：应用启动时 db.autoInit=true 会自动建表并导入演示数据
```

### 方式 B：Docker 起 MySQL（与方式 C 一起用，见 `docker-compose.yml`）

`docker-compose.yml` 已把 `schema.sql`、`data.sql` 挂载到 `/docker-entrypoint-initdb.d/`，
容器**首次**启动自动建库建表灌数据，无需手工执行 SQL。

---

## 2. 配置数据库连接（配置外置）

项目**不在仓库里存密码**：`src/main/resources/db.properties` 里写的是占位符

```properties
db.url=${GRADE_DB_URL:jdbc:mysql://127.0.0.1:3306/grade_db?...}
db.username=${GRADE_DB_USER:root}
db.password=${GRADE_DB_PASSWORD:}
```

解析顺序：**JVM 系统属性 → 环境变量 → `:` 后面的默认值**。三种注入方式任选：

```powershell
# Windows PowerShell（当前窗口生效）
$env:GRADE_DB_URL="jdbc:mysql://127.0.0.1:3306/grade_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:GRADE_DB_USER="root"
$env:GRADE_DB_PASSWORD="你的密码"
```

```bash
# Linux / macOS
export GRADE_DB_URL="jdbc:mysql://127.0.0.1:3306/grade_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
export GRADE_DB_USER=root
export GRADE_DB_PASSWORD='你的密码'
```

Tomcat 里也可以写进 `bin/setenv.bat`（Windows）或 `bin/setenv.sh`：

```bat
set "GRADE_DB_PASSWORD=你的密码"
set "CATALINA_OPTS=%CATALINA_OPTS% -Dfile.encoding=UTF-8"
```

### 本机私有覆盖（可选，本地开发最省事）

不想每次在 IDE 运行配置里配环境变量时，可以在 `src/main/resources/` 下新建
**`db-local.properties`**（该文件已在 `.gitignore` 中排除，**不会进仓库**），只写要覆盖的项：

```properties
db.password=你的密码
```

启动顺序：`db-local.properties` 覆盖 `db.properties` 模板 → 再做 `${环境变量:默认值}` 解析。
`/health` 里的 `"localConfigOverride": true` 表示已加载该文件。

> 部署到服务器时仍建议用环境变量，`db-local.properties` 只用于本机开发。

---

## 3. 构建

```bash
# 项目根目录执行
mvn clean package -DskipTests

# 产物：target/grade-manager.war
```

> 若报「无效的目标发行版: 24」，是机器上 Maven 全局 `settings.xml` 里有 JDK 配置把
> `maven.compiler.target` 顶掉了。本项目 `pom.xml` 已把 `maven-compiler-plugin` 的
> `source/target` 写死为 1.8；仍报错时在 IDEA 的 Maven 面板取消该 profile，或把模块
> Language level 设为 8。

---

## 4. 启动

### 方式 A：IDEA + Tomcat 9（开发调试）

1. `File → Open` 选择 `pom.xml`，`Project SDK` 选 **1.8**；
2. `Run → Edit Configurations → + → Tomcat Server → Local`，Application server 指向 Tomcat 9 目录；
3. `Deployment → + → Artifact → grade-manager:war exploded`；
4. `Application context` 填 **`/grade-manager`**；
5. 运行，访问 <http://localhost:8080/grade-manager/>。

### 方式 B：手动丢 WAR（最贴近生产，验收用这个）

```bash
# 1) 停掉旧实例、清掉旧部署
#    删除 <TOMCAT>/webapps/grade-manager 与 grade-manager.war

# 2) 复制新 WAR
copy target\grade-manager.war  D:\apache-tomcat-9.0.122\webapps\

# 3) 启动
D:\apache-tomcat-9.0.122\bin\startup.bat

# 4) 验证（见第 5 节）
```

### 方式 C：Docker Compose（一键 MySQL + 应用）

```bash
docker compose up -d --build

# 查看状态
docker compose ps
docker compose logs -f app | findstr /i "启动完成"
```

访问 <http://localhost:8080/grade-manager/>。
数据库在容器内 `mysql:3306`，宿主机映射 **3307**（避免与本机 3306 冲突）。

```bash
docker compose down          # 停止
docker compose down -v       # 停止并清空数据卷（重新初始化演示数据）
```

---

## 5. 验证访问（部署成功的判定标准）

| 检查项 | 命令 / 地址 | 期望结果 |
| --- | --- | --- |
| 健康检查 | `curl http://localhost:8080/grade-manager/health` | `"status": "UP"`、`"database": "UP"`，HTTP 200 |
| 生命周期演示 | <http://localhost:8080/grade-manager/hello?name=韦黄宇> | 页面显示服务器时间与自定义信息 |
| 登录页 | <http://localhost:8080/grade-manager/login> | 正常显示，无乱码 |
| 教师登录 | `admin` / `teacher123` | 进入工作台，统计数字正常 |
| 学生登录 | `210101` / `123456` | 只看到本人成绩 |
| 审计规则 | 教师改一个成绩 → 打开「变更记录」 | 出现一条带操作人、修改前后分数的记录 |

`/health` 返回 503 说明数据库连不上，先查第 7 节的「数据库连接失败」。

---

## 6. 目录与工件清单

| 工件 | 路径 |
| --- | --- |
| 构建文件 | `pom.xml` |
| 部署手册 | `DEPLOY.md`（本文件） |
| 镜像定义 | `Dockerfile` |
| 一键编排 | `docker-compose.yml` |
| 数据库建表 | `src/main/resources/db/schema.sql` |
| 演示数据 | `src/main/resources/db/data.sql` |
| 连接配置模板 | `src/main/resources/db.properties`（占位符，无明文密码） |
| 健康检查 | `/health`（`com.grade.web.HealthServlet`） |
| Servlet 演示 | `/hello`（`com.grade.web.HelloServlet`） |

---

## 7. 故障分支（部署时真的会遇到的）

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `Address localhost:8080 is already in use` | 端口被占用 | 停掉占用的进程，或改 `conf/server.xml` 的 `<Connector port>` / IDEA 的 HTTP port |
| `/health` 返回 503，日志有 `Access denied for user` | 密码错或未注入环境变量 | 检查 `GRADE_DB_PASSWORD`；确认 MySQL 用户权限 |
| `Unknown database 'grade_db'` | 库没建 | 执行第 1 节的 `CREATE DATABASE`，或改用 `docker compose` |
| `Communications link failure` / `Connection refused` | MySQL 没启动或端口不对 | `netstat -ano \| findstr :3306`；Docker 方式用 `3307` |
| 页面 404、`webapps` 里看不到应用 | WAR 未解压/上下文路径不同 | 看 `<TOMCAT>/logs/catalina.*.log`；确认访问路径为 `/grade-manager/` |
| 报 `jakarta.servlet.*` 找不到 | 用了 Tomcat 10/11 | 换回 **Tomcat 9.0.x**（本项目是 `javax.servlet`） |
| 启动失败、日志 `NoClassDefFoundError: javax/servlet/ServletContextListener`，`/health` 返回 **404** | 同上：容器是 Tomcat 10/11（只有 jakarta 实现），上下文 `Context[/grade-manager]` 启动失败 | 换 Tomcat 9.0.x；先用 `tools\check-env.bat` 的第 2 项确认 `servlet-api.jar` 是否含 `javax/servlet` |
| 页面中文乱码 | 数据库字符集不是 utf8mb4 | 重建库时指定 `utf8mb4`；JSP 已用 `<jsp-config>` 统一 UTF-8 |
| `ClassNotFoundException: com.mysql.cj.jdbc.Driver` | 驱动没打进 WAR | 确认 `pom.xml` 有 `mysql-connector-java`，重新 `mvn clean package` |
| 修改成绩后「变更记录」为空 | 数据库缺少 `t_score_audit` 表 | 重新执行 `schema.sql`，或删库让 `db.autoInit` 重建 |

---

## 8. 重置演示数据

```bash
# 手工方式：删表重建
mysql -uroot -p -e "DROP DATABASE grade_db; CREATE DATABASE grade_db DEFAULT CHARACTER SET utf8mb4;"
# 然后重启应用（autoInit=true 会自动建表 + 导入演示数据）

# Docker 方式
docker compose down -v && docker compose up -d
```
