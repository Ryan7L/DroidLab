package com.ryan.wanandroid.module.main.activity;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewbinding.ViewBinding;

import com.ryan.droidlab.core.base.BaseActivity;
import com.ryan.droidlab.core.base.BasePresenter;
import com.ryan.droidlab.utils.LogUtils;
import com.ryan.wanandroid.common.WanApp;
import com.ryan.wanandroid.utils.ThemeUtils;

import java.io.File;

import per.goweii.anypermission.AnyPermission;
import per.goweii.anypermission.RequestListener;

public class InstallApkActivity extends BaseActivity<BasePresenter, ViewBinding> {
    private static final String APK_PATH = "apk_path";

    public static void start(Context context, File apk) {
        Intent intent = new Intent(context, InstallApkActivity.class);
        intent.putExtra(APK_PATH, apk.getPath());
        context.startActivity(intent);
    }

    private File apkFile;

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
        if (!apkFile.exists()) {
            finish();
            return;
        }
        AnyPermission.with(this)
                .install(apkFile)
                .request(new RequestListener() {
                    @Override
                    public void onSuccess() {
                        LogUtils.d("ThemeUtils", "installApk");
                        ThemeUtils.setWillInstall();
                        if (!ThemeUtils.isDefLauncher(getApplicationContext())) {
                            WanApp.finishAllActivity();
                            ThemeUtils.resetLauncher(getApplicationContext());
                            InstallApkActivity.start(InstallApkActivity.this, apkFile);
                        }
                    }

                    @Override
                    public void onFailed() {
                        ThemeUtils.setNotInstall();
                        finish();
                    }
                });
    }
}
