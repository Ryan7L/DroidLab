package per.goweii.refactory.di

import android.app.Application
import androidx.startup.AppInitializer
import per.goweii.refactory.auth.AuthManager
import per.goweii.refactory.data.local.SharedPrefsSearchHistoryStore
import per.goweii.refactory.domain.activation.ActivationManager
import per.goweii.refactory.domain.activation.SharedPrefsActivationStore
import per.goweii.refactory.domain.passcode.PasscodeConfig
import per.goweii.refactory.domain.passcode.PasscodeExecutor
import per.goweii.refactory.domain.passcode.PasscodeParser
import per.goweii.refactory.data.remote.ApiManager
import per.goweii.refactory.data.remote.api.DeveloperApi
import per.goweii.refactory.data.remote.api.PoetryApi
import per.goweii.refactory.data.remote.api.TrendingApi
import per.goweii.refactory.data.remote.api.WanApi
import per.goweii.refactory.data.repository.ArticleRepository
import per.goweii.refactory.data.repository.CollectionRepository
import per.goweii.refactory.data.repository.DeveloperConfigRepository
import per.goweii.refactory.data.repository.ExploreRepository
import per.goweii.refactory.data.repository.HomeRepository
import per.goweii.refactory.data.repository.KnowledgeRepository
import per.goweii.refactory.data.repository.MessageRepository
import per.goweii.refactory.data.repository.MineRepository
import per.goweii.refactory.data.repository.NavigationRepository
import per.goweii.refactory.data.repository.PoetryRepository
import per.goweii.refactory.data.repository.ProjectRepository
import per.goweii.refactory.data.repository.ReadLaterRepository
import per.goweii.refactory.data.repository.ReadRecordRepository
import per.goweii.refactory.data.repository.SearchRepository
import per.goweii.refactory.data.repository.TutorialRepository
import per.goweii.refactory.data.repository.UserPageRepository
import per.goweii.refactory.data.repository.WxArticleRepository
import per.goweii.refactory.download.ApkDownloader
import per.goweii.refactory.network.NetworkConfig
import per.goweii.refactory.network.NetworkMonitor
import per.goweii.refactory.network.RetrofitClient
import per.goweii.refactory.startup.NetworkInitializer
import per.goweii.refactory.startup.NetworkMonitorInitializer
import per.goweii.refactory.web.reader.WanArticleStore
import per.goweii.refactory.web.reader.discussion.WanDiscussionAnchorStore
import per.goweii.refactory.web.reader.WanReaderRepository
import per.goweii.refactory.web.reader.rules.WanReaderRuleRegistry
import per.goweii.refactory.web.reader.rules.WanReaderRuleStore
import per.goweii.refactory.web.state.ArticleCollectStore
import per.goweii.wanandroid.feature.article.ArticleActionDelegate

/**
 * 轻量手动依赖注入容器（零反射、零额外编译插件，单模块内统一装配全部核心依赖）。
 *
 * 所有组件均按需惰性初始化，冷启动零额外阻塞；单元测试可直接通过构造参数替换任意依赖。
 */
