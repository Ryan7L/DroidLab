# Android XML View ID 命名规范

> 文档性质：团队开发规范（DroidLab）
> 记录日期：2026-12-24
> 适用范围：使用 XML 编写布局的 Android 页面 / 列表 Item / 弹窗（XML + Java/Kotlin + ViewBinding）

在传统 Android 开发中，使用 XML 编写布局时，建议采用 **小写字母 + 下划线（snake_case）** 的方式命名 View 的 `id`。

推荐遵循以下规范：**控件类型前缀 + 业务含义**。

## 1. 基本命名规则

| 规则      | 说明                  | 示例                 |
| ------- | ------------------- | ------------------ |
| 全部小写    | 使用小写英文字母            | `tv_username`      |
| 下划线分隔   | 单词之间使用 `_`          | `btn_login_submit` |
| 控件类型前缀  | 使用控件类型缩写            | `et_password`      |
| 业务语义明确  | 表达控件实际用途            | `iv_user_avatar`   |
| 避免无意义命名 | 不使用 `view1`、`text2` | `tv_user_name`     |

基本格式：

```plaintext
<控件类型前缀>_<业务名称>
```

如果需要区分具体位置，可以增加模块或区域：

```plaintext
<模块>_<控件类型前缀>_<业务名称>
```

## 2. 常见 View 类型前缀

推荐使用以下前缀：

| View 类型          | 前缀        | 示例                    |
| ---------------- | --------- | --------------------- |
| View             | `view`    | `view_divider`        |
| TextView         | `tv`      | `tv_username`         |
| EditText         | `et`      | `et_password`         |
| Button           | `btn`     | `btn_login`           |
| ImageView        | `iv`      | `iv_avatar`           |
| ImageButton      | `ib`      | `ib_back`             |
| RecyclerView     | `rv`      | `rv_user_list`        |
| ListView         | `lv`      | `lv_message`          |
| ScrollView       | `sv`      | `sv_content`          |
| NestedScrollView | `nsv`     | `nsv_content`         |
| WebView          | `wv`      | `wv_article`          |
| ProgressBar      | `pb`      | `pb_loading`          |
| CheckBox         | `cb`      | `cb_agreement`        |
| RadioButton      | `rb`      | `rb_male`             |
| RadioGroup       | `rg`      | `rg_gender`           |
| Switch           | `switch`  | `switch_notification` |
| SeekBar          | `sb`      | `sb_volume`           |
| Spinner          | `spinner` | `spinner_city`        |
| LinearLayout     | `ll`      | `ll_container`        |
| RelativeLayout   | `rl`      | `rl_header`           |
| FrameLayout      | `fl`      | `fl_content`          |
| ConstraintLayout | `cl`      | `cl_root`             |
| CardView         | `card`    | `card_user`           |
| Toolbar          | `toolbar` | `toolbar_main`        |
| TabLayout        | `tab`     | `tab_layout`          |
| ViewPager2       | `vp`      | `vp_content`          |
| Custom View      | `自定义控件缩写` | `chart_revenue`       |

注：`tv`、`et`、`iv` 等是社区常用约定，并非 Android 官方强制标准。

## 3. 按业务模块命名

当一个页面中存在多个相同类型的控件时，可以增加业务模块前缀，避免命名冲突。

例如：用户登录页面。

```xml
<androidx.constraintlayout.widget.ConstraintLayout
    android:id="@+id/cl_login_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <ImageView
        android:id="@+id/iv_login_logo"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content" />

    <EditText
        android:id="@+id/et_login_username"
        android:layout_width="match_parent"
        android:layout_height="wrap_content" />

    <EditText
        android:id="@+id/et_login_password"
        android:layout_width="match_parent"
        android:layout_height="wrap_content" />

    <Button
        android:id="@+id/btn_login_submit"
        android:layout_width="match_parent"
        android:layout_height="wrap_content" />

    <TextView
        android:id="@+id/tv_login_forget_password"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content" />

</androidx.constraintlayout.widget.ConstraintLayout>
```

## 4. 特殊场景命名规范

### 4.1 列表 Item

建议使用 `item` 作为业务区域标识：

```xml
<TextView
    android:id="@+id/tv_item_user_name" />

<ImageView
    android:id="@+id/iv_item_user_avatar" />

<TextView
    android:id="@+id/tv_item_user_description" />
```

### 4.2 Dialog

```xml
<TextView
    android:id="@+id/tv_dialog_title" />

<TextView
    android:id="@+id/tv_dialog_message" />

<Button
    android:id="@+id/btn_dialog_confirm" />

<Button
    android:id="@+id/btn_dialog_cancel" />
```

### 4.3 页面状态

```xml
<ProgressBar
    android:id="@+id/pb_loading" />

<TextView
    android:id="@+id/tv_empty" />

<TextView
    android:id="@+id/tv_error" />

<Button
    android:id="@+id/btn_retry" />
```

## 5. 不推荐的命名方式

| 不推荐                      | 推荐                  | 原因                      |
| ------------------------ | ------------------- | ----------------------- |
| `textView1`              | `tv_username`       | 缺少业务含义                  |
| `loginButton`            | `btn_login`         | 不符合 snake_case          |
| `mTvName`                | `tv_user_name`      | 不要混入 Java/Kotlin 成员变量前缀 |
| `tvName`                 | `tv_user_name`      | 使用下划线分隔                 |
| `btn1`                   | `btn_login_submit`  | 语义不明确                   |
| `tv_login_username_text` | `tv_login_username` | 避免冗余信息                  |

## 6. 最终推荐规范（团队开发约定）

| 维度        | 规范                        |
| --------- | ------------------------- |
| 命名风格      | snake_case                |
| 字母大小写     | 全部小写                      |
| 控件前缀      | 使用统一的控件类型缩写               |
| 命名结构      | `控件前缀_业务名称`               |
| 页面区分      | 多页面或复杂页面增加模块前缀            |
| Item 区分   | 使用 `item` 作为区域标识          |
| Dialog 区分 | 使用 `dialog` 作为区域标识        |
| Root View | 使用 `cl_root`、`ll_root` 等  |
| 临时命名      | 禁止 `view1`、`text1` 等无意义名称 |
| 成员变量      | 不使用 `m`、`s` 等 Java 成员变量前缀 |

### 最重要的原则

1. 通过 ID 能够快速识别 View 的类型。
2. 通过 ID 能够快速理解 View 的业务用途。
3. 同一项目中保持统一，不要混用多种命名风格。
4. 不必为了命名而过度增加前缀，保证简洁、清晰即可。

## 7. 在 DroidLab 的落地说明

- 新增及改动的 XML 布局按本规范执行；存量 ID 不要求单独做一次批量重命名，避免把改名与行为改动混在同一个提交里。
- 本工程使用 ViewBinding：XML 中的 `tv_login_username` 会自动生成 `binding.tvLoginUsername`，Kotlin/Java 侧直接使用该属性即可。
- 修改 ID 时须同步更新所有引用：ViewBinding 属性、`R.id.*`、`findViewById`、DataBinding 表达式及测试等，并保证编译与单测通过。
- 相关文档：[CONTRIBUTING.md](./CONTRIBUTING.md) ｜ [REFACTORING_PLAN.md](./REFACTORING_PLAN.md) ｜ [CODE_QUALITY_PLAN.md](./CODE_QUALITY_PLAN.md)
