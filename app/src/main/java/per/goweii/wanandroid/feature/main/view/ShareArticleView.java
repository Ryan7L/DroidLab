package per.goweii.wanandroid.feature.main.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.rxhttp.request.base.BaseBean;

/**
 * @author CuiZhen
 * @date 2019/10/12
 * GitHub: https://github.com/goweii
 */
public interface ShareArticleView extends BaseView {
    void shareArticleSuccess(int code, BaseBean data);

    void shareArticleFailed(int code, String msg);
}
