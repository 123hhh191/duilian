# 联集 · 智能对联创作系统

联集是一个中文对联创作与分享平台。可以按主题和关键词起稿，让 DeepSeek 补齐下联、扩写或赏析，再选一张生肖底图导出 PNG。作品通过审核后进入广场，读者可以按题材、联式或生肖筛选，关注作者、点赞和评论。

![对联广场展示作品封面、作者、发布时间与点赞数](docs/images/square.webp)

## 创作工作台

「补齐下联」每组提供 10 条等长建议，可以换组或采用其中一条。编辑后的联文会同步显示在右侧成图预览中。

![发布工作台中编辑春联并预览马年生肖模板](docs/images/studio.webp)

## 后端接口与数据库表

克隆项目后，用浏览器打开 [接口与数据库表关联思维导图](docs/接口与数据库表关联思维导图.html)。点击顶部业务分类跳转，例如选择「广场与互动」，再点击接口条目查看关联表和字段。要查某张表，先点击「全部展开」，再用 `Ctrl+F` 搜索表名。导图支持离线查看。

## 快速启动

准备 Java 21、Maven 3.9 和 Node.js 20.19+（20.x）或 22.12+。在项目根目录打开 PowerShell：

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

打开终端显示的网址（默认 `http://127.0.0.1:5173`），从 `/login` 注册或登录。开发脚本可自动启动临时 H2 后端；要体验带有示例作品的广场，使用下面的 MySQL 方式。

## 用 MySQL 加载演示广场

1. 在 WSL Ubuntu 中启动 MySQL 8 容器 `mysql8`，容器内需设置 `MYSQL_ROOT_PASSWORD`。双击项目根目录的 [同步数据库.cmd](同步数据库.cmd)，选择「初始化演示数据」，即可创建 `intelligent_couplet`，载入 4 位演示作者、12 副对联和 12 张生肖模板。
2. 在 PowerShell 中设置 `COUPLET_DB_USER` 和 `COUPLET_DB_PASSWORD`，从 `backend` 目录运行 `mvn.cmd spring-boot:run`。默认连接本机 3306 端口；使用其他库时设置 `COUPLET_DB_URL`。随后在另一窗口按上节启动前端。
3. 需要 AI 创作和发布审核时，首次启动后端前设置 `COUPLET_BOOTSTRAP_ADMIN_PASSWORD`，然后用 `root` 从 `/admin/login` 登录，在「大模型配置」保存 DeepSeek API Key 并启用模型。

**与同事同步数据**：在同一个窗口点击「导出当前数据库」→「打开快照文件夹」，将 `current.sql.gz` 私下发给同事。接收方填写新库名，点击「选择快照并导入」。快照包含账号哈希和会话，DeepSeek 密钥为空；自定义模板图片需另行复制 `backend/couplet-assets.local`。

技术栈：Vue 3、TypeScript、Spring Boot、MyBatis、MySQL、Flyway。
