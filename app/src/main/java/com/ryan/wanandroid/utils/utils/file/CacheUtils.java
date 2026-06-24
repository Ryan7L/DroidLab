package com.ryan.wanandroid.utils.utils.file;

import com.ryan.wanandroid.utils.utils.Utils;

import java.io.File;


/**
 * 缓存辅助类
 *
 * @author Cuizhen
 * @date 18/4/23
 */
public class CacheUtils {

    /**
     * 获取系统默认缓存文件夹
     * 优先返回SD卡中的缓存文件夹
     */
    public static String getCacheDir() {
        File cacheFile = null;
        if (FileUtils.isSDCardAlive()) {
            cacheFile = Utils.getAppContextA().getExternalCacheDir();
        }
        if (cacheFile == null) {
            cacheFile = Utils.getAppContextA().getCacheDir();
        }
        return cacheFile.getAbsolutePath();
    }

    public static String getFilesDir() {
        File cacheFile = Utils.getAppContextA().getFilesDir();
        return cacheFile.getAbsolutePath();
    }

    /**
     * 获取系统默认缓存文件夹内的缓存大小
     */
    public static String getTotalCacheSize() {
        long cacheSize = FileUtils.getSize(Utils.getAppContextA().getCacheDir());
        if (FileUtils.isSDCardAlive()) {
            cacheSize += FileUtils.getSize(Utils.getAppContextA().getExternalCacheDir());
        }
        return FileUtils.formatSize(cacheSize);
    }

    /**
     * 清除系统默认缓存文件夹内的缓存
     */
    public static void clearAllCache() {
        FileUtils.delete(Utils.getAppContextA().getCacheDir());
        if (FileUtils.isSDCardAlive()) {
            FileUtils.delete(Utils.getAppContextA().getExternalCacheDir());
        }
    }

}