@echo off
chcp 65001 >nul
title TIDE 潮牌电商 - 一键启动
echo ============================================
echo   TIDE 潮牌电商推荐系统 一键启动
echo ============================================
echo.

set BACKEND_DIR=%~dp0backend
set FRONTEND_DIR=%~dp0frontend

REM 1. 检查 Nacos 是否已启动
echo [1/4] 检查 Nacos 注册中心...
netstat -an | findstr ":8848" | findstr "LISTENING" >nul 2>&1
if %errorlevel%==0 (
    echo       Nacos 已在运行 (8848)
) else (
    echo       Nacos 未运行，尝试启动 D:\nacos ...
    if exist "D:\nacos\bin\startup.cmd" (
        start "Nacos" cmd /c "cd /d D:\nacos && bin\startup.cmd -m standalone"
        echo       已启动 Nacos，等待就绪...
        timeout /t 20 /nobreak >nul
    ) else (
        echo       [警告] 未找到 D:\nacos，请手动启动 Nacos 后重试
    )
)

REM 2. 启动后端 5 个微服务
echo [2/4] 启动后端微服务...
start "TIDE-网关8080"   cmd /k "cd /d %BACKEND_DIR% && java -jar tide-gateway\target\tide-gateway-1.0.0.jar"
start "TIDE-用户8081"   cmd /k "cd /d %BACKEND_DIR% && java -jar tide-user\target\tide-user-1.0.0.jar"
start "TIDE-商品8082"   cmd /k "cd /d %BACKEND_DIR% && java -jar tide-product\target\tide-product-1.0.0.jar"
start "TIDE-订单8083"   cmd /k "cd /d %BACKEND_DIR% && java -jar tide-order\target\tide-order-1.0.0.jar"
start "TIDE-推荐8084"   cmd /k "cd /d %BACKEND_DIR% && java -jar tide-recommend\target\tide-recommend-1.0.0.jar"
echo       5 个服务窗口已打开，等待启动完成...
timeout /t 30 /nobreak >nul

REM 3. 启动前端
echo [3/4] 启动前端 (Vite)...
start "TIDE-前端5173" cmd /k "cd /d %FRONTEND_DIR% && npm run dev"

REM 4. 打开浏览器
echo [4/4] 打开浏览器...
start http://localhost:5173

echo.
echo 全部启动完成！访问 http://localhost:5173
echo 测试账号: admin / 123456  (zhang / 123456)
echo 关闭时直接关闭各服务窗口即可。
echo ============================================
pause
