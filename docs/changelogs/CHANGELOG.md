# Changelog

本文档记录 v1.0.0 发布后每次小版本修复（v1.0.x）。

格式基于 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)。

---

## [Unreleased]

### What's Changed

#### Added
- 管理端数据导出：`GET /admin/export/tasks`、`/orders`、`/transactions`，输出 UTF-8 BOM 的 CSV，Excel 可直接打开。
- 仪表盘区间统计：`GET /admin/dashboard/range?start=&end=`，支持自定义日期范围、交易额与平台净收入、核心指标同环比及每日趋势。
- 平台服务费：新增 `platform_revenue` 表；订单完成结算时按 `platform.fee_rate` 从跑腿员报酬中扣除服务费并落库。
- 仪表盘摘要新增 `platformFeeRate`、`todayPlatformIncome` 字段。

---

## 模板

每次发布时复制以下模版，填入日期和变更内容：

```markdown
## [v1.0.1] — YYYY-MM-DD

### What's Changed

#### Added
- 新增的功能

#### Fixed
- 修复的 Bug（附 issue 号）

#### Changed
- 变更的现有功能

#### Security
- 安全相关修复

#### Deprecated
- 即将移除的功能

#### Removed
- 已移除的功能

---

**Full Changelog**: [v1.0.0...v1.0.1](https://github.com/Ikeu-1030/iRun/compare/v1.0.0...v1.0.1)
```
