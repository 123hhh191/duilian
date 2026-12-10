# 智能诗词对联创作系统

Java 21、Spring Boot、MyBatis、MySQL、Flyway 与 Vue 3。普通用户从 `/login` 登录后可用关键词创作，并在 `/app/publish` 和 `/app/me` 编辑和查看个人作品。管理员从 `/admin/login` 登录并在 `/admin/models` 管理创作模型。广场页面目前展示内置样例。后端健康检查为 `GET /api/v1/health`。

## 本地启动

安装 Java 21、Maven 3.9 和符合 `frontend/package.json` 要求的 Node.js，在 PowerShell 中运行：

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

首次检出时执行 `npm.cmd ci` 安装依赖。后续执行 `npm.cmd run dev` 即可。启动命令会检查后端健康接口，必要时使用 H2 本地配置启动 Spring Boot，确认 8080 可用后再启动 Vite。使用命令输出的网页地址访问 `/app` 或 `/admin`，默认访问 `http://127.0.0.1:5173/app`。按 Ctrl+C 停止本次启动的服务。

H2 数据保留到本次运行结束。启动前设置 `COUPLET_BOOTSTRAP_ADMIN_PASSWORD` 可初始化本地 `root` 管理员。需要固定保存数据时按下文启动 MySQL 后端。

使用已运行的后端时，可设置 `COUPLET_API_TARGET` 为后端地址。执行 `npm.cmd run preview` 单独预览构建产物时，须确保后端已经启动才能访问 API。

## 本地 AI 建议

关键词创作、续写、扩写和赏析使用 DeepSeek 的 `deepseek-flash`，从后端运行环境读取 `DEEPSEEK_API_KEY`。用管理员登录后，在大模型配置页创建并启用 DeepSeek 配置。创作、续写和扩写的候选通过音韵和七要素校验后才显示。扩写接受长短不同的上下联，以较长一联的字数为基准。

本地原型的补齐下联、生成标题和扩写建议仅在 `local` 配置启用。如需使用该原型，启动前设置 `COUPLET_AI_URL`、`COUPLET_AI_MODEL` 和服务需要的 `COUPLET_AI_API_KEY`。

发布页提供补齐下联、生成标题、扩写对联。生成结果需点击「采用建议」才写入草稿。下联及扩写结果检查字数，双音韵和七要素的完整校验按后续创作任务接入。当前建议接口仅在本地运行配置启用。

## 使用 MySQL

默认连接 `jdbc:mysql://127.0.0.1:3306/intelligent_couplet`。在 PowerShell 设置数据库账号和密码后，从项目根目录启动后端。

```powershell
$env:COUPLET_DB_USER = Read-Host 'MySQL user'
$dbPassword = Read-Host 'MySQL password' -AsSecureString
$env:COUPLET_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $dbPassword).Password
Remove-Variable dbPassword
Set-Location backend
mvn.cmd spring-boot:run
```

连接其他数据库时可设置 `COUPLET_DB_URL`。新环境先创建使用 `utf8mb4` 的空库，并授权应用账号执行迁移和读写。Flyway 启动时依次应用公共 V1 和数据库专用的后续迁移。MySQL V3 在作品修订表增加标题和介绍，已有数据可以继续读取。

通过 HTTPS 部署时设置 `COUPLET_COOKIE_SECURE=true`。首次初始化管理员时通过环境配置 `COUPLET_BOOTSTRAP_ADMIN_PASSWORD`，已经初始化过的数据库可省略该变量。

此前通过 `mysql-schema.sql` 手工初始化的数据库已经具备 V2 结构。若该库尚无 `flyway_schema_history`，先核对表结构，再用 `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` 和 `SPRING_FLYWAY_BASELINE_VERSION=2` 做一次基线登记。完成后移除这两个环境变量，后续启动按常规迁移。

`com.coupletstudio.persistence.entity` 包包含 19 张表对应的 Java 记录类，`com.coupletstudio.persistence.mapper` 包包含相应的 MyBatis 接口。`findById` 返回 `Optional`，复合主键按列传参。完整持久层使用 MySQL；H2 配置用于本地应用和接口检查。

## 构建和检查

- 后端在 `backend` 执行 `mvn.cmd clean package`，生成 `target/couplet-studio-0.1.0-SNAPSHOT.jar`。
- 前端在 `frontend` 执行 `npm.cmd run build`，输出到 `dist`。部署时把 `/api/` 代理到后端，并将其余应用路由回落到 `index.html`。
- 后端启动后执行 `Invoke-RestMethod http://127.0.0.1:8080/api/v1/health`，预期数据库健康时返回 `status = UP`。
