# 贡献指南

感谢你关注青简！欢迎通过 Issue 反馈问题、提出建议，或直接提交 Pull Request。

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

1. 从 `main` 拉出分支，分支名建议使用 `feat/xxx`、`fix/xxx`、`docs/xxx`。
2. 保持改动聚焦，一个 PR 解决一个问题；涉及界面调整时请附截图。
3. 提交前请在本地确认：
   - 后端 `cd backend && mvn -DskipTests package` 通过；
   - 前端 `cd frontend && npm run build` 通过；
   - 如改到接口行为，请在本地启动服务后运行 `pwsh ./scripts/smoke-test.ps1`，必要时补充断言。
4. 代码风格与现有代码保持一致：后端使用中文注释，接口统一返回 `ApiResponse`，权限校验走 `SpaceAccessService`。
5. 不要在代码、配置或测试中写入真实密钥、内部地址、个人路径或公司内部文档。

## 贡献者许可

提交 Pull Request 即表示你同意：你的贡献按 Apache License 2.0 授权，并授予项目维护者在开源版与商业版中使用、修改和再分发该贡献的权利。