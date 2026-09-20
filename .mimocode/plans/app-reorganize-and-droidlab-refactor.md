# App 模块分包重组 + DroidLab 重构计划

## 一、现状审计

### 当前 app 模块包结构（`com.ryan.wanandroid`，~217 个文件）

```
com.ryan.wanandroid/
├── common/                         ← 基础设施，80+ 文件，职责过重
│   ├── WanApp.kt                   ← Application
│   ├── Config.java / Constant.java / InitTasks.kt
│   ├── core/                       ← 网络/Glide/路由/分页/WebView/CDKey/WanPwd
│   ├── dialog/                     ← 4 个 Java 弹窗
│   ├── ext/                        ← 14 个 Kotlin 扩展函数文件
│   ├── layout/                     ← 自定义布局（含 bottomdrawer、imgPreview）
│   ├── toast/                      ← ToastMaker.java
│   ├── utils/                      ← 25+ 工具类（含 biometric 子包）
│   └── widget/                     ← 12 个自定义控件（含 refresh 子包）
│
├── core/                           ← 与 common/core 职责重叠！
│   ├── CoreInit.java
│   ├── ad/                         ← 广告
│   ├── adapter/                    ← 3 个 ViewPager Adapter
│   ├── base/                       ← BaseEntity.java + mvvm 基类
│   ├── receiver/                   ← LoginReceiver.java
│   └── utils/                      ← SmartRefreshUtils、LoadingBarManager
│
├── data/                           ← 现代数据层 ✅ 结构规范
│   ├── local/                      ← Room DB + DAO + Entity
│   ├── remote/api/                 ← 5 个 API 接口 + ApiManager
│   ├── remote/dto/                 ← 9 个 DTO（含误放的 BannerRepository.kt）
│   ├── remote/response/            ← 3 个 Response 包装
│   ├── repository/                 ← 7 个 Repository
│   └── mapper/                     ← Mapper.kt
│
├── domain/model/                   ← 10 个领域模型 ✅
│
├── model/                          ← 40+ 个 Legacy Bean（Java 为主）⚠️
│
├── http/                           ← RxHttp 旧网络层（10 个 Java 文件）⚠️
│
├── event/                          ← 16 个 EventBus 事件（全 Java）⚠️
│
├── module/                         ← 业务模块（legacy 组织方式）
│   ├── main/                       ← 主页/文章/WebView（最大模块，38 文件）
│   ├── home/                       ← 首页/搜索（7 文件）
│   ├── mine/                       ← 个人中心（29 文件）
│   ├── login/                      ← 登录注册（4 文件）
│   ├── book/                       ← 书籍（6 文件）
│   ├── knowledge/                  ← 知识体系（6 文件）
│   ├── navigation/                 ← 导航（3 文件）
│   └── question/                   ← 问答（2 文件）
│
├── ui/                             ← 与 module/ 并列的另一套 UI！
│   ├── common/recreate_anim/       ← 重建动画（3 文件）
│   ├── mine/                       ← 阅读记录/设置（5 文件）
│   └── trending/                   ← 趋势（5 文件）
│
└── utils/                          ← 又一堆工具类（18 文件）⚠️ 与 common/utils 重复
```

### 核心问题清单

| # | 问题 | 影响 |
|---|------|------|
| 1 | `common/core/` 与 `core/` 职责重叠 | 基础设施分散两处，不知该去哪找 |
| 2 | `module/` 与 `ui/` 并列 | 两套 UI 组织方式，trending 在 ui/ 其他在 module/ |
| 3 | `model/` 40+ Bean 与 `domain/model/` 共存 | 新旧模型混在同级 |
| 4 | `utils/` 散落三处 | common/utils、根级 utils、core/utils |
| 5 | `http/` 与 `data/remote` 共存 | 两套网络层并存 |
| 6 | `com.crayon.devdroid` 包名在 4 个文件中 | TrustAllCerts 等包名与目录不匹配 |
| 7 | BannerRepository.kt 在 dto 包 | 放错位置 |
| 8 | DateRangeEntity 存在两份 | model/ 和 common/utils/ 各一份 |
| 9 | Constant 存在两份 | common/Constant.java 和 common/core/Constant.kt |

---

## 二、App 模块重组方案

