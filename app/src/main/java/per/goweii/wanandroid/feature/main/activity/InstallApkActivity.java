package per.goweii.wanandroid.feature.main.activity;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewbinding.ViewBinding;

import java.io.File;

import per.goweii.wanandroid.common.WanApp;
import per.goweii.wanandroid.core.base.BaseActivity;
import per.goweii.wanandroid.core.base.BasePresenter;
import per.goweii.wanandroid.core.permission.PermissionUtils;
import per.goweii.wanandroid.core.theme.LauncherIconManager;
import per.goweii.wanandroid.core.theme.Skin;
import per.goweii.wanandroid.core.util.DownloadUtils;
import per.goweii.wanandroid.core.util.LogUtils;

public class InstallApkActivity extends BaseActivity<BasePresenter, ViewBinding> {
    private static final String APK_PATH = "apk_path";

    public static void start(Context context, File apk) {
        Intent intent = new Intent(context, InstallApkActivity.class);
        intent.putExtra(APK_PATH, apk.getPath());
        context.startActivity(intent);
    }

    private File apkFile;
    private boolean hasRequestedInstall = false;

    @Nullable
    @Override
    protected ViewBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return null;
    }

    @Nullable
    @Override
    protected BasePresenter initPresenter() {
        return null;
    }

    @Override
    protected void initView() {
        String apkPath = getIntent().getStringExtra(APK_PATH);
        if (TextUtils.isEmpty(apkPath)) {
            finish();
            return;
        }
        apkFile = new File(apkPath);
        if (!apkFile.exists()) {
            finish();
        }
    }

    @Override
    protected void loadData() {
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (apkFile == null || !apkFile.exists()) {
            finish();
            return;
        }
        if (hasRequestedInstall) {
            return;
        }
        hasRequestedInstall = true;
        PermissionUtils.requestInstallPackages(this, new PermissionUtils.PermissionCallback() {
            @Override
            public void onGranted() {
                LogUtils.d("LauncherIconManager", "installApk");
                LauncherIconManager.setInstallationPending(true);
                if (!LauncherIconManager.isDefault(getApplicationContext())) {
                    WanApp.finishAllActivity();
                    LauncherIconManager.update(getApplicationContext(), Skin.DEFAULT);
                    InstallApkActivity.start(InstallApkActivity.this, apkFile);
                } else {
                    DownloadUtils.installApk(InstallApkActivity.this, apkFile);
                    finish();
                }
            }

            @Override
            public void onDenied() {
                LauncherIconManager.setInstallationPending(false);
                finish();
            }
        });
    }
}
