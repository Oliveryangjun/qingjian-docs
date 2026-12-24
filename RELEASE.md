# 发布与合规说明（GitHub / Gitee）

本文件面向维护者，说明青简开源版在 GitHub 与 Gitee 双平台发布时需要满足的仓库文件、发布步骤和合规检查项。两个平台共用同一份 `main` 分支，代码与标签保持完全一致。

## 一、双平台必备文件对照

| 平台要求 | 仓库文件 | 说明 |
| --- | --- | --- |
| 开源许可证 | `LICENSE`、`NOTICE` | Apache License 2.0 全文；商标与品牌标识不随许可证授权 |
| 项目说明 | `README.md` | 包含项目介绍、功能、技术栈、安装部署、使用说明、开源版与商业版边界、参与贡献、许可证 |
| 贡献指南 | `CONTRIBUTING.md` | GitHub 与 Gitee 均自动识别 |
| 行为准则 | `CODE_OF_CONDUCT.md` | Contributor Covenant 2.1，GitHub 社区健康文件自动识别 |
| 安全策略 | `SECURITY.md` | 漏洞私下报告渠道与部署安全建议 |
| 更新日志 | `CHANGELOG.md` | 版本变更记录，配合 Releases / 发行版发布 |
| GitHub Issue / PR 模板 | `.github/ISSUE_TEMPLATE/*.yml`、`.github/PULL_REQUEST_TEMPLATE.md` | GitHub 表单式模板 |
| Gitee Issue / PR 模板 | `.gitee/ISSUE_TEMPLATE.zh-CN.md`、`.gitee/PULL_REQUEST_TEMPLATE.zh-CN.md` | Gitee 中文模板 |
| GitHub CI | `.github/workflows/ci.yml` | 后端 `mvn -B package`（含单测）与前端 `npm ci && npm run build` |
| 依赖与构建 | `backend/pom.xml`、`frontend/package.json`、`frontend/package-lock.json`、`Dockerfile`、`docker-compose.yml`、`.env.example` | 可复现构建与部署 |
| 忽略规则 | `.gitignore`、`.dockerignore`、`.gitattributes` | 排除密钥、运行数据、构建产物与本地文件 |

## 二、发布前合规检查

每次发布前在仓库根目录执行：

```powershell
git status --short
# 确认没有未跟踪的运行数据、密钥、导出文档与构建产物
git grep -n -I -E "BEGIN (RSA |OPENSSH |EC )?PRIVATE KEY|password\s*[:=]\s*['\"][^'\"]{8,}|jwt\.secret|api[_-]?key"
# 人工确认 README、CHANGELOG、版本号与许可证链接一致
```

检查项：

- [ ] 仓库仅包含源代码、配置样例与必要说明文档，不包含真实文档、客户信息、个人路径、密钥、日志、附件与构建产物
- [ ] `LICENSE` 为 Apache License 2.0 全文，`NOTICE` 中的版权年份与维护者名称准确
- [ ] `README.md` 的部署命令、环境变量、接口清单与实际代码一致
- [ ] `CHANGELOG.md` 已写入本次版本变化
- [ ] 后端 `mvn -B package` 通过（包含单元测试），前端 `npm ci && npm run build` 通过
- [ ] 在临时 PostgreSQL 数据库上执行 `pwsh ./scripts/smoke-test.ps1` 通过（当前 55 项断言）
- [ ] Docker 环境执行 `docker compose up -d --build` 与 `docker compose down` 通过（如发布环境可用 Docker）
- [ ] 未授权功能未混入开源版（不包含商业授权、审计、外链分享、版本保留策略等商业模块）

## 三、GitHub 发布要求与步骤

1. 仓库设置：
   - 公开仓库，默认分支 `main`；
   - 填写 About 描述与 Topics（建议：`wiki`、`documentation`、`knowledge-base`、`self-hosted`、`spring-boot`、`vue3`、`postgresql`、`private-deployment`、`confluence-alternative`、`chinese`）；
   - 开启 Issues、Discussions、Private vulnerability reporting；
   - 关闭 Wiki，文档统一放在仓库内；
   - 在 Features 中确认 Actions 已启用，首次推送后检查 CI 两个 job 均为绿色。
2. 社区健康文件：
   - `README.md`、`LICENSE`、`CODE_OF_CONDUCT.md`、`CONTRIBUTING.md`、`SECURITY.md`、Issue 模板、PR 模板均已存在；
   - 可在仓库 Insights → Community Standards 中确认全部检查项为绿色。
3. 提交与标签：
   ```bash
   git checkout main
   git pull --ff-only
   git tag -a v0.1.0 -m "青简开源版 v0.1.0"
   git push origin main
   git push origin v0.1.0
   ```
4. 在 GitHub Releases 中基于 `v0.1.0` 标签创建发行版，标题与 `CHANGELOG.md` 保持一致，附部署说明与升级注意事项；不要上传构建产物、数据库备份或 `.env`。
5. 仓库主页仅公布公开的联系方式（Issue / Discussions / 邮箱），不要放置个人微信二维码或私人手机号。

## 四、Gitee 发布要求与步骤

1. 仓库设置：
   - 公开仓库，默认分支 `main`；
   - 填写仓库简介与标签（与 GitHub Topics 保持一致或使用中文标签）；
   - 确认 Gitee 页面能正确识别到 `Apache-2.0` 许可证（来自根目录 `LICENSE`）；
   - 开启 Issue 与 Pull Request；不需要开启 Wiki；
   - 如使用 Gitee Go 持续集成，请在网页端按 `backend` 与 `frontend` 两个任务配置；仓库内的 `.gitee/` 模板与构建命令可直接复用。
2. 仓库文件：
   - 确认 `.gitee/ISSUE_TEMPLATE.zh-CN.md` 与 `.gitee/PULL_REQUEST_TEMPLATE.zh-CN.md` 已随 `main` 分支推送；
   - README 使用中文为主，部署命令不依赖 GitHub 专属资源，Docker 镜像与依赖均可从公开源获取（国内网络可在 `.env` 中切换 npm / Maven 镜像）；
   - 不包含 Gitee 禁止的内容：真实密钥、个人隐私、公司内部资料、广告推广、外链引流到付费群或私人联系方式。
3. 推送与发行版：
   ```bash
   git remote add gitee https://gitee.com/<你的用户名或组织>/qingjian.git
   git push gitee main
   git push gitee v0.1.0
   ```
   在 Gitee 仓库的「发行版」中基于 `v0.1.0` 标签创建发行版，填写版本说明（可从 `CHANGELOG.md` 复制），并确认许可证标识与发行版说明一致。
4. 同步策略：
   - 以 GitHub 或 Gitee 任一平台作为主开发仓，每次发布同时推送 `main` 与版本标签到两个平台；
   - 两边仓库的提交历史与标签保持一致，避免只推其中一个平台导致发行版缺失；
   - Issue / PR 两个平台均可接收，合并前在 PR 中注明自测结果。

## 五、发布后检查

- [ ] GitHub 仓库 Community Standards 全部为绿色，Actions CI 通过
- [ ] GitHub Releases 已生成对应版本发行版
- [ ] Gitee 仓库页面许可证识别为 Apache-2.0，发行版已生成
- [ ] 两平台 `main` 最新提交与版本标签一致
- [ ] README 中的部署步骤在干净环境按文档可复现
- [ ] 未在仓库、Issue、PR 或发行版说明中暴露任何密钥与个人信息