> **原则：只移动文件 + 改 package 声明 + 更新 import，不改功能逻辑。**

### 目标结构

```
com.ryan.wanandroid/
│
├── WanApp.kt                              ← Application（提至根包）
│
├── config/                                ← 配置常量（合并散落的 Config/Constant）
│   ├── AppConstants.kt                    ← 合并 common/Constant.java + common/core/Constant.kt
│   └── AppConfig.java                     ← 从 common/Config.java 移入
│
├── core/                                  ← 所有基础设施统一至此
│   ├── base/                              ← 基类
│   │   ├── mvvm/                          ← 从 core/base/mvm/ 移入（修正拼写 mvm→mvvm）
│   │   │   ├── ui/  BaseMvvmActivity.kt, BaseMvvmFragment.kt
│   │   │   └── vm/  BaseViewModel.kt, LoadingState.kt
│   │   └── BaseEntity.java
│   ├── network/                           ← 从 common/core/network/ 移入
│   │   ├── RetrofitClient.kt, NetworkConfig.kt, ApiService.kt
│   │   ├── ApiResponse.kt, ApiException.kt, TrustAllCerts.kt
│   │   ├── event/         OkHttpEvent.kt, OkHttpEventListener.kt
│   │   └── interceptor/   NoNetworkInterceptor.kt
│   ├── router/                            ← 从 common/core/router/ 移入
│   ├── paging/                            ← 从 common/core/pagin/ 移入（修正拼写）
│   ├── web/                               ← 从 common/core/web/ 移入（保持内部结构）
│   ├── image/                             ← 从 common/core/glide/ 移入
│   ├── cdkey/                             ← 从 common/core/cdkey/ 移入
│   ├── wanpwd/                            ← 从 common/core/wanpwd/ 移入
│   ├── ad/                                ← 从 core/ad/ 移入
│   ├── receiver/                          ← 从 core/receiver/ 移入
│   └── init/                              ← 初始化（合并 InitTasks + CoreInit + InitTaskRunner）
│       ├── InitTasks.kt                   ← 从 common/InitTasks.kt 移入
│       ├── CoreInit.java                  ← 从 core/CoreInit.java 移入
│       └── InitTaskRunner.kt              ← 从 common/utils/ 移入
│
├── common/                                ← 通用 UI 组件 + 工具
│   ├── ext/                               ← 所有 Kotlin 扩展函数（保持现有）
│   ├── widget/                            ← 自定义控件（保持现有 + 补入 adapter）
│   │   └── refresh/                       ← PoetryRefreshHeader 等
│   ├── layout/                            ← 自定义布局（保持现有 + 补入）
│   │   ├── bottomdrawer/
│   │   └── imgPreview/
│   ├── dialog/                            ← 通用弹窗（保持现有）
│   ├── toast/                             ← ToastMaker
│   ├── adapter/                           ← 通用 Adapter（从 core/adapter/ 移入）
│   └── utils/                             ← 所有工具类（合并三处 utils）
│       ├── biometric/                     ← 保持现有
│       ├── display/                       ← 从 utils/display/ 移入
│       └── listener/                      ← 从 utils/listener/ 移入
│
├── data/                                  ← 数据层（保持现有，不动）
│   ├── local/
│   ├── remote/
│   ├── repository/
│   └── mapper/
│
├── domain/model/                          ← 领域模型（保持现有，不动）
│
├── feature/                               ← 业务模块（从 module/ + ui/ 合并重命名）
│   ├── main/                              ← 主页/文章/WebView
│   │   ├── ui/activity/   MainActivity.kt, ArticleActivity.kt, WebActivity.kt, ...
│   │   ├── ui/fragment/   MainFragment.kt, ArticleListFragment.kt, ...
│   │   ├── dialog/        16 个弹窗
│   │   ├── adapter/       ArticleAdapter.java, MainTabAdapter.java, ...
│   │   ├── vm/            MainViewModel.kt, ArticleViewModel.kt, ...
│   │   └── utils/         FloatIconTouchListener.kt, BottomDrawerViewOutlineProvider.kt
│   ├── home/                              ← 首页/搜索
│   │   ├── ui/activity/   SearchActivity.kt, UserPageActivity.kt
│   │   ├── ui/fragment/   HomeFragment.kt, SearchHistoryFragment.kt, ...
│   │   └── vm/            HomeViewModel.kt, SearchViewModel.kt, ...
│   ├── mine/                              ← 个人中心（合并 module/mine + ui/mine）
│   │   ├── ui/activity/   11 个 Activity
│   │   ├── ui/fragment/   7 个 Fragment
│   │   ├── dialog/        3 个弹窗
│   │   ├── adapter/       8 个 Adapter
│   │   └── vm/            10 个 ViewModel
│   ├── trending/                          ← 趋势（从 ui/trending/ 移入）
│   │   ├── ui/            TrendingFragment.kt
│   │   ├── adapter/       TrendingAdapter.kt, TrendingDiffCallback.kt
│   │   ├── vm/            TrendingViewModel.kt
│   │   └── TrendingPlatform.kt
│   ├── login/                             ← 登录注册（从 module/login/ 移入）
│   ├── book/                              ← 书籍（从 module/book/ 移入）
│   ├── knowledge/                         ← 知识体系（从 module/knowledge/ 移入）
│   ├── navigation/                        ← 导航（从 module/navigation/ 移入）
│   ├── question/                          ← 问答（从 module/question/ 移入）
│   └── recreate_anim/                     ← 重建动画（从 ui/common/recreate_anim/ 移入）
│
├── model/                                 ← Legacy Bean（暂保留，后续逐个迁移）
├── event/                                 ← EventBus 事件（暂保留，后续替换为 Flow）
└── http/                                  ← RxHttp 旧网络层（暂保留，后续删除）
```

