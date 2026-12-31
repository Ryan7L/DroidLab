# DroidLab 重构交接入口

**当前阶段**　4 / 6，已完成三版首页初稿，用户自行在 Stitch 对话和出图。第三阶段文档基线 `194dae02`。

**停在这里**　[DroidLab 3 · 首页探索](https://stitch.google.com/projects/6350281839567619642) 已生成 A 阅读优先、B 书签二楼、C 内容分区。屏幕 ID 见[出图记录](STITCH_PLAN.md#设计交付记录)。尚未选定主方向。**用户亲自操作 Stitch。接手 AI 不调用 Stitch，不进入项目或代发提示词，不使用旧版设计。** 只根据用户提供的材料维护本地文档、整理提示词或评审。

**最短阅读顺序**　[总纲](PLAN.md) → [视觉基线](DESIGN.md) → [三版首页任务](STITCH_PLAN.md) → [页面规格](PAGE_SPEC.md)。涉及功能时查[迁移表](FEATURE_MAP.md)和[信息架构](INFORMATION_ARCHITECTURE.md)，涉及行为时查[交互路径](INTERACTION_DESIGN.md)、[场景](SCENE_DESIGN.md)和[动效](MOTION_SPEC.md)。开发前再看[代码审计](RESOURCE_AUDIT.md)、[组件](COMPONENT_SPEC.md)与[实施计划](IMPLEMENTATION_PLAN.md)。

## 给接手 AI 的提示词

> 用户自行操作 Stitch，禁止代操作或使用旧版设计。请先读 docs/droidlab-3/HANDOFF.md 和 PLAN.md，执行 git status --short，核对当前分支及未提交改动。按交接表继续首个未完成且已获授权的任务。每完成一项，立即更新交接表、证据和下一步。保留用户修改与两份独立报告，勿重置工作区。第三阶段仅改文档，不修改业务代码，不调用 Stitch 出图。若本阶段已经完成，先看用户对下一阶段的授权。没有运行的测试写待测，不以设计稿证明功能可用。

## 进度与接续点

| 批次 | 状态 | 文件和完成条件 |
| --- | --- | --- |
| 1–2 盘点与复核 | 已完成 | [两份报告交叉核实](../reviews/CROSS_CHECK.md) 收录 63 个问题编号及证据，实机风险仍待测 |
| 3a 范围与遗漏 | 已完成 | PLAN、FEATURE_MAP、RESOURCE_AUDIT。核对 55 项既有任务和 3 项提案、单渠道统计 |
| 3b 任务与页面 | 已完成 | INFORMATION_ARCHITECTURE、PAGE_SPEC、INTERACTION_DESIGN、SCENE_DESIGN。明确权限、手势、返回、进程恢复 |
| 3c 视觉与动效 | 已完成 | DESIGN、MOTION_SPEC。给出十组配色、五种风格与关闭模式的参数及场景例外 |
| 3d 组件与实施 | 已完成 | COMPONENT_SPEC、IMPLEMENTATION_PLAN。给出复用范围、代码切入点、风险和验证办法 |
| 3e 出图准备 | 已完成 | STITCH_PLAN。提供三版首页任务、跨场景验证与七批归属 |
| 3f 文档检查 | 已完成 | 校验编号、批次、链接、表格、设计变量，更新本文件 |
| 4 视觉探索 | 用户接手 | 三版 P01 v1 已生成。由用户选方向并完成首页、阅读器、我的、外观与动效四个关键页面。二楼、预览和口令补专项样例 |
| 5 组件与全量设计 | 未开始 | 先出公共组件与状态稿，四页回套验证，再按七批扩展页面。每批登记实际屏幕、状态、评审结果与缺口 |
| 6 实施与验收 | 未开始 | 分批迁移，保留原入口直至替代流程可用，按用例记录回归 |

## 本轮记录

- 3a 已将已有推荐独立列作 R13，保留 R12 广告。统计更新至 436 / 508 个应用 / 四模块源文件。
- 3b P22 保留三个直达入口，分区点击、收藏类型菜单。P13 按三类内容及回退拆状态。二楼、七类口令与中断恢复已写入文档。
- 3c [视觉基线](DESIGN.md) 的颜色取自当前 Android 资源。[动效参数](MOTION_SPEC.md) 为试验值，未完成实机验收。
- 3d [组件规范](COMPONENT_SPEC.md) 和[实施计划](IMPLEMENTATION_PLAN.md)含源码入口和回归命令。/main/web 的兼容样本与真机行为待核，未执行开发。
- 3e [Stitch 任务书](STITCH_PLAN.md) 已备三版首页输入、评分表和跨场景状态。没有创建云端项目或屏幕。
- 3f 以磁盘文件核对 13 份文档、58 个任务、56 个视图、12 类动效、七个批次、104 个布局。已解析 DESIGN.md 的 YAML，11 个基础颜色与资源一致，十组日夜色板中的 30 对关键前景与背景已比对。未运行官方设计文件 linter、Gradle 或设备测试。前次 32 项单测结果见复核报告。

## 接手时先区分哪些结论已定

**用户明确要求**　全应用重新设计、保留功能、可拆合页面、五套皮肤与日夜模式、多套动效独立切换、统一风格且允许特色场景、新功能须可实现。按任务进展更新本文件，供其他 AI 继续。

**本轮工作基线**　延续现有技术分层与单渠道。四个常驻栏目加可选问答、P22 的分区组织、五套动效名称与参数、建议默认灵动和 56 个视图是首轮方案。待原型验证，可调整。若调整，保留原目标的入口、操作、失败与返回路径。

## 技术边界与风险

- Kotlin、XML、ViewBinding 和现有业务分层继续使用。所有界面重新设计，允许拆合与新增页面，旧功能要有明确去向。新增功能先证明可实现。
- 日间、夜间、跟随系统与五套皮肤保留。动效独立可切换、可关闭，主题不改变动作语义。二楼和不同玩口令保留专属构图与反馈。统一设计语言，避免套用同一布局。
- 当前仅有一个渠道。不得把旧渠道的测试数字当作本轮通过记录。不得上传真实账号、密钥、剪贴板、日志或整个仓库。
- 原报告的 P0 需要按[复核结论](../reviews/CROSS_CHECK.md)判断。用户主页参数、隐私首载、外部 wana 分发有确定断点。图标冷启动、动画 0×、进程回收等需要设备验证。内置域名规则默认禁用属于误报。

## 续接与更新规则

1. 先看用户最新指令，再核对现场。源码或文件名变化时先更新影响范围，避免整份覆盖他人修改。每次停下都写清正在编辑的文件、剩余动作与阻塞条件。
2. 每完成一批就保存到磁盘，将状态改为已完成或部分完成。增加新功能或视图时同步迁移表、页面规格、信息架构、动效和 Stitch 批次。已选择的样式与试验参数分别标明。
3. 设计阶段记录屏幕标识及版本，实施阶段记录改动路径、已跑命令、实际结果和未测项。超时先查已有产物。同一工作区接手时直接读取磁盘。换机器优先同步包含未跟踪文档的工作区，确认新文件已包含。外部 AI 只提供获准共享的脱敏材料，缺源码时将相关结论标为待核对。

```powershell
git rev-parse --short HEAD
git status --short --untracked-files=all
Get-ChildItem docs/droidlab-3 -File
git diff --check -- docs/droidlab-3
```

## 编号和出图批次快速复查

仓库根目录执行以下 PowerShell。会比较正式页面、任务引用、动效与出图归属。若变更基线，先解释拆并理由，再同步各处计数。新增文档未被 Git 跟踪时，仍需检查实际文件。

```powershell
$root = 'docs/droidlab-3'
$spec = ((Get-Content "$root/PAGE_SPEC.md" -Raw -Encoding UTF8) -split '## 交付记录')[0]
$map = (Get-Content "$root/FEATURE_MAP.md" -Raw -Encoding UTF8) -split '## 走查记录模板'
$batch = ((Get-Content "$root/STITCH_PLAN.md" -Raw -Encoding UTF8) -split '### 全量出稿归属')[1] -split '## 设计交付记录'
$motion = Get-Content "$root/MOTION_SPEC.md" -Raw -Encoding UTF8
$rows = [regex]::Matches($spec, '(?m)^\| ([PXK]\d{2}) [^|]+\| ([^|]+) \| ([^|]+) \|')
$views = @($rows | ForEach-Object { $_.Groups[1].Value })
$tasks = [regex]::Matches($map[0], '(?m)^\| ([GHMRN]\d{2}) \|') | ForEach-Object { $_.Groups[1].Value }
$used = [regex]::Matches(($rows.Value -join ' '), '[GHMRN]\d{2}').Value | Sort-Object -Unique
$styles = [regex]::Matches($motion, '(?m)^\| (A\d{2}) \|') | ForEach-Object { $_.Groups[1].Value }
$animated = [regex]::Matches(($rows.Value -join ' '), 'A\d{2}').Value | Sort-Object -Unique
$scheduled = [regex]::Matches($batch[0], '[PXK]\d{2}').Value
"tasks=$($tasks.Count) views=$($views.Count) motion=$($styles.Count) scheduled=$($scheduled.Count)"
Compare-Object $tasks $used
Compare-Object $styles $animated
Compare-Object $views $scheduled
$scheduled | Group-Object | Where-Object Count -ne 1
```

本版预期依次为 58、56、12、56，其后没有差异或重复行。此检查不判断交互质量和真实功能。

## 下一次写入模板

| 阶段 / 任务 | 已保存到哪里 | 已验证与未验证 | 下一步和阻塞 |
| --- | --- | --- | --- |
| 4 / P01 | 新项目 `6350281839567619642`，三版 v1 | 已核对静态图。应用内交互与夜间待验 | 等待用户自行选择或提供新稿，禁止 AI 操作 Stitch |

交接记录按任务进展手动更新，关闭会话后没有后台同步进程。
