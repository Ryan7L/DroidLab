package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.ui.dialog.ListDialog
import android.content.Context
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import android.content.Intent
import android.os.Bundle
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ai.AiProvider
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.ActivityAiSettingBinding
import per.goweii.wanandroid.feature.mine.dialog.InfoEditDialog

/**
 * AI 服务配置页面（M3 视觉重构版：提供商、模型、API Key 与总开关）。
 */
class AiSettingActivity :
    BaseBindingActivity<ActivityAiSettingBinding>(ActivityAiSettingBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        supportFragmentManager.setFragmentResultListener(
            InfoEditDialog.RESULT_KEY,
            this,
        ) { _, result ->
            val input = result.getString(InfoEditDialog.ARG_RESULT_INPUT).orEmpty()
            if (input != SettingStore.getInstance().aiApiKey) {
                SettingStore.getInstance().aiApiKey = input
            }
        }
        EdgeToEdgeUtils.applyContentInsets(binding.nsv, includeIme = true)
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        val settingUtils = SettingStore.getInstance()
        val provider = AiProvider.findProvider(settingUtils.aiProvider) ?: AiProvider.providers.first()
        val model = provider.findModel(settingUtils.aiModel) ?: provider.models.first()

        binding.scEnableAi.isChecked = settingUtils.isAiEnabled
        binding.tvAiProvider.text = provider.name
        binding.tvAiApiKey.text = "***"
        binding.tvAiModel.text = model.name

        binding.llEnableAi.setOnClickListener { binding.scEnableAi.toggle() }
        binding.scEnableAi.setOnCheckedChangeListener { _, isChecked ->
            settingUtils.isAiEnabled = isChecked
        }

        binding.llAiProvider.setOnClickListener { showProviderDialog() }
        binding.llAiModel.setOnClickListener { showModelDialog() }
        binding.llAiApiKey.setOnClickListener { showApiKeyDialog() }
    }

    private fun showProviderDialog() {
        val providers = AiProvider.providers
        val currentId = SettingStore.getInstance().aiProvider
        val selectedPos = providers.indexOfFirst { it.id == currentId }
        ListDialog.with(this)
            .cancelable(true)
            .title(getString(R.string.ai_provider))
            .datas(providers.map { it.name })
            .currSelectPos(selectedPos)
            .onItemSelectedListener { _, pos ->
                val provider = providers[pos]
                if (provider.id == currentId) return@onItemSelectedListener
                SettingStore.getInstance().aiProvider = provider.id
                binding.tvAiProvider.text = provider.name
                val firstModel = provider.models.first()
                SettingStore.getInstance().aiModel = firstModel.id
                binding.tvAiModel.text = firstModel.name
            }
            .show()
    }

    private fun showModelDialog() {
        val settingUtils = SettingStore.getInstance()
        val provider = AiProvider.findProvider(settingUtils.aiProvider) ?: return
        val models = provider.models
        val currentModelId = settingUtils.aiModel
        val selectedPos = models.indexOfFirst { it.id == currentModelId }
        ListDialog.with(this)
            .cancelable(true)
            .title(getString(R.string.ai_model))
            .datas(models.map { it.name })
            .currSelectPos(selectedPos)
            .onItemSelectedListener { _, pos ->
                val model = models[pos]
                if (model.id == currentModelId) return@onItemSelectedListener
                settingUtils.aiModel = model.id
                binding.tvAiModel.text = model.name
            }
            .show()
    }

    private fun showApiKeyDialog() {
        val currentKey = SettingStore.getInstance().aiApiKey
        InfoEditDialog.with(this)
            .title(getString(R.string.ai_api_key))
            .text(currentKey)
            .lines(3)
            .show()
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, AiSettingActivity::class.java))
        }
    }
}
