---
version: alpha
name: DroidLab
description: 中文技术阅读与学习应用，首轮以玩蓝日间为比较基准
colors:
  primary: "#004AC6"
  on-primary: "#FFFFFF"
  primary-container: "#DBE1FF"
  on-primary-container: "#00174B"
  surface: "#FAF8FF"
  on-surface: "#191B23"
  surface-container: "#EDEDF9"
  on-surface-variant: "#434655"
  outline-variant: "#C3C6D7"
  error: "#BA1A1A"
  on-error: "#FFFFFF"
typography:
  headline:
    fontFamily: "sans-serif"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 32px
  title:
    fontFamily: "sans-serif"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 26px
  body:
    fontFamily: "sans-serif"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 26px
  label:
    fontFamily: "sans-serif"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
rounded:
  small: 8px
  medium: 12px
  large: 16px
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 24px
  xxl: 32px
motion:
  press:
    duration: 100ms
    timingFunction: ease-out
  enter:
    duration: 300ms
    timingFunction: "cubic-bezier(0.2, 0, 0, 1)"
components:
  primary-action:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.medium}"
  article-title:
    textColor: "{colors.on-surface}"
    typography: "{typography.title}"
---

# DroidLab

## Overview

让读者第一眼看到值得打开的文章，也能发现同一张首页下面藏着书架。正文保持安静，首页书签、口令卡片和登录表情承担趣味。技术文章、教程和问答允许不同的信息层级。保留 Android 原生的返回、触控、系统栏与字体缩放体验。

这份基线用于第一轮方向比较。先用玩蓝日间、中文、相同内容对比三个首页。选定后记录变更和对应屏幕版本，再扩展其他页面。YAML 里的 px 是设计画布的逻辑尺寸。落地时布局用 dp，文字与行高用 sp，读取系统字体缩放。以下颜色来自已有资源，其余尺寸与时间是首轮试验值。

## Colors

| 皮肤与模式 | 选择键 / 旧键 | 主色 | 主色上文字 | 页面底 | 正文 | 选中底 | 选中文字 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 玩蓝 · 日 | default / blue | #004AC6 | #FFFFFF | #FAF8FF | #191B23 | #DBE1FF | #00174B |
| 玩蓝 · 夜 | default / blue | #B4C5FF | #002A78 | #11131B | #E2E2EC | #003EA8 | #DBE1FF |
| 翡冷翠 · 日 | teal / green | #006A60 | #FFFFFF | #F4FBF8 | #161D1C | #74F8E5 | #00201C |
| 翡冷翠 · 夜 | teal / green | #53DBC9 | #003731 | #0E1513 | #DDE4E1 | #005048 | #74F8E5 |
| 琥珀橘 · 日 | amber / gold | #9C4100 | #FFFFFF | #FFF8F6 | #221A16 | #FFDBCC | #341100 |
| 琥珀橘 · 夜 | amber / gold | #FFB692 | #542100 | #19120E | #F0DFD8 | #773100 | #FFDBCC |
| 暮光紫 · 日 | violet / red | #6750A4 | #FFFFFF | #FEF7FF | #1D1B20 | #EADDFF | #21005D |
| 暮光紫 · 夜 | violet / red | #D0BCFF | #381E72 | #141218 | #E6E0E9 | #4F378B | #EADDFF |
| 蔷薇粉 · 日 | rose / pink | #984061 | #FFFFFF | #FFF8F8 | #22191C | #FFD9E2 | #3E001D |
| 蔷薇粉 · 夜 | rose / pink | #FFB1C8 | #5E1133 | #191114 | #EFDFE2 | #7B2949 | #FFD9E2 |

