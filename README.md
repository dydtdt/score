# 班级学生成绩管理系统（grade-manager）

> JavaEE8 课程个人项目 · 教师录入成绩 / 学生查询成绩 / 自动统计平均分与及格率 / 成绩变更可追溯

- 作者：**韦黄宇** ｜ 学号：**24110741003** ｜ 班级：**24 软件工程 1 班**
- 课程：《JavaEE》｜ 项目类型：个人项目（配对部署见下文「配对部署验证」）

---

## 一、技术栈（技术基线，不可升降级）

| 层次 | 选型 | 说明 |
| --- | --- | --- |
| 语言 / 运行时 | **Java 8** | `pom.xml` 中 `source/target` 固定 1.8 |
| Web 规范 | **JavaEE 8**（`javax.servlet.*`） | Servlet 4.0 / JSP 2.3 / JSTL 1.2 |
| Web 容器 | **Tomcat 9**（9.0.x） | ❌ 不使用 Tomcat 10+，❌ 不允许出现 `jakarta.*` 包名 |
| 构建 | **Maven** 3.8+ | `war` 打包，产物 `target/grade-manager.war` |
| 持久层 | **JDBC + DAO 分层** | `PreparedStatement` 防注入、try-with-resources 关资源 |
| 数据库 | **MySQL 8** | 库名 `grade_db`，字符集 `utf8mb4` |
| 视图 | JSP + JSTL/EL | 全部置于 `/WEB-INF/views`，禁止 JSP 里写 Java 脚本 |
| 前端 | 原生 HTML + 手写 CSS | 无框架、无 CDN 依赖 |

> ⚠️ 版本冲突说明：本项目在开发中**拒绝过一次 AI 建议**。当时 AI 助手建议"升级到 Tomcat 10 +
> `jakarta.servlet.*`"，与课程固定基线冲突，已拒绝并改回 `javax.servlet.*`，详见实验四报告中的
> 「AI 建议 vs JavaEE8 基线」冲突记录表。

---

## 二、核心功能

### 教师端

| 模块 | 功能 |
| --- | --- |
| 工作台 | 学生数、课程数、成绩记录数、总体平均分、总体及格率；班级/课程概览（及格率进度条） |
| 学生管理 | 分页查询、按学号/姓名搜索、按班级筛选、新增/修改/删除（级联清理成绩与账号） |
| 课程管理 | 课程增删改查；已录成绩的课程禁止删除（防误删历史数据） |
| 成绩录入 | 「课程 + 班级」整班批量录入；留空＝清空；0~100 校验；非法输入跳过并提示 |
| 统计分析 | 课程平均分/及格率/最高最低分、班级对比、学生综合排名 |
| **变更记录** | **审计日志**：每次成绩新增/修改/清空都记录操作人、修改前后分数、时间 |

### 学生端

| 模块 | 功能 |
| --- | --- |
| 我的成绩 | 本人各科成绩、及格标记、平均分、及格率、班级排名 |
| 成绩变更追溯 | 可查看自己成绩最近 5 条变更记录（谁、何时、从多少改到多少） |

### 关键业务规则（不是纯 CRUD）

1. **成绩修改留痕**：任何成绩写入都会往 `t_score_audit` 插入一条记录（`CREATE/UPDATE/DELETE`），
   记录 `operator_name`、`old_score`、`new_score`、`operate_time`；分数没有变化时不产生记录。
   规则实现在 `ScoreService.saveBatch()`，页面在 `/teacher/audit`。
2. **课程删除保护**：课程下已有成绩时拒绝删除，避免误删历史数据（`CourseService.delete()`）。
3. **越权访问拦截**：`AuthFilter` 保证学生访问 `/teacher/**` 被打回、教师访问 `/student/**` 被打回。
4. **成绩合法性**：0~100、最多两位小数，非法输入跳过并回显提示。

---

## 三、目录结构

