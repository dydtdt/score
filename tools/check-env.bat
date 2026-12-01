@echo off
rem ============================================================
rem  grade-manager 部署前环境自检
rem  用法：双击本文件，或在 cmd 中执行 tools\check-env.bat
rem  判据来自 DEPLOY.md 第 0 节（JavaEE8 / javax.servlet / Tomcat 9 / JDK 8 / MySQL 8）
rem ============================================================
chcp 936>nul
setlocal enabledelayedexpansion
set "FAIL=0"
set "WARN=0"
echo ============================================================
echo   grade-manager 环境自检
echo ============================================================
echo.

echo [1/5] JDK
if not defined JAVA_HOME (
  echo    [FAIL] 未设置 JAVA_HOME
  set /a FAIL+=1
) else (
  if not exist "%JAVA_HOME%\bin\java.exe" (
    echo    [FAIL] %%JAVA_HOME%%\bin\java.exe 不存在：%JAVA_HOME%
    set /a FAIL+=1
  ) else (
    if exist "%JAVA_HOME%\bin\javac.exe" (
      echo    [PASS] JAVA_HOME=%JAVA_HOME% 含 javac
    ) else (
      echo    [WARN] JAVA_HOME=%JAVA_HOME% 只有 JRE 没有 javac，只能运行已构建好的 WAR
      set /a WARN+=1
    )
    for /f "tokens=3" %%v in ('"%JAVA_HOME%\bin\java.exe" -version 2^>^&1 ^| findstr /i "version"') do (
      echo            java 版本: %%v
    )
  )
)

echo.
echo [2/5] Tomcat 命名空间（关键：必须 javax，即 Tomcat 9.0.x）
if not defined CATALINA_HOME (
  echo    [WARN] 未设置 CATALINA_HOME，跳过 Tomcat 检查
  set /a WARN+=1
) else (
  if not exist "%CATALINA_HOME%\lib\servlet-api.jar" (
    echo    [FAIL] %CATALINA_HOME%\lib\servlet-api.jar 不存在，确认 CATALINA_HOME
    set /a FAIL+=1
  ) else (
    findstr /m /c:"javax/servlet/ServletContextListener" "%CATALINA_HOME%\lib\servlet-api.jar" >nul 2>&1
    if errorlevel 1 (
      echo    [FAIL] 该 Tomcat 的 servlet-api.jar 中找不到 javax/servlet —— 说明是 Tomcat 10/11（jakarta 命名空间）
      echo           本 WAR 依赖 javax.servlet，在此容器上必然报：
      echo           NoClassDefFoundError: javax/servlet/ServletContextListener
      echo           请换用 Tomcat 9.0.x
      set /a FAIL+=1
    ) else (
      echo    [PASS] servlet-api.jar 含 javax/servlet，容器命名空间匹配
    )
  )
)

echo.
echo [3/5] WAR 构建产物
if exist "target\grade-manager.war" (
  echo    [PASS] 找到 target\grade-manager.war
) else (
  echo    [WARN] 尚未构建 target\grade-manager.war，先执行：mvn clean package -DskipTests
  set /a WARN+=1
)

echo.
echo [4/5] MySQL 3306 端口
netstat -ano | findstr "LISTENING" | findstr ":3306" >nul 2>&1
if errorlevel 1 (
  echo    [FAIL] 3306 未监听：MySQL 未启动或端口不同
  set /a FAIL+=1
) else (
  echo    [PASS] 3306 已监听
)

echo.
echo [5/5] 数据库 grade_db 与账号（需手动确认一次）
echo    执行：mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS grade_db DEFAULT CHARACTER SET utf8mb4;"
echo    或设置环境变量 GRADE_DB_USER / GRADE_DB_PASSWORD，详见 DEPLOY.md 第 2 节

echo.
echo ============================================================
if %FAIL%==0 (
  echo   结论：通过，可以按 DEPLOY.md 继续部署  ^(warning: %WARN%^)
) else (
  echo   结论：%FAIL% 项不满足，先按上面的 [FAIL] 修复，否则部署必然失败
)
echo ============================================================
echo 按任意键关闭...
pause>nul