### 执行步骤（5 步，每步编译验证）

#### 步骤 1：合并配置 + 修正包名错误

- [ ] 合并 `common/Constant.java` + `common/core/Constant.kt` → `config/AppConstants.kt`
- [ ] 移动 `common/Config.java` → `config/AppConfig.java`
- [ ] 移动 `common/WanApp.kt` → `WanApp.kt`（根包）
- [ ] 修正 `TrustAllCerts.kt` 包名：`com.crayon.devdroid.core.network` → `com.ryan.wanandroid.core.network`
- [ ] 移动 `BannerRepository.kt` 从 `data/remote/dto/` → `data/repository/`
- [ ] 删除重复的 `model/DateRangeEntity.java`（保留 `common/utils/DateRangeEntity.kt`）
- [ ] 编译验证

#### 步骤 2：统一 core/ 层

- [ ] 移动 `common/core/network/**` → `core/network/**`
- [ ] 移动 `common/core/router/**` → `core/router/**`
- [ ] 移动 `common/core/pagin/**` → `core/paging/**`
- [ ] 移动 `common/core/web/**` → `core/web/**`
- [ ] 移动 `common/core/glide/**` → `core/image/**`
- [ ] 移动 `common/core/cdkey/**` → `core/cdkey/**`
- [ ] 移动 `common/core/wanpwd/**` → `core/wanpwd/**`
- [ ] 移动 `core/base/**` 保持不动
- [ ] 移动 `core/ad/**` → `core/ad/**`（保持）
- [ ] 移动 `core/receiver/**` → `core/receiver/**`（保持）
- [ ] 创建 `core/init/`，移入 InitTasks.kt, CoreInit.java, InitTaskRunner.kt, PredefinedTaskQueen.kt
- [ ] 删除空的 `common/core/` 目录
- [ ] 编译验证

#### 步骤 3：合并工具类

- [ ] 移动根级 `utils/` 所有文件 → `common/utils/`
- [ ] 移动 `core/utils/SmartRefreshUtils.java` → `common/utils/`
- [ ] 移动 `core/utils/LoadingBarManager.java` → `common/utils/`
- [ ] 移动 `core/adapter/**` → `common/adapter/`
- [ ] 移动 `utils/WebDialogPresenter.kt` → `feature/main/utils/`（UI 逻辑归入 feature）
- [ ] 移动 `utils/ArticleDiffCallback.kt` → `feature/main/adapter/`（UI 层归入 feature）
- [ ] 删除空的根级 `utils/` 和 `core/utils/`、`core/adapter/` 目录
- [ ] 编译验证

#### 步骤 4：module/ + ui/ → feature/

