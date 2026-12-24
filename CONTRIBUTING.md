# 贡献指南

感谢你关注青简！欢迎通过 Issue 反馈问题、提出建议，或直接提交 Pull Request。项目在 GitHub 与 Gitee 两个平台同步发布，两个平台均可提交 Issue 与 PR；参与前请阅读 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。

## 开发环境

- JDK 17、Maven 3.9+
- Node.js 18+（推荐 22）
- PostgreSQL 14+（推荐 16）

本地启动步骤见 [README.md](README.md) 的「本地开发运行」。

## 提交 Issue

- 提交前请先搜索是否已有相同问题。
- Bug 反馈请说明版本、部署方式（Docker / 本地）、复现步骤、期望结果与实际结果，并附上相关日志或截图。
- 功能建议请说明使用场景与希望解决的问题，而不只是实现方式。

## 提交 Pull Request

1. 从 `main` 拉出分支，分支名建议使用 `feat/xxx`、`fix/xxx`、`docs/xxx`；提交信息建议使用 `feat:`、`fix:`、`docs:`、`chore:` 等前缀。
2. 保持改动聚焦，一个 PR 解决一个问题；涉及界面调整时请附截图。
3. 提交前请在本地确认：
   - 后端 `cd backend && mvn -B package` 通过（包含单元测试）；
   - 前端 `cd frontend && npm ci && npm run build` 通过；
   - 如改到接口行为，请在本地启动服务后运行 `pwsh ./scripts/smoke-test.ps1`，必要时补充断言。
4. 代码风格与现有代码保持一致：后端使用中文注释，接口统一返回 `ApiResponse`，权限校验走 `SpaceAccessService`。
5. 不要在代码、配置、测试或截图中写入真实密钥、内部地址、个人路径、手机号、邮箱或公司内部文档。
6. 不要把商业版代码、授权密钥或商业授权文件提交到本仓库；本仓库只接受社区版功能、Bug 修复与通用体验改进。

## 发布相关

维护者发布新版本时，请按 [RELEASE.md](RELEASE.md) 检查 GitHub 与 Gitee 的必备文件、CI 状态、标签与发行版，并保证两个平台的提交历史与版本标签一致。

## 贡献者许可

提交 Pull Request 即表示你同意：你的贡献按 Apache License 2.0 授权，并授予项目维护者在开源版与商业版中使用、修改和再分发该贡献的权利。