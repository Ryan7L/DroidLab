# Android XML View ID 命名规范

> 文档性质：团队开发规范（DroidLab）
> 记录日期：2026-12-24（第 2 版，替换此前版本）
> 适用范围：使用 XML 编写布局的 Android 页面 / 列表 Item / Dialog / 状态视图 / 自定义 View（XML + Java/Kotlin + ViewBinding）

下面整理一套相对完整的 **Android 传统 View + XML 布局 ID 命名规范**，重点考虑实际项目中的各种情况，包括普通控件、容器、业务区域、嵌套布局、列表 Item、Dialog、状态视图、自定义 View 等。

这套规范可以直接作为 Android 团队开发规范使用。

## 1. 核心命名原则

统一采用：

- 命名风格：`snake_case`（小写字母 + 下划线）。
- 控件前缀：使用统一的控件类型缩写。
- 业务语义：使用明确的业务名称。
- 命名顺序：控件类型在前，业务名称在后。
- 容器命名：优先描述容器所代表的业务区域，而不是内部包含的控件。
- 子控件命名：描述自身的实际职责。
- 避免冗余：不重复表达已经包含的信息。

标准格式：

```plaintext
<控件类型前缀>_<业务名称>
```

复杂场景：

```plaintext
<控件类型前缀>_<区域或模块>_<业务名称>
```

例如：

```plaintext
ll_user_info
tv_user_name
iv_user_avatar
btn_user_follow
```

## 2. View 类型前缀规范

建议项目统一使用以下前缀。

| View 类型          | 前缀        | 示例                    |
| ---------------- | --------- | --------------------- |
| View             | `view`    | `view_divider`        |
| TextView         | `tv`      | `tv_user_name`        |
| EditText         | `et`      | `et_username`         |
| Button           | `btn`     | `btn_login`           |
| ImageView        | `iv`      | `iv_user_avatar`      |
| ImageButton      | `ib`      | `ib_back`             |
| LinearLayout     | `ll`      | `ll_user_info`        |
| RelativeLayout   | `rl`      | `rl_header`           |
| FrameLayout      | `fl`      | `fl_content`          |
| ConstraintLayout | `cl`      | `cl_root`             |
| RecyclerView     | `rv`      | `rv_user_list`        |
| ListView         | `lv`      | `lv_message_list`     |
| ScrollView       | `sv`      | `sv_content`          |
| NestedScrollView | `nsv`     | `nsv_content`         |
| WebView          | `wv`      | `wv_article`          |
| ProgressBar      | `pb`      | `pb_loading`          |
| CheckBox         | `cb`      | `cb_agreement`        |
| RadioButton      | `rb`      | `rb_gender_male`      |
| RadioGroup       | `rg`      | `rg_gender`           |
| Switch           | `switch`  | `switch_notification` |
| SeekBar          | `sb`      | `sb_volume`           |
| Spinner          | `spinner` | `spinner_city`        |
| CardView         | `card`    | `card_user`           |
| Toolbar          | `toolbar` | `toolbar_main`        |
| TabLayout        | `tab`     | `tab_category`        |
| ViewPager        | `vp`      | `vp_content`          |
| ViewPager2       | `vp`      | `vp_content`          |
| 自定义 View         | 自定义缩写     | `chart_revenue`       |

注意：这些前缀属于团队约定，不是 Android 官方强制标准。

## 3. 容器与内部控件的命名规范

这是最需要统一的地方。

**原则：容器描述业务区域，内部控件描述自身职责。**

### 3.1 容器只包裹一个控件

例如 LinearLayout 只包裹一个显示用户名的 TextView：

```xml
<LinearLayout
    android:id="@+id/ll_user_name"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content">

    <TextView
        android:id="@+id/tv_user_name"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content" />

</LinearLayout>
```

推荐：

| 控件           | ID             | 说明      |
| ------------ | -------------- | ------- |
| LinearLayout | `ll_user_name` | 用户名业务区域 |
| TextView     | `tv_user_name` | 用户名文本   |

即使容器里面只有一个 TextView，也不建议使用 `ll_text_user_name`。

### 3.2 容器包裹多个控件

```xml
<LinearLayout
    android:id="@+id/ll_user_info">

    <ImageView
        android:id="@+id/iv_user_avatar" />

    <TextView
        android:id="@+id/tv_user_name" />

    <TextView
        android:id="@+id/tv_user_description" />

</LinearLayout>
```

推荐：

- `ll_user_info`
- `iv_user_avatar`
- `tv_user_name`
- `tv_user_description`

### 3.3 容器没有明确的业务含义

如果只是为了布局、占位、分割或控制排列，可以使用通用名称。

