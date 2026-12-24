package per.goweii.wanandroid.app.di

import android.app.Application
import androidx.startup.AppInitializer
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.data.local.SharedPrefsSearchHistoryStore
import per.goweii.wanandroid.domain.activation.ActivationManager
import per.goweii.wanandroid.data.local.SharedPrefsActivationStore
import per.goweii.wanandroid.domain.passcode.PasscodeConfig
import per.goweii.wanandroid.domain.passcode.CopiedTextProcessor
import per.goweii.wanandroid.domain.passcode.PasscodeExecutor
import per.goweii.wanandroid.domain.passcode.PasscodeParser
import per.goweii.wanandroid.core.util.ClipboardTextReader
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.api.PoetryApi
import per.goweii.wanandroid.data.remote.api.TrendingApi
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.CollectionRepository
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.data.repository.ExploreRepository
import per.goweii.wanandroid.data.repository.HomeRepository
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.data.repository.MessageRepository
import per.goweii.wanandroid.data.repository.MineRepository
import per.goweii.wanandroid.data.repository.NavigationRepository
import per.goweii.wanandroid.data.repository.PoetryRepository
import per.goweii.wanandroid.data.repository.ProjectRepository
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.data.repository.SearchRepository
import per.goweii.wanandroid.data.repository.TutorialRepository
import per.goweii.wanandroid.data.repository.UserPageRepository
import per.goweii.wanandroid.data.repository.WxArticleRepository
import per.goweii.wanandroid.core.download.ApkDownloader
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.network.NetworkMonitor
import per.goweii.wanandroid.core.network.RetrofitClient
import per.goweii.wanandroid.app.startup.NetworkInitializer
import per.goweii.wanandroid.app.startup.NetworkMonitorInitializer
import per.goweii.wanandroid.core.web.reader.WanArticleStore
import per.goweii.wanandroid.core.web.reader.discussion.WanDiscussionAnchorStore
import per.goweii.wanandroid.core.web.reader.WanReaderRepository
import per.goweii.wanandroid.core.web.reader.rules.WanReaderRuleRegistry
import per.goweii.wanandroid.core.web.reader.rules.WanReaderRuleStore
import per.goweii.wanandroid.core.web.state.ArticleCollectStore
import per.goweii.wanandroid.core.web.state.ArticleActionDelegate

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

    val copiedTextProcessor: CopiedTextProcessor by lazy {
        CopiedTextProcessor(
            readClipboardText = { ClipboardTextReader.readPrimaryText() },
            parsePasscode = passcodeParser::parse,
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
