# Android 项目架构文档

> 技术栈：Kotlin + MVVM + Flow + Room | 传统 XML 布局 | 无依赖注入 | 无 Compose

---

## 目录结构总览

```
app/src/main/
├── java/com.xxx.app/
│   ├── common/             # 公共基础层
│   ├── data/               # 数据层
│   ├── domain/             # 领域层（可选）
│   └── ui/                 # UI 层
└── res/                    # XML 资源
```

---

## 完整目录

```
devdroid/
├── common/
│   ├── base/
│   │   ├── BaseActivity.kt
│   │   ├── BaseFragment.kt
│   │   └── BaseViewModel.kt
│   ├── ext/
│   │   ├── FlowExt.kt
│   │   ├── ViewExt.kt
│   │   └── ContextExt.kt
│   ├── utils/
│   │   ├── DateUtils.kt
│   │   └── ToastUtils.kt
│   └── widget/                        # 自定义 View（Kotlin 代码）
│       ├── LoadingView.kt
│       ├── EmptyView.kt
│       └── RoundImageView.kt
│
├── data/
│   ├── local/
│   │   ├── dao/
│   │   │   ├── UserDao.kt
│   │   │   └── ArticleDao.kt
│   │   ├── entity/
│   │   │   ├── UserEntity.kt
│   │   │   └── ArticleEntity.kt
│   │   └── AppDatabase.kt
│   ├── mapper/
│   │   ├── UserMapper.kt
│   │   └── ArticleMapper.kt
│   ├── remote/
│   │   ├── api/
│   │   │   └── ApiService.kt
│   │   ├── dto/
│   │   │   ├── UserDto.kt
│   │   │   └── ArticleDto.kt
│   │   └── RetrofitClient.kt
│   └── repository/
│       ├── UserRepository.kt
│       └── ArticleRepository.kt
│
├── domain/
│   ├── model/
│   │   ├── User.kt
│   │   └── Article.kt
│   └── usecase/
│       ├── GetUserUseCase.kt
│       └── GetArticleListUseCase.kt
│
└── ui/
    ├── common/
    │   ├── adapter/                   # 多模块复用 Adapter
    │   │   └── BaseLoadMoreAdapter.kt
    │   └── dialog/                    # 多模块复用弹窗
    │       ├── LoadingDialog.kt
    │       └── ConfirmDialog.kt
    ├── home/
    │   ├── HomeFragment.kt
    │   ├── HomeViewModel.kt
    │   ├── HomeAdapter.kt             # home 专属 Adapter
    │   └── dialog/
    │       └── HomeFilterDialog.kt    # home 专属弹窗
    └── main/
        ├── MainActivity.kt
        └── MainViewModel.kt
```

---

## 放置原则速查

| 类型 | 只有一个模块用 | 多个模块复用 |
|------|--------------|-------------|
| Adapter | `ui/模块/XxxAdapter.kt` | `ui/common/adapter/` |
| Dialog（业务） | `ui/模块/dialog/` | `ui/common/dialog/` |
| Dialog（纯基础） | — | `common/dialog/` |
| 自定义 View | — | `common/widget/` |
| 可复用 XML 布局 | — | `res/layout/layout_xxx.xml` |

---

## 一、common 层（公共基础层）

与业务无关的基础设施，任何层都可以引用。

### 1.1 base — 抽象基类

```kotlin
// BaseFragment.kt
abstract class BaseFragment<VB : ViewBinding>(
    private val inflate: (LayoutInflater, ViewGroup?, Boolean) -> VB
) : Fragment() {

    private var _binding: VB? = null
    protected val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = inflate(inflater, container, false)
        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
```

```kotlin
// DevBaseViewModel.kt
open class BaseViewModel : ViewModel() {

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableSharedFlow<String>()
    val error: SharedFlow<String> = _error.asSharedFlow()

    protected fun launchWithLoading(block: suspend () -> Unit) {
        viewModelScope.launch {
            _loading.value = true
            try { block() }
            catch (e: Exception) { _error.emit(e.message ?: "Unknown error") }
            finally { _loading.value = false }
        }
    }
}
```

### 1.2 ext — 扩展函数

```kotlin
// ViewExt.kt
fun View.visible()   { visibility = View.VISIBLE }
fun View.gone()      { visibility = View.GONE }
fun View.invisible() { visibility = View.INVISIBLE }

// FlowExt.kt
fun <T> Flow<T>.collectWithLifecycle(
    owner: LifecycleOwner,
    state: Lifecycle.State = Lifecycle.State.STARTED,
    block: suspend (T) -> Unit
) {
    owner.lifecycleScope.launch {
        owner.repeatOnLifecycle(state) { collect { block(it) } }
    }
}
```

### 1.3 widget — 自定义 View

