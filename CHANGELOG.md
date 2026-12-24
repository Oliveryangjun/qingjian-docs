# 更新日志

## v0.1.0

首个开源版本（社区版）：

- 团队与权限：系统管理员维护账号，空间内 OWNER / EDITOR / VIEWER 三种角色
- 多空间、多级文件夹与文档树，支持拖拽调整层级与顺序
- 所见即所得在线编辑、停止输入自动保存、乐观锁冲突处理
- 版本历史：快照、行级差异对比、内容查看、回滚、批量清理历史版本
- 片段评论与整篇评论、附件上传与鉴权下载
- Markdown / Word / Excel 导入，Markdown 导出（带附件时打包 zip），本地 Markdown 镜像导出
- 文档导出按钮统一走后端导出接口，待保存内容会先自动保存，带附件时返回 zip 压缩包
- 全局搜索（按权限隔离）
- 用户管理：添加子账号、分配空间权限、启用/停用、重置密码
- Docker Compose 一键部署，数据卷包含 PostgreSQL、附件与 Markdown 镜像导出目录
- 后端单元测试：导入解析（Markdown / Word / Excel）与 JWT 登录态
- PowerShell 接口冒烟脚本（55 项断言）
- 双平台发布合规文件：GitHub 社区健康文件、`.gitee/` 中文 Issue / PR 模板、`CODE_OF_CONDUCT.md` 与 `RELEASE.md` 发布说明