| 场景     | 推荐 ID            |
| ------ | ---------------- |
| 页面根布局  | `cl_root`        |
| 普通内容容器 | `ll_container`   |
| 页面头部   | `ll_header`      |
| 页面底部   | `ll_footer`      |
| 内容区域   | `ll_content`     |
| 左侧区域   | `ll_start`       |
| 右侧区域   | `ll_end`         |
| 分割线    | `view_divider`   |
| 占位容器   | `fl_placeholder` |
| 空间占位   | `view_spacer`    |

### 3.4 多层嵌套容器

不要机械地把所有父级名称拼接到子级 ID 上。

不推荐：

```plaintext
ll_user_info
ll_user_info_ll_basic
ll_user_info_ll_basic_tv_user_name
```

推荐：

```plaintext
ll_user_info
ll_user_basic
tv_user_name
```

只有在同一布局中存在多个同类业务区域时，才需要进一步区分。

## 4. 按业务区域命名

对于复杂页面，建议使用业务名称区分区域。

例如商品详情页面：

```xml
<ConstraintLayout
    android:id="@+id/cl_root">

    <LinearLayout
        android:id="@+id/ll_product_info">

        <ImageView
            android:id="@+id/iv_product_image" />

        <TextView
            android:id="@+id/tv_product_name" />

        <TextView
            android:id="@+id/tv_product_price" />

    </LinearLayout>

    <LinearLayout
        android:id="@+id/ll_product_actions">

        <Button
            android:id="@+id/btn_add_cart" />

        <Button
            android:id="@+id/btn_buy_now" />

    </LinearLayout>

</ConstraintLayout>
```

推荐命名：

| 业务区域   | ID                   |
| ------ | -------------------- |
| 商品信息区域 | `ll_product_info`    |
| 商品图片   | `iv_product_image`   |
| 商品名称   | `tv_product_name`    |
| 商品价格   | `tv_product_price`   |
| 商品操作区域 | `ll_product_actions` |
| 加入购物车  | `btn_add_cart`       |
| 立即购买   | `btn_buy_now`        |

## 5. 特殊业务场景命名

### 5.1 RecyclerView 列表 Item

建议使用 `item` 标识列表项，但不要所有子控件都机械地增加 `item` 前缀。

```xml
<LinearLayout
    android:id="@+id/ll_item_user">

    <ImageView
        android:id="@+id/iv_user_avatar" />

    <TextView
        android:id="@+id/tv_user_name" />

    <TextView
        android:id="@+id/tv_user_description" />

</LinearLayout>
```

这里的 `ll_item_user` 表示列表项根布局。

如果一个 Item 中存在多个相同业务类型的控件，则进一步区分：

```plaintext
tv_user_name
tv_user_nickname
tv_user_description
```

### 5.2 Dialog / PopupWindow

统一使用 `dialog` 或 `popup` 标识业务区域。

```plaintext
ll_dialog_content
tv_dialog_title
tv_dialog_message
btn_dialog_confirm
btn_dialog_cancel
```

PopupWindow：

```plaintext
ll_popup_content
rv_popup_options
tv_popup_title
```

### 5.3 Loading / Empty / Error 状态

建议使用统一的状态命名：

```plaintext
ll_loading
pb_loading

ll_empty
iv_empty_icon
tv_empty_title
tv_empty_description

ll_error
iv_error_icon
tv_error_message
btn_error_retry
```

如果这些状态属于某个业务模块：

```plaintext
ll_user_loading
ll_user_empty
ll_user_error
```

### 5.4 Header / Footer

```plaintext
ll_header
iv_header_back
tv_header_title
ib_header_action

ll_footer
tv_footer_description
btn_footer_submit
```

### 5.5 搜索区域

```plaintext
ll_search
iv_search_icon
et_search_keyword
ib_search_clear
btn_search_submit
```

### 5.6 Tab / ViewPager

```plaintext
tab_category
vp_content
tv_tab_title
```

如果有多个 Tab：

```plaintext
tab_home
tab_message
tab_profile
```

### 5.7 自定义 View

优先使用自定义控件的业务名称或控件名称：

```plaintext
chart_revenue
calendar_schedule
signature_pad
rating_bar
```

如果自定义控件本身具有明确类型，也可以使用统一前缀，例如 `cv`（CustomView），但需要团队统一约定。

## 6. 多个相同类型 View 的命名

同一个页面存在多个相同类型控件时，禁止使用数字作为主要业务标识。

不推荐：

```plaintext
tv_title1
tv_title2
tv_title3
```

推荐：

```plaintext
tv_user_name
tv_user_nickname
tv_user_description
```

如果确实没有业务区别，可以根据位置区分：

```plaintext
iv_banner_start
iv_banner_center
iv_banner_end
```

对于动态生成的 View，不需要为每个实例设计不同的静态 XML ID。