```
common/widget/
  LoadingView.kt        ← 自定义加载动画
  EmptyView.kt          ← 空状态占位图
  RoundImageView.kt     ← 圆角 ImageView
  MarqueeTextView.kt    ← 跑马灯文字
```

对应 XML 放 `res/layout/`，用 `view_` 前缀命名：

```
res/layout/
  view_loading.xml
  view_empty.xml
```

---

## 二、data 层（数据层）

负责所有数据的获取、存储与转换，外部只感知 Repository 接口。

### 2.1 local — 本地数据库（Room）

| 文件 | 说明 |
|------|------|
| `dao/XxxDao.kt` | `@Dao` 接口，返回 `Flow<List<T>>` 供上层 collect |
| `entity/XxxEntity.kt` | `@Entity` 数据库表结构，不对外暴露 |
| `AppDatabase.kt` | `companion object` 实现单例，`getInstance(context)` 全局访问 |

```kotlin
// AppDatabase.kt
@Database(entities = [UserEntity::class, ArticleEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun articleDao(): ArticleDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(context, AppDatabase::class.java, "app.db")
                    .build().also { INSTANCE = it }
            }
    }
}
```

### 2.2 remote — 网络数据源（Retrofit）

| 文件 | 说明 |
|------|------|
| `api/ApiService.kt` | Retrofit `interface`，suspend 函数封装请求 |
| `dto/XxxDto.kt` | 网络返回数据模型，只在 data 层使用 |
| `RetrofitClient.kt` | Retrofit 单例，统一配置 BaseUrl、拦截器、超时 |

```kotlin
// ApiService.kt
interface ApiService {
    @GET("users/{id}")
    suspend fun getUser(@Path("id") id: Int): UserDto

    @GET("articles")
    suspend fun getArticles(): List<ArticleDto>
}
```

### 2.3 mapper — 数据转换

各层数据模型之间的转换，用 Kotlin 扩展函数编写。

```kotlin
// UserMapper.kt
fun UserEntity.toDomain() = User(id = this.id, name = this.name)
fun UserDto.toDomain()    = User(id = this.id, name = this.username)
fun User.toEntity()       = UserEntity(id = this.id, name = this.name)
```

| 转换方向 | 说明 |
|----------|------|
| `Entity → Domain` | 从数据库读取后转为领域模型 |
| `Dto → Domain` | 从网络响应转为领域模型 |
| `Domain → Entity` | 写入数据库前转换 |

### 2.4 repository — 数据仓库

协调本地与远端数据，统一对 UI 层暴露 `Flow`。

```kotlin
// ArticleRepository.kt
class ArticleRepository(
    private val articleDao: ArticleDao,
    private val apiService: ApiService
) {
    fun getArticles(): Flow<NetworkResult<List<Article>>> = flow {
        emit(NetworkResult.Loading)
        try {
            val list = apiService.getArticles().map { it.toDomain() }
            articleDao.insertAll(list.map { it.toEntity() })
            emit(NetworkResult.Success(list))
        } catch (e: Exception) {
            emit(NetworkResult.Error(e.message ?: "Unknown error"))
        }
    }

    fun getArticlesFromDb(): Flow<List<Article>> =
        articleDao.getAll().map { list -> list.map { it.toDomain() } }
}
```

---

## 三、domain 层（领域层，可选）

小项目可省略，直接让 ViewModel 调用 Repository。中大型项目建议保留。

### 3.1 model — 领域模型

纯 Kotlin 数据类，不依赖任何 Android 库。

```kotlin
// User.kt
data class User(val id: Int, val name: String, val email: String)

// Article.kt
data class Article(val id: Int, val title: String, val content: String)
```

### 3.2 usecase — 业务用例（可选）

每个文件封装一个业务动作，让 ViewModel 保持干净。

```kotlin
// GetArticleListUseCase.kt
class GetArticleListUseCase(private val repository: ArticleRepository) {
    operator fun invoke(): Flow<NetworkResult<List<Article>>> =
        repository.getArticles()
}
```

---

## 四、ui 层（UI 层）

MVVM 核心，ViewModel 持有状态，Fragment/Activity 负责渲染。

### 4.1 ViewModel

持有 `StateFlow`（UI 状态）和 `SharedFlow`（一次性事件）。

```kotlin
// HomeViewModel.kt
class HomeViewModel(
    private val getArticleListUseCase: GetArticleListUseCase
) : BaseViewModel() {

    private val _uiState = MutableStateFlow<NetworkResult<List<Article>>>(NetworkResult.Loading)
    val uiState: StateFlow<NetworkResult<List<Article>>> = _uiState.asStateFlow()

    private val _event = MutableSharedFlow<HomeEvent>()
    val event: SharedFlow<HomeEvent> = _event.asSharedFlow()

    fun loadArticles() {
        viewModelScope.launch {
            getArticleListUseCase().collect { _uiState.value = it }
        }
    }

    sealed class HomeEvent {
        data class ShowToast(val message: String) : HomeEvent()
        data class NavigateToDetail(val id: Int) : HomeEvent()
    }
}
```

