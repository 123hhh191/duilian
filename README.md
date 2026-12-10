# 智能诗词对联创作系统

Java 21、Spring Boot、MyBatis、MySQL、Flyway 与 Vue 3。普通用户从 `/login` 登录后可用关键词创作，并在 `/app/publish` 和 `/app/me` 编辑和查看个人作品。作品可以在审核通过后发布到广场，支持点赞、评论和 PNG 下载。管理员从 `/admin/login` 登录并在 `/admin/models` 管理创作模型。后端健康检查为 `GET /api/v1/health`。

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

如果本机同时运行 H2 和 MySQL 后端，可在 `frontend/.env.development.local` 设置 `COUPLET_LOCAL_API_TARGET`，例如 `http://127.0.0.1:18080`。该地址优先用于本机开发环境，Vite 将浏览器的 `/api` 请求代理到这个地址。使用该配置时先启动对应后端，再启动前端。

## 本地 AI 建议

关键词创作、续写、扩写和赏析使用 DeepSeek 的 `deepseek-flash`，只使用管理员在「大模型配置」页保存的 API Key。密钥使用 AES-256-GCM 加密后存入数据库，单实例后端在启动时解密到内存，保存和清除后同步更新缓存。单独备份服务账号目录中的主密钥 `.couplet-studio/deepseek.key.master`，恢复数据库时配套恢复该文件。清除凭据后暂停调用。用管理员登录后，在大模型配置页创建并启用 DeepSeek 配置。创作、续写和扩写的候选通过音韵和七要素校验后才显示。扩写接受长短不同的上下联，以较长一联的字数为基准。

本地原型的补齐下联、生成标题和扩写建议仅在 `local` 配置启用。该入口也使用管理端保存的 DeepSeek 密钥。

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

连接其他数据库时可设置 `COUPLET_DB_URL`。新环境先创建使用 `utf8mb4` 的空库，并授权应用账号执行迁移和读写。Flyway 启动时依次应用公共 V1 和数据库专用的后续迁移。MySQL V4 增加生肖模板更新时间，V5 增加正文审核时间和审核审计表。

通过 HTTPS 部署时设置 `COUPLET_COOKIE_SECURE=true`。首次初始化管理员时通过环境配置 `COUPLET_BOOTSTRAP_ADMIN_PASSWORD`，已经初始化过的数据库可省略该变量。

此前通过 `mysql-schema.sql` 手工初始化的数据库已经具备 V2 结构。若该库尚无 `flyway_schema_history`，先核对表结构，再用 `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` 和 `SPRING_FLYWAY_BASELINE_VERSION=2` 做一次基线登记。完成后移除这两个环境变量，后续启动按常规迁移。

`com.coupletstudio.persistence.entity` 包包含 19 张表对应的 Java 记录类，`com.coupletstudio.persistence.mapper` 包包含相应的 MyBatis 接口。`findById` 返回 `Optional`，复合主键按列传参。完整持久层使用 MySQL；H2 配置用于本地应用和接口检查。

### 克隆后初始化演示数据

Windows 用户可直接双击项目根目录的 **同步数据库.cmd**。首次使用点击「初始化演示数据」；收到同事的 .sql.gz 文件时，填写一个新库名，点击「选择快照并导入」选中文件。要分享自己的数据，填写已有库名，点击「导出当前数据库」，再点「打开快照文件夹」即可找到 current.sql.gz。使用前请启动 WSL Ubuntu 和 MySQL 容器。

准备运行中的 MySQL 8 Docker 容器（默认名为 `mysql8`，容器内已设置 `MYSQL_ROOT_PASSWORD`），并确认 WSL Ubuntu 可运行 `docker exec`。从项目根目录在 PowerShell 执行：

```powershell
wsl -d Ubuntu -- bash scripts/init-db.sh init
```

脚本创建默认库 `intelligent_couplet`、导入 V11 表结构与 Flyway 迁移记录、4 位虚构作者和 12 副已发布对联，并从仓库校验、安装 12 张生肖模板到底图目录 `backend/couplet-assets.local`。使用另一个库名时，在 `init` 后追加库名，并调整后端的 `COUPLET_DB_URL`。脚本遇到已有同名数据库会停止。容器名称可通过执行脚本的 Linux 环境变量 `MYSQL_CONTAINER` 指定。

按上文使用 MySQL 启动后端和前端。首次访问时自行注册普通账号即可浏览广场。演示作者仅用于展示作品；管理员由上文的启动口令初始化。需要 AI 功能时，由本实例管理员录入 DeepSeek API Key。

### 本机私有快照

以下命令导出当前数据并恢复到另一个新库。私有快照 `scripts/database.local/current.sql.gz` 包含账号哈希和登录会话，受 Git 忽略规则保护。快照保留 DeepSeek 凭据表结构，凭据值为空。迁机恢复私有快照时也需单独复制对应的模板素材目录。

```powershell
wsl -d Ubuntu -- bash scripts/init-db.sh snapshot intelligent_couplet
wsl -d Ubuntu -- bash scripts/init-db.sh restore intelligent_couplet_copy
```

## 生肖模板和 PNG 导出

管理员在 `/admin/templates` 上传、预览和启用底图。底图为 1800 × 1500 像素的 PNG，单张上限 8 MB。工作台可切换模板、预览并直接下载，也可保存后在「我的作品」里按保存时的版本出图。

设置 `COUPLET_TEMPLATE_ASSET_DIR` 可指定后端私有素材目录，缺省为运行目录下的 `couplet-assets.local`。使用持久数据库时，素材目录应持久化并随数据库备份。可用 `COUPLET_RENDER_FONT_PATH` 指定中文字体文件（TTF、OTF 或 TTC），部署到多台后端时使用同一版本的已授权字体。

## 发布和评论审核

保存作品正文和提交评论之前，后端先匹配 `banned_word` 中启用的词条，再用管理端配置的密钥调用 DeepSeek 做语义审核。空词表时全部送模型审核。旧草稿首次公开前补审。审核通过后才保存正文，修改已发布作品时才切换公开版本。

拒绝、疑似和审核服务故障只记录受控分类与规则编号。被拦截内容可修改后重提。广场的图片预览和下载使用当前公开版本，撤回会同时关闭广场详情和图片入口。

## 构建和检查

- 后端在 `backend` 执行 `mvn.cmd clean package`，生成 `target/couplet-studio-0.1.0-SNAPSHOT.jar`。
- 前端在 `frontend` 执行 `npm.cmd run build`，输出到 `dist`。部署时把 `/api/` 代理到后端，并将其余应用路由回落到 `index.html`。
- 后端启动后执行 `Invoke-RestMethod http://127.0.0.1:8080/api/v1/health`，预期数据库健康时返回 `status = UP`。
