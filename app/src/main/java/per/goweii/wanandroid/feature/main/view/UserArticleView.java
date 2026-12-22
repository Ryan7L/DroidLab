package per.goweii.wanandroid.feature.main.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.main.model.ArticleListBean;

/**
 * @author CuiZhen
 * @date 2019/10/3
 * GitHub: https://github.com/goweii
 */
public interface UserArticleView extends BaseView {
    void getUserArticleListSuccess(int code, ArticleListBean data);

    void getUserArticleListFailed(int code, String msg);
}
