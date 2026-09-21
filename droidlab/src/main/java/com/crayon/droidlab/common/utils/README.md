# common/utils — 全局工具类

放置与业务无关的通用工具类（非扩展函数）。

## 文件说明

| 文件 | 职责 |
|------|------|
| `ActivityStackManager.kt` | Activity 栈管理 |
| `AppManager.kt` | 应用全局信息管理 |
| `ProcessManager.kt` | 进程信息工具 |

## 子包

| 子包 | 职责 |
|------|------|
| `log/` | 日志框架封装（XLog 初始化、统一 Log 接口） |

> 扩展函数已统一移至 `common/ext/`（如 FlowExt → `common/ext/flow/`）。

## 放置规则

- ✅ 纯工具类、Manager、Helper → 放这里
- ❌ 扩展函数 → 放 `common/ext/` 对应子包下
- ❌ UI 组件 → 放 `common/ui/`
