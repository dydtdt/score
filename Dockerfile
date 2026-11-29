# =====================================================================
#  班级学生成绩管理系统 —— 多阶段构建
#  技术基线：JavaEE8（javax.*）+ Tomcat 9 + JDK 8 + MySQL 8
#  禁止升级到 Tomcat 10+/Jakarta EE 9+，因此基础镜像锁定 tomcat:9.0-jdk8
# =====================================================================

# ---------- 阶段一：构建 WAR ----------
FROM maven:3.8.8-eclipse-temurin-8 AS build
WORKDIR /build

# 先只拷 pom，利用 Docker 层缓存加速依赖下载
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q -DskipTests package

# ---------- 阶段二：运行 ----------
FROM tomcat:9.0-jdk8-temurin

# 中文日志与响应统一 UTF-8
ENV JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8"

# 清掉官方镜像自带的示例应用，只留本项目
RUN rm -rf /usr/local/tomcat/webapps/*

# context 固定为 /grade-manager，与 IDEA 部署、文档中的访问路径保持一致
COPY --from=build /build/target/grade-manager.war /usr/local/tomcat/webapps/grade-manager.war

# 数据库连接通过环境变量注入（见 DEPLOY.md「配置外置」），镜像内不含任何密码
ENV GRADE_DB_URL="jdbc:mysql://mysql:3306/grade_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true" \
    GRADE_DB_USER="root" \
    GRADE_DB_PASSWORD="" \
    GRADE_DB_AUTO_INIT="true"

EXPOSE 8080
CMD ["catalina.sh", "run"]