### 4.2 Fragment

用 `repeatOnLifecycle(STARTED)` collect Flow，ViewBinding 操作视图。

```kotlin
// HomeFragment.kt
class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    private val viewModel: HomeViewModel by viewModels {
        HomeViewModelFactory(
            GetArticleListUseCase(
                ArticleRepository(
                    AppDatabase.getInstance(requireContext()).articleDao(),
                    RetrofitClient.apiService
                )
            )
        )
    }

    private val adapter = HomeAdapter { article ->
        // item 点击
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.recyclerView.adapter = adapter
        viewModel.loadArticles()

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { handleState(it) } }
                launch { viewModel.event.collect { handleEvent(it) } }
            }
        }
    }

    private fun handleState(state: NetworkResult<List<Article>>) {
        when (state) {
            is NetworkResult.Loading -> binding.progressBar.isVisible = true
            is NetworkResult.Success -> {
                binding.progressBar.isVisible = false
                adapter.submitList(state.data)
            }
            is NetworkResult.Error -> {
                binding.progressBar.isVisible = false
                Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
```

### 4.3 Adapter

`ListAdapter` + `DiffUtil`，`submitList()` 局部刷新。

```kotlin
// HomeAdapter.kt
class HomeAdapter(
    private val onItemClick: (Article) -> Unit
) : ListAdapter<Article, HomeAdapter.ViewHolder>(DiffCallback()) {

    inner class ViewHolder(private val binding: ItemArticleBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Article) {
            binding.tvTitle.text = item.title
            binding.root.setOnClickListener { onItemClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemArticleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Article>() {
        override fun areItemsTheSame(o: Article, n: Article) = o.id == n.id
        override fun areContentsTheSame(o: Article, n: Article) = o == n
    }
}
```

---

## 五、res 资源目录

```
res/
├── layout/
│   ├── activity_main.xml          # Activity 布局
│   ├── fragment_home.xml          # Fragment 布局
│   ├── item_article.xml           # RecyclerView item
│   ├── layout_empty.xml           # 通用空状态（<include> 引入）
│   ├── layout_loading.xml         # 通用加载中（<include> 引入）
│   ├── layout_error.xml           # 通用错误状态（<include> 引入）
│   ├── layout_toolbar.xml         # 通用标题栏（<include> 引入）
│   ├── view_loading.xml           # 自定义 LoadingView 布局
│   ├── dialog_confirm.xml         # 确认弹窗布局
│   └── dialog_loading.xml         # Loading 弹窗布局
├── navigation/
│   └── nav_graph.xml
├── drawable/
├── values/
│   ├── colors.xml
│   ├── strings.xml
│   ├── themes.xml
│   └── dimens.xml
└── menu/
    └── bottom_nav_menu.xml
```

### XML 布局命名前缀约定

| 前缀 | 用途 |
|------|------|
| `activity_` | Activity 布局 |
| `fragment_` | Fragment 布局 |
| `item_` | RecyclerView item 布局 |
| `layout_` | 通用可复用布局（`<include>` 引入） |
| `dialog_` | 弹窗布局 |
| `view_` | 自定义 View 对应的布局 |

---

## 六、网络状态封装

```kotlin
// common/network/NetworkResult.kt
sealed class NetworkResult<out T> {
    object Loading : NetworkResult<Nothing>()
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Error(val message: String, val code: Int? = null) : NetworkResult<Nothing>()
}
```

---

## 七、数据流向

```
res/layout XML 视图
      ↕ ViewBinding
Fragment / Activity
      ↕ collect StateFlow / SharedFlow
ViewModel（持有 UI 状态）
      ↕ 调用 UseCase / Repository
Repository（协调本地与远端）
    ↙               ↘
Room DAO         Retrofit API
(Entity)   Mapper   (Dto)
    ↘               ↙
        Domain Model
```

---

## 八、关键依赖（build.gradle）

```groovy
android {
    buildFeatures { viewBinding true }
}

dependencies {
    // Kotlin Coroutines
    implementation "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"

    // ViewModel & Lifecycle
    implementation "androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0"
    implementation "androidx.lifecycle:lifecycle-runtime-ktx:2.7.0"

    // Room
    implementation "androidx.room:room-runtime:2.6.1"
    implementation "androidx.room:room-ktx:2.6.1"
    kapt "androidx.room:room-compiler:2.6.1"

    // Retrofit
    implementation "com.squareup.retrofit2:retrofit:2.9.0"
    implementation "com.squareup.retrofit2:converter-gson:2.9.0"
    implementation "com.squareup.okhttp3:logging-interceptor:4.12.0"

    // Navigation
    implementation "androidx.navigation:navigation-fragment-ktx:2.7.6"
    implementation "androidx.navigation:navigation-ui-ktx:2.7.6"
}
```