- [ ] 重命名 `module/main/**` → `feature/main/**`
- [ ] 重命名 `module/home/**` → `feature/home/**`
- [ ] 合并 `module/mine/**` + `ui/mine/**` → `feature/mine/**`
  - adapter: 合并两处 adapter
  - ui/activity: 合并两处 activity
  - vm: 合并两处 ViewModel
- [ ] 重命名 `ui/trending/**` → `feature/trending/**`
- [ ] 重命名 `module/login/**` → `feature/login/**`
- [ ] 重命名 `module/book/**` → `feature/book/**`
- [ ] 重命名 `module/knowledge/**` → `feature/knowledge/**`
- [ ] 重命名 `module/navigation/**` → `feature/navigation/**`
- [ ] 重命名 `module/question/**` → `feature/question/**`
- [ ] 移动 `ui/common/recreate_anim/**` → `feature/recreate_anim/**`
- [ ] 删除空的 `module/` 和 `ui/` 目录
- [ ] 编译验证

#### 步骤 5：全局清理

- [ ] 全局搜索替换所有受影响的 import 语句
- [ ] 删除空目录
- [ ] 编译验证

---

## 三、DroidLab 重构步骤

### 总体策略

```
app 模块（参考源）              droidlab 模块（目标）
┌──────────────────┐          ┌──────────────────┐
│ legacy + modern  │ ──逐模块──→ │ 纯现代 Kotlin      │
│ 混合代码          │          │ Coroutines + Flow  │
│ RxJava + EventBus│          │ Retrofit + Room    │
└──────────────────┘          └──────────────────┘
```

### 目标包结构（`com.crayon.droidlab`）

```
com.crayon.droidlab/
├── common/
│   ├── core/
│   │   ├── base/          BaseActivity, BaseFragment, BaseViewModel ✅
│   │   ├── network/       RetrofitClient, NetworkConfig, ApiService ✅
│   │   │   └── mock/      MockInterceptor 等 ✅
│   │   ├── log/           Log, XLogManager ✅
│   │   ├── ext/           FlowExt ✅
│   │   ├── router/        ← 从 app 迁移
│   │   └── paging/        ← 从 app 迁移
│   ├── ui/
│   │   ├── widget/        NestedScrollableHost ✅, ← 补充其他控件
│   │   ├── layout/        RevealLayout ✅
│   │   └── dialog/        ← 从 app 迁移通用弹窗
│   └── utils/             AppManager ✅, ActivityStackManager ✅, ← 补充
│
├── data/
│   ├── local/             Room DB
│   │   ├── dao/
│   │   └── entity/
│   ├── remote/            ← 补全 API
│   │   ├── api/           ApiManager ✅, TrendingApi ✅, ← WanApi, DeveloperApi, PoetryApi
│   │   ├── dto/           TrendingDto ✅, ← 补全
│   │   └── respone/       WanResponse ✅, TrendingResponse ✅, ← 补全
│   ├── repository/        ← 从 app 迁移
│   └── mapper/            ← 从 app 迁移
│
├── domain/
│   └── model/             ← 从 app 迁移所有领域模型
│
└── ui/
    ├── module/
    │   ├── trending/      TrendingFragment ✅, TrendingAdapter ✅, ← 补充 ViewModel
    │   ├── main/          ← 从 app 迁移
    │   ├── home/          ← 从 app 迁移
    │   ├── mine/          ← 从 app 迁移
    │   ├── login/         ← 从 app 迁移
    │   └── article/       ← 从 app 迁移文章详情
    └── common/            通用 UI（重建动画等）
```

### 重构顺序（依赖先行，由底向上）

#### Phase 0：基础设施补全（droidlab 已有部分）

| 优先级 | 内容 | 状态 |
|--------|------|------|
| P0 | core/network (RetrofitClient, NetworkConfig, ApiService) | ✅ 已完成 |
| P0 | core/network/mock (MockInterceptor 等) | ✅ 已完成 |
| P0 | core/log (Log, XLogManager) | ✅ 已完成 |
| P0 | core/ext (FlowExt) | ✅ 已完成 |
| P0 | core/base (BaseActivity, BaseFragment, BaseViewModel) | ✅ 已完成 |
| P0 | common/ui/widget (NestedScrollableHost) | ✅ 已完成 |
| P0 | common/ui/layout (RevealLayout) | ✅ 已完成 |
| P0 | common/utils (AppManager, ActivityStackManager) | ✅ 已完成 |
| P1 | core/router — 从 app 迁移 Router + RouterMap + Param | 待做 |
| P1 | core/paging — 从 app 迁移分页框架 | 待做 |
| P1 | common/utils — 补全 Logger, SPUtils, ThemeManager 等 | 待做 |
| P1 | common/ext — 从 app 迁移扩展函数 | 待做 |
| P2 | core/image — Glide 帮助类 | 待做 |