```
grade-manager/
├── pom.xml                      Maven（war，锁定 Java 8）
├── README.md                    本文件
├── DEPLOY.md                    ★ 部署手册（从零复现，含故障分支）
├── Dockerfile                   多阶段构建（maven:jdk8 → tomcat:9.0-jdk8）
├── docker-compose.yml           MySQL 8 + 应用一键启动
├── .dockerignore
└── src/main/
    ├── java/com/grade/
    │   ├── model/     User / Student / Course / ScoreRow / ScoreAudit
    │   │              CourseStat / ClassStat / StudentStat / Overview
    │   ├── dao/       UserDao / StudentDao / CourseDao / ScoreDao / ScoreAuditDao
    │   ├── service/   AuthService / StudentService / CourseService / ScoreService / StatService
    │   ├── web/       BaseServlet / Login / Logout / Dashboard / Student / Course
    │   │              Score / Stat / MyScore / Audit / Hello / Health
    │   ├── filter/    EncodingFilter（UTF-8）、AuthFilter（登录 + 角色隔离）
    │   ├── listener/  AppContextListener（启动初始化数据库）
    │   └── util/      DbUtil（配置外置）/ PasswordUtil / Page / NumFmt / DataAccessException
    ├── resources/
    │   ├── db.properties           连接配置（占位符，无明文密码）
    │   └── db/schema.sql, data.sql 建表 / 演示数据（启动时幂等执行）
    └── webapp/
        ├── index.jsp
        ├── css/style.css
        └── WEB-INF/
            ├── web.xml
            └── views/  login.jsp, teacher/*, student/*, error.jsp, common/*
```

---

## 四、本地开发启动

```bash
# 1) 建库（MySQL 8，字符集必须 utf8mb4）
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS grade_db DEFAULT CHARACTER SET utf8mb4;"

# 2) 注入数据库密码（不进仓库）
set GRADE_DB_PASSWORD=你的密码          # Windows cmd
$env:GRADE_DB_PASSWORD="你的密码"       # PowerShell

# 3) 打包
mvn clean package -DskipTests

# 4) 部署到 Tomcat 9（见 DEPLOY.md 第 4 节三种方式）
```

IDEA 方式：`Open → pom.xml` → SDK 选 1.8 → Tomcat Server(Local) → 部署
`grade-manager:war exploded` → Application context 填 `/grade-manager` → 运行。

访问 <http://localhost:8080/grade-manager/>，健康检查
<http://localhost:8080/grade-manager/health>，Servlet 生命周期演示
<http://localhost:8080/grade-manager/hello?name=韦黄宇>。

### 演示账号

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 教师 | `admin` | `teacher123` |
| 学生 | `210101` ~ `210108`、`210201` ~ `210208` | `123456` |

---

## 五、部署方式

**完整部署步骤、命令、验证方式与故障排查见 [DEPLOY.md](DEPLOY.md)**，支持三种方式：

| 方式 | 适用场景 |
| --- | --- |
| IDEA + Tomcat 9 | 本地开发调试 |
| 手动把 `grade-manager.war` 放进 `webapps` | 脱离 IDE 验证（实验五要求） |
| `docker compose up -d --build` | 一键起 MySQL 8 + 应用，交付验收 |

配置外置：数据库 URL / 用户 / 密码通过 `GRADE_DB_*` 环境变量或 JVM 参数注入，
仓库内**不含任何明文密码**。

---

## 六、配对部署验证

**搭档**：何远毅（学号 24110741017）
**搭档仓库**：<https://github.com/050316-max/develop>（public，main 分支；项目为「校园实验设备借用平台 labkb」）