class AppContainer(
    private val application: Application,
) {
    val networkMonitor: NetworkMonitor by lazy {
        AppInitializer.getInstance(application)
            .initializeComponent(NetworkMonitorInitializer::class.java)
    }

    val retrofitClient: RetrofitClient by lazy {
        AppInitializer.getInstance(application)
            .initializeComponent(NetworkInitializer::class.java)
    }

    val wanApi: WanApi get() = ApiManager.wanApi
    val poetryApi: PoetryApi get() = ApiManager.poetryApi
    val trendingApi: TrendingApi get() = ApiManager.trendingApi
    val developerApi: DeveloperApi get() = ApiManager.developerApi

    val authManager: AuthManager by lazy {
        retrofitClient
        AuthManager.getInstance()
    }

    val activationManager: ActivationManager by lazy {
        ActivationManager(
            authManager = authManager,
            store = SharedPrefsActivationStore(application),
        )
    }

    val passcodeConfig: PasscodeConfig by lazy {
        PasscodeConfig.fromBuildConfig()
    }

    val passcodeParser: PasscodeParser by lazy {
        PasscodeParser(passcodeConfig)
    }

    val passcodeExecutor: PasscodeExecutor by lazy {
        PasscodeExecutor(
            authManager = authManager,
            activationManager = activationManager,
            parser = passcodeParser,
        )
    }

    val articleRepository: ArticleRepository by lazy {
        ArticleRepository(wanApi = wanApi)
    }

    val homeRepository: HomeRepository by lazy {
        HomeRepository(wanApi = wanApi, developerApi = developerApi, articleRepository = articleRepository)
    }

    val mineRepository: MineRepository by lazy {
        MineRepository(authManager = authManager, wanApi = wanApi)
    }

    val collectionRepository: CollectionRepository by lazy {
        CollectionRepository(authManager = authManager, wanApi = wanApi)
    }

    val messageRepository: MessageRepository by lazy {
        MessageRepository(authManager = authManager, wanApi = wanApi)
    }

    val developerConfigRepository: DeveloperConfigRepository by lazy {
        DeveloperConfigRepository(developerApi = developerApi)
    }

    val apkDownloader: ApkDownloader by lazy {
        ApkDownloader(okHttpClient = retrofitClient.getSharedOkHttpClient())
    }

    val navigationRepository: NavigationRepository by lazy {
        NavigationRepository(wanApi = wanApi)
    }

    val wxArticleRepository: WxArticleRepository by lazy {
        WxArticleRepository(wanApi = wanApi)
    }

    val projectRepository: ProjectRepository by lazy {
        ProjectRepository(wanApi = wanApi)
    }

    val knowledgeRepository: KnowledgeRepository by lazy {
        KnowledgeRepository(wanApi = wanApi)
    }

    val exploreRepository: ExploreRepository by lazy {
        ExploreRepository(trendingApi = trendingApi)
    }

    val searchRepository: SearchRepository by lazy {
        SearchRepository(
            wanApi = wanApi,
            historyStore = SharedPrefsSearchHistoryStore(application),
        )
    }

    val userPageRepository: UserPageRepository by lazy {
        UserPageRepository(wanApi = wanApi)
    }

    val poetryRepository: PoetryRepository by lazy {
        retrofitClient
        val tokenManager = checkNotNull(NetworkConfig.getInstance().tokenManager) {
            "TokenManager must be configured in NetworkInitializer"
        }
        PoetryRepository(poetryApi = poetryApi, tokenManager = tokenManager)
    }

    val tutorialRepository: TutorialRepository by lazy {
        TutorialRepository(wanApi = wanApi)
    }

    val readLaterRepository: ReadLaterRepository by lazy {
        ReadLaterRepository()
    }

    val readRecordRepository: ReadRecordRepository by lazy {
        ReadRecordRepository()
    }

    val readerRuleRegistry: WanReaderRuleRegistry by lazy {
        WanReaderRuleRegistry(store = WanReaderRuleStore(application))
    }

    val articleCollectStore: ArticleCollectStore by lazy {
        ArticleCollectStore(articleRepository = articleRepository)
    }

    val articleActionDelegate: ArticleActionDelegate by lazy {
        ArticleActionDelegate(
            collectStore = articleCollectStore,
            readLaterRepository = readLaterRepository,
            readRecordRepository = readRecordRepository,
        )
    }

    val discussionAnchorStore: WanDiscussionAnchorStore by lazy {
        WanDiscussionAnchorStore(application)
    }

    val readerRepository: WanReaderRepository by lazy {
        WanReaderRepository(
            articleRepository = articleRepository,
            store = WanArticleStore(application),
            ruleRegistry = readerRuleRegistry,
        )
    }
}
