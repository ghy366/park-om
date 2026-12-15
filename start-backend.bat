@echo off
chcp 65001 >nul
title 智慧园区网络运维工单系统 - 后端服务

cd /d "%~dp0backend"

set "JAVA_HOME=F:\JDK\JDK17"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MAVEN_HOME=C:\Users\12642\.m2\wrapper\dists\apache-maven-3.9.16\0daed3be3ebd1c706f0e69e8b07c6b73f5cc4ea3dfce72a8d0ec2e849ca2ddb0"
set "MVN=%MAVEN_HOME%\bin\mvn.cmd"

if not exist "target\park-om.jar" (
    echo [1/2] 未找到 jar 包，开始编译打包...
    call "%MVN%" -B -DskipTests package
    if errorlevel 1 (
        echo.
        echo [错误] 编译失败，请检查 Maven 输出。
        pause
        exit /b 1
    )
)

echo.
echo [2/2] 启动后端服务 http://localhost:8080/api ...
echo       接口文档 http://localhost:8080/api/swagger-ui/index.html
echo.
java -Dfile.encoding=UTF-8 -jar target\park-om.jar --server.port=8080

pause