- 主要动作使用 primary 和 onPrimary。导航选中态使用 primaryContainer 与 onPrimaryContainer。正文用 surface 与 onSurface，时间和来源用 onSurfaceVariant。分隔线只做辅助，不承担唯一的状态指示。
- 卡片、弹层与输入区按层级选 surfaceContainer 系列。错误用 error 配错误图标与说明。收藏用实心和轮廓区别，并提供读屏状态。避免跨皮肤写死红心颜色。渐变只用于短暂装饰，不在正文后移动。
- 十组表格给出最常用的三对颜色，其余角色随同一皮肤的日夜资源解析。支持动态取色时从系统取整套角色。动态色优先于固定色，保留底层皮肤选择。缺失或未知皮肤回退玩蓝。模式与动效分别保存。
- 日、夜、系统跟随均验表面、图文、选中、禁用和错误。普通文字目标至少 4.5∶1，大字和关键信息图形目标至少 3∶1。玩蓝日间第三色接近临界值，浅色叠加时改用实色底。远端图片上加稳定底衬，状态栏与相邻工具栏按同一背景评估。

## Typography

| 角色 | 字号 / 行高（sp） | 字重 | 用途 |
| --- | --- | --- | --- |
| 阅读标题 | 24 / 32 | 700 | 正文和教程标题，按自然语义换行 |
| 页面标题 | 20 / 28 | 600 | 顶部标题、弹层标题 |
| 列表标题 | 18 / 26 | 600 | 首文和章节名，正常字号下首文完整显示 |
| 正文 | 16 / 26 | 400 | 长文、讨论和协议，段间距 12dp |
| 操作与说明 | 14 / 20 | 500 或 400 | 按钮、标签、字段说明 |
| 时间与次要信息 | 12 / 18 | 400 | 非关键元数据，不承载唯一错误或操作 |
| 代码 | 14 / 22 | 400 | 等宽字体，保留缩进，支持横滚或用户选择换行 |

以系统字体和对应语言字形为准。大字号下允许容器增高、次要信息换行或变为纵排。正文与讨论一起应用当前主题和字号，代码及 URL 保留原阅读方向。长域名保留可辨主机名，完整信息可以展开。

## Layout

- 比较画布 390 × 844。以系统安全区为界，页面左右留 16dp，相邻元素间隔 4、8、12dp，分组间隔 16、24、32dp。顶栏初始最小高度 56dp，图标 24dp，触控区域至少 48 × 48dp，邻近目标不重叠。
- 首页依次为搜索和扫码、探索和教程、可选横幅与置顶、文章流。横幅建议 96–120dp，窄窗优先减小插图高度。首条普通文章露出完整标题、作者与收藏状态。无横幅时直接收起区域，教程入口位置稳定。
- 320dp 窄窗和字体 200% 时，以可操作和完整读出为先。允许首文下移。底栏最多五项，标签可增高，工具项先换行。编辑页主操作避开键盘。
- 可用宽度达到 600dp 后加宽边距，正文列居中且宽度不超过 720dp。导航有目录时可左右并列。窗口变窄则回到当前选中内容。宽屏不凭空增加第二条任务栈。
- RTL 镜像起止边、前进返回、侧滑与指向图标，保留播放、代码和品牌方向。焦点按标题、内容、主要动作、次要动作组织。弹层打开后限制背景焦点，关闭回来源。

## Elevation & Depth

列表用空白和细分隔线，默认无投影。选中项靠色面和图形表达。固定工具栏在内容经过时才显边界。底部面板与对话框使用独立表面和遮罩。只让一个前景层接收操作。二楼通过封面裁切与书架露出表达纵深，退出后底层恢复。

## Shapes

8dp 用于小标签和代码框，12dp 用于输入与普通按钮，16dp 用于封面组、内容面板。胶囊留给选中指示与短筛选。图标默认同一组线性图形，描边约 2dp，选中可切实心。首页书签、身份剪影、便笺、票券允许专属轮廓。不要把每一行都装入带阴影的圆角卡片。

## Motion & Micro-interaction

灵动为建议初始风格。流光重色面，跃动重小范围回弹，极简重短淡换，空间重来源与层次。系统禁用或用户关闭后仍显示进度、手势位置和结果，释放直接就位。二楼书签与手势同步，兑换成功才显示印章。正文、输入和失败提示保持静止。所有装饰均可省略。

## Voice & Content Strategy

按钮写动作与对象，如“分享文章”“打开教程”“清空历史”。失败时说明哪些数据保留及可以做什么。用户卡只有有效 ID 时只展示 ID。不要编造昵称、积分、成功状态或第三方能力。未配置密钥与已配置分开呈现。样例使用虚构文章与身份，禁止展示真实口令和密钥。