| 项目 | 状态 | 证据 / 说明 |
| --- | --- | --- |
| 我方部署搭档项目 | **成功**（2026-12-01） | 对方仓库仍为空，改用其提供的源码包；全新目录 `D:\labkb-deploy-test` → `build.ps1`（JDK 25，55 个 .java → 62 class，labkb.war 2.56MB）→ Tomcat 11.0.20 独立实例（8091）→ `/labkb/api/health` 返回 `db=up, dbCheck=1` → admin/123456 登录成功；详见实验六第五、六节 |
| 搭档部署我方项目 | **未成功（环境不匹配）** | 对方在其 Windows 11 + **Tomcat 11.0.22** + JDK 25 + MySQL 9.7 环境中按 DEPLOY.md 尝试：`mvn package` 成功（grade-manager.war 约 4.4MB），但 Tomcat 11 只提供 `jakarta.servlet`，启动即报 `NoClassDefFoundError: javax/servlet/ServletContextListener`，`/grade-manager/health` 返回 404，且未创建 `grade_db`；对方已出具《部署验收记录》。该结果恰好印证本课程基线（javax / Tomcat 9 / JDK 8）的必要性 |
| 本项目在本机的陌生视角自测 | **成功** | 全新目录 clone → mvn package → 独立 CATALINA_BASE 启动 → /health 返回 status=UP、database=UP（仅作过渡证据，不冒充对方结果） |
| 可复现性评分（1—5） | **4 / 5** | 其 README + docs/04-部署与演示.md 信息齐全（版本要求、三种部署方式、`-Dlab.*` 参数、H2 位置）；扣 1 分因端口写死 8080、且代码未推 GitHub、未标注与课程基线（javax/Tomcat9/JDK8）的差异 |

> 结论（2026-12-01）：我方已在 Tomcat 11.0.20 + JDK 25 环境中成功部署对方项目；对方在我方仓库上的部署因容器命名空间不匹配（jakarta vs javax）未成功，详见实验七第十二节的验收记录。

---

## 七、提交与工程约定

- 每个功能一个独立 commit，提交信息描述"改了什么、为什么"；
- 不提交 `target/`、`.idea/`、`*.iml`、数据库密码；
- 代码分层：**Servlet（控制）→ Service（业务/校验/审计）→ DAO（JDBC）→ MySQL**，JSP 只做展示；
- 所有 SQL 使用 `PreparedStatement`，所有连接使用 try-with-resources；
- 中文编码链路：`EncodingFilter`（请求/响应）→ 每个 JSP 的 `pageEncoding` → `web.xml` 的
  `<jsp-config><page-encoding>UTF-8</page-encoding></jsp-config>`（含被静态包含的片段）。

---

## 八、实验报告

`docs/实验报告/` 下按课程要求的《实验作业格式》（表格式：姓名/学号、课程名称/班级、日期/得分、题目或任务、解答及实验步骤、附上代码文件）提交实验一 ~ 实验八共 8 份 Word 报告：

| 文件 | 内容 |
| --- | --- |
| 实验一_JavaEE8开发环境搭建与Servlet基础.docx | 环境版本、pom 依赖与 scope、/hello 生命周期、两种部署方式、错误排查 |
| 实验二_JSP Servlet MVC与JDBC CRUD实践.docx | 分层路径、DDL 与测试数据、DAO/Service 代码、两次排错 |
| 实验三_会话过滤器JSTL与分层重构.docx | Session/Filter、JSTL 改造 3 处、分层重构、选题意向表 |
| 实验四_AI辅助编程入门与正式选题.docx | AI 四段证据、AI 建议 vs JavaEE8 基线冲突表、选题登记、提交记录 |
| 实验五_核心业务闭环与首次外部部署.docx | 审计业务规则、AI 三层审查、命令级部署、/health 证据 |
| 实验六_配对编程与搭档项目首次部署.docx | clone 复现、预判卡点对照、DEPLOY 评分（搭档待补） |
| 实验七_双向部署确认与个人项目部署加固.docx | 配置外置、健康检查、工件清单、部署决策说明 |
| 实验八_GitHub最终提交与课程总结.docx | 仓库检查清单、AI 使用总结、配对部署反思 |

## 九、常见问题

见 [DEPLOY.md 第 7 节「故障分支」](DEPLOY.md#7-故障分支部署时真的会遇到的)，覆盖：
端口冲突、数据库连接失败、库不存在、Tomcat 版本不对、WAR 未解压、上下文路径错误、
`jakarta.servlet` 报错、中文乱码、驱动缺失、审计表缺失等 10 类问题。
