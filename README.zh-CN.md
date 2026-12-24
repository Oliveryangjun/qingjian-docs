# 青简 Qingjian

[English](README.md) | **简体中文**

**轻量级、可私有化部署的多人在线文档平台。** 前后端打包为**一个 Java 进程 + 一个 PostgreSQL 数据库**，不依赖任何外部服务、CDN 或对象存储，适合团队在内网或私有服务器上沉淀产品文档、技术方案、会议纪要和知识库。

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3-42b883.svg)](https://vuejs.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-14%2B-336791.svg)](https://www.postgresql.org/)

> Qingjian is a lightweight, self-hosted team documentation platform for teams that want to keep their knowledge base inside their own intranet. One Java process + one PostgreSQL database, no external dependencies.

## 功能

- **团队与权限**：系统管理员维护账号；空间内设置所有者（OWNER）、编辑者（EDITOR）、只读成员（VIEWER）三种角色，权限逐层校验。
- **空间、文件夹与文档树**：多空间切换；空间下可新建文件夹和多级子文件夹，在文件夹中整理文档与子文档，支持拖拽调整层级与顺序。
- **所见即所得在线编辑**：像使用在线文档一样直接编辑正文，支持标题、加粗、斜体、删除线、引用、列表、链接、表格、代码块与图片/文件插入；停止输入后自动保存，版本号乐观锁与冲突处理（重新加载或覆盖保存）。
- **导入与导出**：支持导入 Markdown（`.md` / `.markdown`）、Word（`.doc` / `.docx`）和 Excel（`.xls` / `.xlsx`）并在解析后生成可在线编辑的文档；文档页可一键导出 Markdown（带附件时打包为 zip）；所有文档还会按空间与文件夹层级自动镜像到本地导出目录，方便直接查看和自行导出。
- **文档目录**：左侧「目录」面板自动提取正文标题形成大纲，点击章节即可跳转到正文对应位置，编辑时目录随内容实时更新。
- **版本历史**：每次创建、编辑、回滚都会保存不可变快照，支持行级差异对比、查看历史内容、一键回滚，以及批量清理不再需要的历史版本。
- **评论与附件**：在正文选中文字即可针对片段评论，评论会高亮对应内容并显示评论人、评论时间与引用片段；同时支持整篇文档评论、图片/文件上传并插入正文、附件鉴权下载、单文件大小与扩展名白名单控制。
- **全局搜索**：按标题与正文模糊检索，标题命中优先，结果受空间权限隔离，支持 `Ctrl + K` 快速唤起。
- **用户与权限管理**：系统管理员添加子账号，设置系统角色（普通成员 / 系统管理员），创建时或随时为子账号勾选可访问的空间并分配编辑者或只读成员角色；同时支持启用/停用账号与重置密码。不开放自助注册。

## 技术栈

- 后端：Java 17、Spring Boot 3.3、MyBatis-Plus 3.5、Spring Security Crypto（BCrypt）、jjwt、PostgreSQL JDBC
- 数据库：PostgreSQL 14+（推荐 16）
- 前端：Vue 3、Vite 6、Pinia、Vue Router、Element Plus、marked、DOMPurify、Turndown、diff
- 部署：单 jar 托管前端静态资源；提供 Dockerfile 与 docker-compose.yml

## 一键部署（Docker Compose）

需要本机已安装 Docker 与 Docker Compose v2。

```bash
cp .env.example .env
# 编辑 .env：至少修改 DB_PASSWORD、JWT_SECRET、ADMIN_PASSWORD
docker compose up -d --build
```

启动完成后访问 `http://<服务器IP>:8899`。

首次启动且用户表为空时，会自动创建管理员账号，并在空间为空时创建「欢迎使用青简」示例空间：

- 默认用户名：`admin`
- 默认密码：`admin123456`（由 `.env` 中的 `ADMIN_PASSWORD` 决定，请登录后尽快在「用户管理」中重置）
- 后续修改 `ADMIN_PASSWORD` 不会覆盖已存在的管理员账号

常用运维命令：

```bash
docker compose ps                  # 查看容器与健康状态
docker compose logs -f app         # 查看应用日志
docker compose restart app         # 重启应用
docker compose down                # 停止并删除容器（保留数据卷）
docker compose down -v             # 停止并删除容器及数据卷（会清空数据，谨慎执行）
```

数据持久化在三个命名卷中：`pgdata` 保存 PostgreSQL 数据，`uploads` 保存附件文件，`exports` 保存按空间与文件夹层级自动镜像的 Markdown 导出文件。升级时执行 `docker compose up -d --build` 即可，数据库表结构在启动时通过 `schema.sql` 做幂等初始化。

如果构建时网络较慢，可在 `.env` 中配置并取消注释：

- `NPM_REGISTRY=https://registry.npmmirror.com`
- `MAVEN_MIRROR_URL=https://maven.aliyun.com/repository/public`

## 使用说明

1. 浏览器访问 `http://<服务器IP>:8899`，使用首次启动创建的管理员账号登录；登录后可在左下角头像菜单进入「用户管理」重置管理员密码并添加子账号。
2. 在首页或左侧新建空间，点击空间进入文档区；可在左侧面板新建文件夹、文档并拖拽调整层级与顺序。
3. 打开文档后直接编辑正文，停止输入会自动保存；左侧「目录」可跳转章节，右上角可查看版本历史、导出 Markdown（带附件时打包 zip），在正文中选中文字或打开评论面板可发表评论，附件面板可上传图片与文件并插入正文。
4. 在任意页面按 `Ctrl + K` 搜索有权限访问的文档；系统管理员可在「用户管理」中为成员分配空间及 OWNER / EDITOR / VIEWER 角色。
5. 更多接口说明见下文的「接口约定」，部署与安全建议见 [SECURITY.md](SECURITY.md)。

## 本地开发运行

环境要求：JDK 17、Node.js 18+、PostgreSQL 14+、Maven 3.9+。

### 准备 PostgreSQL

以本地超级用户执行：

```sql
CREATE USER qingjian WITH PASSWORD 'qingjian_pass';
CREATE DATABASE qingjian OWNER qingjian;
```

默认连接参数：`localhost:5432`，数据库 `qingjian`，用户 `qingjian`，密码 `qingjian_pass`。应用启动时会自动执行 `backend/src/main/resources/schema.sql`（全部使用 `IF NOT EXISTS`，可重复执行）。

### 启动后端

```bash
cd backend
mvn -DskipTests package
java -jar target/qingjian.jar
```

后端默认监听 `http://localhost:8899`。可通过环境变量覆盖默认配置，例如：

```bash
DB_HOST=localhost DB_PORT=5432 DB_NAME=qingjian DB_USERNAME=qingjian DB_PASSWORD=qingjian_pass \
JWT_SECRET=请替换为至少32字节的随机字符串 \
java -jar target/qingjian.jar
```

### 启动前端开发服务器

```bash
cd frontend
npm install
npm run dev -- --host 127.0.0.1
```

访问 `http://127.0.0.1:5173`。Vite 已配置代理，`/api` 请求会转发到 `http://localhost:8899`。

### 打单一可执行 jar（生产形态）

```bash
cd frontend
npm run build
# 把构建产物复制进后端静态资源目录
# Windows PowerShell:
#   Remove-Item -Recurse -Force ..\backend\src\main\resources\static -ErrorAction SilentlyContinue
#   Copy-Item -Recurse dist ..\backend\src\main\resources\static
# Linux / macOS:
#   rm -rf ../backend/src/main/resources/static && cp -r dist ../backend/src/main/resources/static

cd ../backend
mvn -DskipTests package
java -jar target/qingjian.jar
```

此时访问 `http://localhost:8899` 即可同时获得前端页面与后端接口；刷新任意前端路由（如 `/app/spaces/1`）会回退到 `index.html`，不会 404。Docker 镜像构建会自动完成上述合并步骤。

## 环境变量

- `APP_PORT`：Docker 对外映射端口，默认 `8899`
- `SERVER_PORT`：后端服务监听端口，默认 `8899`
- `DB_HOST`：PostgreSQL 主机，默认 `localhost`（Compose 中为 `db`）
- `DB_PORT`：PostgreSQL 端口，默认 `5432`
- `DB_NAME`：数据库名，默认 `qingjian`
- `DB_USERNAME`：数据库用户，默认 `qingjian`
- `DB_PASSWORD`：数据库密码，默认 `qingjian_pass`
- `JWT_SECRET`：JWT 签名密钥，**至少 32 字节**；生产环境必须替换
- `JWT_EXPIRE_DAYS`：登录态有效天数，默认 `7`
- `COOKIE_SECURE`：登录 Cookie 是否只通过 HTTPS 发送，默认 `false`；启用 HTTPS 后建议设为 `true`
- `STORAGE_DIR`：附件落盘目录，默认 `./data/uploads`
- `DOC_EXPORT_DIR`：在线文档 Markdown 镜像导出目录；本地直接运行 jar 时默认 `../文档`（相对启动工作目录 `backend`，即项目根目录下的 `文档` 文件夹），Docker Compose 中固定为 `/app/data/export`（命名卷 `exports`）
- `MAX_FILE_SIZE`：单附件大小上限（字节），默认 `10485760`（10 MB）
- `ADMIN_USERNAME` / `ADMIN_PASSWORD` / `ADMIN_DISPLAY_NAME`：首次初始化管理员时使用
- `JAVA_OPTS`：Docker 容器内 JVM 参数，默认 `-Xms256m -Xmx512m`

## 权限模型

系统角色：

- `ADMIN`：可管理全部用户，可访问所有空间（在任意空间内按所有者权限处理）
- `USER`：普通成员，只能访问被授权的空间和参与协作

空间角色：

- `OWNER`：查看、新建/编辑/移动/删除文档与文件夹、上传/删除附件、发表/删除评论、管理空间成员与空间设置、删除空间；每个空间仅一位所有者
- `EDITOR`：查看、新建/编辑/移动/删除文档与文件夹、上传/删除附件、发表评论；不能管理成员或删除空间
- `VIEWER`：只读，可查看文档与历史版本、查看评论、下载附件；不能编辑、评论、上传或删除

实现上，后端通过 `SpaceAccessService.requireMember / requireEditor / requireOwner` 统一做权限校验，前端只负责按权限展示入口。

## 接口约定

- 所有接口统一返回 `{"code":200,"message":"ok","data":...}`；异常返回非 2xx 状态码和同样的结构，`data` 可能携带冲突详情。
- 登录态使用 HttpOnly Cookie `QINGJIAN_TOKEN`（JWT，SameSite=Lax，默认 7 天），同时兼容请求头 `Authorization: Bearer <token>`。
- 所有 `/api/**` 接口都需要登录，仅 `/api/auth/login`、`/api/auth/me`、`/api/health` 公开；每次请求都会查库确认账号仍处于启用状态，停用后已有登录态立即失效。
- 常用状态码：`400` 参数或业务校验失败，`401` 未登录或登录态失效，`403` 无权限，`404` 资源不存在，`409` 唯一性冲突或文档版本冲突，`500` 服务端异常。
- 文档保存携带 `version` 做乐观锁；冲突时返回 `409`，`data` 中包含 `currentVersion`、`updatedByName`、`updatedAt`，前端据此弹窗让用户选择重新加载或覆盖保存。

### 接口清单

认证：

- `POST /api/auth/login`：账号密码登录，写入登录 Cookie
- `POST /api/auth/logout`：退出登录并清理 Cookie
- `GET /api/auth/me`：读取当前登录用户；未登录返回 `data: null`（不报错）

健康检查：

- `GET /api/health`：服务健康状态

系统管理员用户管理（需 `ADMIN`）：

- `GET /api/admin/users`：用户列表（含各用户已分配的空间与角色）
- `POST /api/admin/users`：添加子账号；普通成员可在请求体 `permissions` 中直接传入 `[{spaceId, role}]` 分配空间权限
- `PUT /api/admin/users/{id}/status`：启用/停用用户
- `PUT /api/admin/users/{id}/password`：重置用户密码
- `PUT /api/admin/users/{id}/permissions`：调整系统角色与空间权限（`systemRole` 为 `USER` 时按 `permissions` 覆盖分配空间角色；空间所有者权限保留不可在此修改；不能修改当前登录账号的系统角色）

空间与成员：

- `GET /api/spaces`：我可见的空间列表
- `POST /api/spaces`：创建空间
- `GET /api/spaces/{id}`：空间详情
- `PUT /api/spaces/{id}`：编辑空间（OWNER）
- `DELETE /api/spaces/{id}`：删除空间（OWNER）
- `GET /api/spaces/{id}/members`：成员列表
- `POST /api/spaces/{id}/members`：按用户名添加成员（OWNER）
- `PUT /api/spaces/{id}/members/{memberId}`：修改成员角色（OWNER）
- `DELETE /api/spaces/{id}/members/{memberId}`：移除成员（OWNER）

文档树与文档：

- `GET /api/spaces/{spaceId}/docs`：空间文档树（节点含 `folder: true/false`）
- `POST /api/spaces/{spaceId}/docs`：新建文档或文件夹，可传 `parentId` 放入指定上级，`folder: true` 创建文件夹，`title` 指定名称
- `POST /api/spaces/{spaceId}/docs/import`：导入文件生成文档（`multipart/form-data`，字段 `file` 支持 `.md/.markdown/.doc/.docx/.xls/.xlsx`，可选字段 `parentId` 指定目标文件夹；仅编辑者及以上可用）
- `GET /api/docs/{id}`：文档详情（含面包屑、权限标记、评论与附件数量）
- `GET /api/docs/{id}/export`：导出单篇文档（无附件返回 `.md`，带附件返回 `.zip`）
- `PUT /api/docs/{id}`：保存文档（标题、正文、`version` 乐观锁）；文件夹节点用于重命名
- `PUT /api/docs/{id}/move`：移动文档/文件夹或调整同级顺序（`parentId`、`beforeId`、`afterId`）
- `DELETE /api/docs/{id}`：删除文档/文件夹及其子树（逻辑删除，同时清理评论与附件）

版本历史：

- `GET /api/docs/{id}/versions`：版本列表
- `GET /api/docs/{id}/versions/{versionNo}`：指定版本详情
- `DELETE /api/docs/{id}/versions`：批量删除历史版本（请求体 `{"versionNos":[2,3]}`，当前版本不可删除）
- `POST /api/docs/{id}/versions/{versionNo}/rollback`：回滚到指定版本（生成新的 `ROLLBACK` 版本记录）

评论：

- `GET /api/docs/{docId}/comments`：评论列表
- `POST /api/docs/{docId}/comments`：发表评论（可选 `quoteText` 传入选中的正文片段，最多 500 字）
- `DELETE /api/comments/{id}`：删除评论（评论作者、空间所有者或系统管理员）

附件：

- `GET /api/docs/{docId}/attachments`：附件列表
- `POST /api/docs/{docId}/attachments`：上传附件（`multipart/form-data`，字段名 `file`）
- `GET /api/attachments/{id}/content`：在线读取/预览附件（需登录且有空间权限）
- `GET /api/attachments/{id}/download`：下载附件（需登录且有空间权限）
- `DELETE /api/attachments/{id}`：删除附件（逻辑删除并清理物理文件）

搜索：

- `GET /api/search?searchText=关键词&spaceId=可选空间ID`：按标题和正文模糊搜索，结果仅包含当前用户有权限访问的文档

## 目录结构

```text
.
├── backend/                     # Spring Boot 3 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/qingjian/
│       │   ├── auth/            # 登录、JWT、当前用户
│       │   ├── user/            # 系统用户与管理员接口
│       │   ├── space/           # 空间、成员、统一权限校验
│       │   ├── doc/             # 文档树、在线编辑、导入导出、版本、搜索
│       │   ├── comment/         # 文档评论
│       │   ├── attachment/      # 附件上传、鉴权读取与落盘
│       │   ├── bootstrap/       # 首次启动初始化管理员与示例空间
│       │   ├── config/          # 基础配置
│       │   └── common/          # 统一响应、异常、拦截器、配置
│       └── resources/
│           ├── application.yml
│           └── schema.sql       # PostgreSQL 表结构（幂等）
├── frontend/                    # Vue 3 + Vite 前端
│   ├── src/
│   │   ├── api/                 # axios 实例与接口封装
│   │   ├── components/          # 侧栏、文档树、搜索、评论、附件、版本、富文本编辑器等
│   │   ├── stores/              # Pinia：登录态、工作区
│   │   ├── utils/               # Markdown、目录提取、评论高亮等
│   │   ├── views/               # 登录、空间概览、文档编辑、用户管理
│   │   └── styles/              # 全局样式与文档排版样式
│   └── package.json
├── scripts/smoke-test.ps1       # 后端接口冒烟脚本（PowerShell 7+）
├── .github/                     # GitHub Issue / PR 模板与 Actions CI
├── .gitee/                      # Gitee Issue / PR 中文模板
├── CODE_OF_CONDUCT.md           # 行为准则（Contributor Covenant 2.1）
├── CONTRIBUTING.md              # 贡献指南
├── SECURITY.md                  # 安全策略与漏洞报告方式
├── CHANGELOG.md                 # 更新日志
├── RELEASE.md                   # GitHub / Gitee 发布与合规说明
├── Dockerfile                   # 前端 + 后端多阶段构建，产出单一镜像
├── docker-compose.yml           # app + PostgreSQL 编排与健康检查
├── .env.example                 # 环境变量示例
├── LICENSE                      # Apache License 2.0
├── NOTICE                       # 商标与版权声明
├── README.md                    # 英文说明文档
└── README.zh-CN.md              # 中文说明文档
```

运行时会自动创建 `文档/`（Markdown 镜像导出目录）、`backend/data/uploads/`（附件目录）等目录，它们已被 `.gitignore` 忽略，请不要提交到仓库。

## 数据与安全说明

- 所有数据（用户、文档、版本、评论、附件）都保存在自己的 PostgreSQL 与本地磁盘卷中；前端资源全部打进 jar，不请求外部 CDN、字体或分析服务，可在隔离内网运行。
- 密码使用 BCrypt 存储，登录态使用 JWT + HttpOnly Cookie，前端无法通过脚本读取 Cookie。
- 上传附件按 UUID 重命名落盘，保留原始文件名仅用于下载展示；扩展名采用白名单并限制大小。附件读取接口必须登录且校验空间成员身份，不暴露物理路径。
- 公开部署请务必修改默认管理员密码、`DB_PASSWORD` 与 `JWT_SECRET`，并建议在前方放置 Nginx 等反向代理启用 HTTPS，同时将 `COOKIE_SECURE=true`。
- 服务本身不包含 TLS 终止；如直接暴露到公网，请通过反向代理或内网穿透安全接入。
- 备份：数据库使用 `docker compose exec db pg_dump -U qingjian qingjian > backup.sql`，附件备份 `uploads` 卷（或宿主机挂载目录）；恢复时导入 SQL 并还原附件目录。

## 接口冒烟验证

仓库提供 PowerShell 7+ 脚本，会在运行中的服务上创建临时空间与临时用户并逐项校验健康检查、登录、权限边界、乐观锁、版本回滚与清理、文档导出、附件下载、搜索隔离、用户停用与重置密码、文档/空间删除等接口行为（共 55 项断言）：

```powershell
pwsh ./scripts/smoke-test.ps1 -BaseUrl http://localhost:8899
```

脚本默认使用 `admin / admin123456` 登录，需要管理员密码与默认值不同时，请先在脚本中修改登录密码。脚本创建的 `smoke_*` 临时用户会留在用户表中，可在「用户管理」中停用或忽略。

## 常见问题

- **端口被占用**：修改 `.env` 的 `APP_PORT`，或本地启动时使用 `--server.port=8081`。
- **数据库连接失败**：确认 PostgreSQL 已启动、数据库 `qingjian` 与用户 `qingjian` 已创建，且 `DB_HOST / DB_PORT / DB_NAME / DB_USERNAME / DB_PASSWORD` 一致；Docker Compose 下 `app` 会等待 `db` 健康检查通过后再启动。
- **上传提示文件过大**：调整 `MAX_FILE_SIZE`（环境变量），同时可在反向代理上放宽请求体大小限制。
- **忘记管理员密码**：若还有其他系统管理员，可在「用户管理」中重置；若已无可用管理员，可通过数据库恢复或重新初始化数据卷（会清空数据，请先备份）。
- **Windows 控制台日志中文乱码**：属于终端编码显示问题，接口与页面中文不受影响；可在 PowerShell 中先执行 `chcp 65001`。

## 开源版与商业版

本仓库是**社区版**，采用 Apache License 2.0 开源，包含上文的全部核心协作能力，可自由用于个人与商业场景，欢迎自部署、二次开发和贡献代码。

面向组织的增强能力以**商业版**形式独立维护（私有仓库，不在本仓库中），计划包括：企业登录与单点登录（OIDC / LDAP / 飞书 / 钉钉 / 企业微信）、细粒度文档与文件夹权限、外链分享与水印、审计日志、对象存储（S3 / MinIO）、Office / PDF 在线预览、版本保留与清理策略、备份恢复、多组织与多租户、高可用部署及专属技术支持。

本仓库只包含社区版功能，不包含自助注册、单点登录、审计日志、外链分享、文档级权限、对象存储、Office 在线预览、多租户等商业版能力；社区版不会通过限制人数、空间数或文档数来变相收费。

商业版由维护者独立维护，代码不在本仓库中；如需了解商业版或定制支持，请通过仓库主页公布的联系方式联系维护者，社区版的功能范围与贡献渠道不受影响。

## 获取与镜像

本项目在 GitHub 与 Gitee 两个平台同步发布，使用同一份代码与版本标签，Issue 与 Pull Request 在两个平台均可提交。Gitee 用户可直接按本文档的 Docker Compose 或本地开发步骤部署，不依赖 GitHub 专属资源；国内网络可使用 `.env` 中的 npm / Maven 镜像配置加速构建。

两平台的仓库设置、发布步骤与发布前合规检查见 [RELEASE.md](RELEASE.md)。

## 参与贡献

欢迎提交 Issue 与 Pull Request。提交前请阅读 [CONTRIBUTING.md](CONTRIBUTING.md) 与 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)；安全问题请按 [SECURITY.md](SECURITY.md) 私下报告，不要公开提交 Issue。维护者发布新版本时请按 [RELEASE.md](RELEASE.md) 同步 GitHub 与 Gitee。

## 许可证

本项目基于 [Apache License 2.0](LICENSE) 开源。

"青简"、"Qingjian" 名称与标识不随开源许可证授权，详见 [NOTICE](NOTICE)。