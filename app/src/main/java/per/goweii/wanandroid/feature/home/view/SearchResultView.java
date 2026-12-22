package per.goweii.wanandroid.feature.home.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.main.model.ArticleListBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface SearchResultView extends BaseView {
    void searchSuccess(int code, ArticleListBean data);

    void searchFailed(int code, String msg);
}