## 7. 不推荐的命名方式

| 不推荐                    | 推荐             | 原因             |
| ---------------------- | -------------- | -------------- |
| `textView1`            | `tv_user_name` | 无业务含义          |
| `loginButton`          | `btn_login`    | 不符合 snake_case |
| `mTvName`              | `tv_user_name` | 混入成员变量命名       |
| `tvName`               | `tv_user_name` | 命名风格不统一        |
| `btn1`                 | `btn_login`    | 语义不明确          |
| `ll_text_user_name`    | `ll_user_name` | 容器不需要描述内部控件    |
| `ll_container_tv_name` | `ll_user_info` | 不要堆叠控件类型       |
| `tv_user_name_text`    | `tv_user_name` | 语义重复           |
| `view_view_divider`    | `view_divider` | 前缀重复           |

## 8. 特殊情况的处理原则

| 情况          | 规范                             |
| ----------- | ------------------------------ |
| 一个容器只有一个子控件 | 容器仍然按照自身业务职责命名                 |
| 一个容器有多个子控件  | 使用业务区域名称                       |
| 容器没有业务含义    | 使用 `container`、`content` 等通用名称 |
| 多层嵌套布局      | 不要无限拼接父级名称                     |
| 列表 Item     | 根布局可以增加 `item`                 |
| 多个同类控件      | 优先使用业务语义区分                     |
| 动态创建的 View  | 不强制要求静态 XML ID                 |
| include 布局  | 根据实际业务职责命名                     |
| merge 布局    | 由实际 View 层级承担 ID               |
| 自定义 View    | 使用控件名称或业务名称                    |
| 页面根布局       | 统一使用实际布局类型前缀 + `root`          |
| ViewStub    | 使用 `vs` 前缀，例如 `vs_error`       |

## 9. 最终团队规范速查表

**一、命名格式**

```plaintext
控件前缀_业务名称
```

**二、命名原则**

- 全部小写，使用下划线。
- 控件前缀统一。
- 容器描述业务区域。
- 子控件描述具体职责。
- 不机械拼接父级名称。
- 避免数字、无意义名称和冗余词汇。

**三、常用命名示例**

| 类型       | 示例                  |
| -------- | ------------------- |
| 根布局      | `cl_root`           |
| 业务容器     | `ll_user_info`      |
| 普通容器     | `ll_container`      |
| 文本       | `tv_user_name`      |
| 输入框      | `et_username`       |
| 图片       | `iv_user_avatar`    |
| 按钮       | `btn_login`         |
| 列表       | `rv_user_list`      |
| 列表 Item  | `ll_item_user`      |
| Dialog   | `ll_dialog_content` |
| 加载状态     | `ll_loading`        |
| 空状态      | `ll_empty`          |
| 错误状态     | `ll_error`          |
| 分割线      | `view_divider`      |
| 占位布局     | `fl_placeholder`    |
| 自定义 View | `chart_revenue`     |

**四、最重要的一条**

容器命名关注它代表什么区域，子 View 命名关注它负责什么内容或行为。不要因为容器内部只有一个 TextView，就将容器命名成 `ll_text_xxx`。

## 10. 不要过度强调布局类型

还有一个值得团队考虑的问题：

例如：

```xml
<LinearLayout
    android:id="@+id/ll_user_info">
```

未来可能因为性能优化或布局调整，改成：

```xml
<ConstraintLayout
    android:id="@+id/ll_user_info">
```

这时 ID 中的 `ll` 就与实际控件类型不一致了。

不过，传统 Android XML 项目通常需要通过 ID 快速识别 View 类型，因此我仍然建议保留类型前缀，接受布局实现变化时同步调整 ID。

**最终建议：采用「控件类型前缀 + 业务语义」作为主规范，同时明确容器、内容、操作三种不同的命名职责。** 这比单纯列举每一种 View 的缩写更重要，也更适合长期维护的大型 Android 项目。

## 11. 在 DroidLab 的落地说明

- 新增及改动的 XML 布局按本规范执行；存量 ID 不要求单独做一次批量重命名，避免把改名与行为改动混在同一个提交里。
- 本工程使用 ViewBinding：XML 中的 `tv_user_name` 会自动生成 `binding.tvUserName`，Kotlin/Java 侧直接使用该属性即可。
- 修改 ID 时须同步更新所有引用：ViewBinding 属性、`R.id.*`、`findViewById`、DataBinding 表达式及测试等，并保证编译与单测通过。
- 相关文档：[CONTRIBUTING.md](./CONTRIBUTING.md) ｜ [REFACTORING_PLAN.md](./REFACTORING_PLAN.md) ｜ [CODE_QUALITY_PLAN.md](./CODE_QUALITY_PLAN.md)
