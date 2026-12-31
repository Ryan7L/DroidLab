package per.goweii.wanandroid.core.tts

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.toast.ToastMaker

/** 阅读页和网页共用。通知权限只控制通知，不阻塞朗读，也不在回调中重复入队。 */
internal class TtsPlaybackController(private val activity: ComponentActivity) {
    private var requested = false
    private val permission =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                TtsManager.getInstance(activity).refreshNotification()
            } else {
                ToastMaker.showShort(activity.getString(R.string.tts_notification_denied))
            }
        }
    
    fun playOrQueue(source: TtsSource) {
        val manager = TtsManager.getInstance(activity)
        if (manager.isSpeaking) manager.addSource(source) else manager.playSource(source)
        if (!requested && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requested = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
