@echo off
chcp 65001 >nul
title 智慧园区网络运维工单系统 - 前端服务

cd /d "%~dp0frontend"

if not exist "node_modules" (
    echo [1/2] 首次运行，安装前端依赖...
    call npm install
    if errorlevel 1 (
        echo.
        echo [错误] 依赖安装失败，请检查网络或 npm 源。
        pause
        exit /b 1
    )
)

echo.
echo [2/2] 启动前端 http://localhost:5273 ...
echo.
call npm run dev

pause
