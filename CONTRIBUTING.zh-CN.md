# Contributing

[English](./CONTRIBUTING.md) | [简体中文](./CONTRIBUTING.zh-CN.md)

## 原则

- 保持核心数据模型稳定、简单、可预测。
- 新检查项通过 `InspectionRule` 实现接入。
- `scanner` 只负责提取事实，不负责做策略判断。
- `renderer` 只负责输出展示，不负责执行规则。
- 优先做小而可测试的增量改动，避免大范围重构。

## 注释规范

- 仅在代码意图不直观、或者后续维护者必须反向推断设计决定时添加注释。
- 代码注释统一使用 `kariowan:` 前缀，便于评审时快速识别作者意图。
- 禁止写“翻译代码式注释”，不要逐行重复代码已经表达清楚的内容。

## 代码形态

- 优先使用 guard clause 和提取辅助函数，避免深层嵌套。
- 编排型方法要保持短小，扫描、渲染、写文件、gate 校验不要混在一个超长函数里。
- 当一个方法开始同时协调多个职责时，就应该继续拆分分支和步骤。

## 开发环境

```bash
./gradlew build
./gradlew :cli:run --args="--project ."
```

## 新增规则的方式

1. 在 `rules` 模块中实现一个 `InspectionRule`。
2. 在 `DefaultRuleSet` 中注册它。
3. 如果规则逻辑不是纯常量判断，至少补一条聚焦的测试或 fixture。
4. 在 [docs/rule-system.zh-CN.md](./docs/rule-system.zh-CN.md) 中补充配置项和行为说明。

## Pull Request 检查清单

- 代码可以通过 `./gradlew build`
- 新行为已经写进 README 或 `docs/`
- 新增规则包含明确的 suggestion 和 location 信息
- 没有把 renderer 相关逻辑泄漏到 scanner 或 rules 中
