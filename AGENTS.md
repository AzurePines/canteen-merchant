# AGENTS.md — Agent 协作与开发工作流约定

本文件约束所有在本仓库工作的 AI Agent 与协作者。目标：**小步提交、每次可验证、改动可追溯**。

## 1. 开工前

1. 阅读 `README.md`、`docs/开发流程规范.md` 与相关模块代码，再提出改动。
2. 明确本次任务范围：问题现象 / 目标 / 不做什么；范围外的文件不改。
3. 涉及表结构、接口契约或公共字段时，先写方案（文件 / 方法 / 验证方式），确认后动手。

## 2. 工作流

```
Issue / 任务描述 → 分支 feat|fix/<短名> → 最小实现 → 本地验证 → 自审 diff → PR → Review → Squash merge
```

- 禁止直接向 `main` 提交业务代码。
- 一次提交只做一件事；每个 commit 保证可编译。
- 禁止提交真实密码、Token、云密钥、`application-dev.yml` 等本地配置。

## 3. 提交信息（Conventional Commits）

- `feat:` 新功能；`fix:` 缺陷修复；`perf:` 性能/缓存优化；`docs:` 文档；`test:` 测试；`refactor:` 重构；`chore:` 构建与配置。
- 格式：`fix(dish-cache): 用 SCAN 替代 KEYS 避免 Redis 阻塞`
- 正文写清：问题 → 原因 → 改法 → 验证方式。

## 4. 验证要求（未验证不提交）

- 编译：`mvn -q -DskipTests compile`
- 接口：至少覆盖改动涉及的 1 条主路径 + 1 条异常路径（Apifox / curl），记录请求、期望与实际结果。
- 数据：涉及 SQL 时给出校验 SQL 与预期行数/数值；涉及缓存时用 `redis-cli ttl / --scan / info commandstats` 验证。
- 数据库结构变更须同步 `canteen_merchant.sql` 与 `docs/改动记录.md`。

## 5. 代码约束

- 沿用现有分层：Controller → Service（事务边界）→ Mapper；跨表写必须在 Service 方法上显式 `@Transactional(rollbackFor = Exception.class)`。
- 缓存读写统一收口 Service，Controller 不直接操作 Redis。
- 禁止把测试脚本、临时文件、构建产物提交进仓库；不伪造提交历史、不填写无法解释的指标。
- 修改公共配置（pom、yml、拦截器注册）时说明影响范围。

## 6. Agent 角色分工

| 角色 | 职责 | 产出 |
|---|---|---|
| Planner | 拆解任务、确认范围与验收标准 | 计划 / 变更清单 |
| Implementer | 最小改动实现 | 代码 + 本地验证结果 |
| Reviewer | 检查边界、异常、安全与可维护性 | Review 意见 / 通过结论 |

Review 清单：空值与边界、事务与异常、并发与幂等、SQL 注入（`#{}` 而非 `${}`）、敏感信息、日志是否泄露 Token。

## 7. 每日节奏

- 每日至少一次可编译提交（有实际改动才提交，不为刷记录制造空提交）。
- 当日结束在 `docs/开发日志.md` 追加：完成项、验证结果、遗留问题、下一步。