#### Phase 1：数据层补全

| 优先级 | 内容 | 状态 |
|--------|------|------|
| P0 | data/local — Room DB (WanDb/WanRoom) + DAO + Entity | 待做 |
| P0 | data/remote/api — 补全 WanApi, DeveloperApi, PoetryApi | 待做 |
| P0 | data/remote/dto — 补全 AuthDto, WanBannerDto, AppVersionDto 等 | 待做 |
| P0 | data/remote/respone — 补全 PoetryResponse | 待做 |
| P0 | data/repository — BaseRepository + AuthRepo, MainRepo 等 | 待做 |
| P0 | data/mapper — DTO ↔ Model 映射 | 待做 |

#### Phase 2：领域层

| 优先级 | 内容 | 状态 |
|--------|------|------|
| P0 | domain/model — AuthModel, BannerModel, TrendingModel 等 | 待做 |

#### Phase 3：功能模块（按用户体验优先级排序）

**第一梯队 — 核心体验：**

| 顺序 | 模块 | 对应 app 源码 | 说明 |
|------|------|--------------|------|
| 1 | ui/module/trending | 补充 TrendingViewModel | 已有 Fragment/Adapter |
| 2 | ui/module/main | module/main/ | MainActivity + MainFragment + 底部 Tab 导航 |
| 3 | ui/module/home | module/home/ | HomeFragment + 文章列表 + Banner |

**第二梯队 — 用户功能：**

| 顺序 | 模块 | 对应 app 源码 | 说明 |
|------|------|--------------|------|
| 4 | ui/module/login | module/login/ | 登录注册 AuthActivity + AuthViewModel |
| 5 | ui/module/article | module/main/ 部分 | ArticleActivity + WebActivity + 文章详情 |
| 6 | ui/module/mine | module/mine/ + ui/mine/ | 个人中心 + 收藏 + 消息 + 阅读记录 |

**第三梯队 — 辅助功能：**

| 顺序 | 模块 | 对应 app 源码 | 说明 |
|------|------|--------------|------|
| 7 | ui/module/knowledge | module/knowledge/ | 知识体系 |
| 8 | ui/module/navigation | module/navigation/ | 导航 |
| 9 | ui/module/book | module/book/ | 书籍 |
| 10 | ui/module/question | module/question/ | 问答 |

#### Phase 4：通用 UI 组件

| 优先级 | 内容 | 说明 |
|--------|------|------|
| P2 | common/ui/widget/ | 从 app 迁移自定义控件（CollectView、ClearEditText 等） |
| P2 | common/ui/dialog/ | 从 app 迁移通用弹窗（LoadingDialog、TipDialog 等） |
| P2 | common/ui/layout/ | 从 app 迁移自定义布局（BottomDrawer、ImagePreview 等） |

### 每个模块的迁移模板

```
1. 读 app 模块对应源码，理解业务逻辑
2. 在 droidlab 对应包下创建 Kotlin 文件
3. 用现代技术重写：
   ├── Java → Kotlin
   ├── RxJava Observable → suspend fun / Flow
   ├── EventBus post → SharedFlow / 回调
   ├── Java Bean → @Serializable data class
   ├── RxHttp → Retrofit suspend fun
   └── ViewPager (v1) → ViewPager2
4. 注册 API 接口到 ApiManager
5. 编译验证：./gradlew :droidlab:compileDebugKotlin
6. 功能测试
```

---

## 四、执行建议

### App 重组

分 5 步执行，每步完成后 `./gradlew assembleWanandroidDebug` 编译验证。
重点是全局搜索替换 import 语句，建议用 IDE 批量 Refactor → Move。

### DroidLab 重构

按 Phase 0 → 1 → 2 → 3 → 4 顺序。
每个功能模块迁移后编译验证。
优先保证核心流程通（首页 → 文章详情 → 登录 → 个人中心）。
