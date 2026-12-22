package per.goweii.wanandroid.feature.home.view;

import java.util.List;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.home.model.BannerBean;
import per.goweii.wanandroid.feature.main.model.ArticleBean;
import per.goweii.wanandroid.feature.main.model.ArticleListBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface HomeView extends BaseView {
    void allFail();

    void getBannerSuccess(int code, List<BannerBean> data);

    void getBannerFail(int code, String msg);

    void getArticleListSuccess(int code, ArticleListBean data);

    void getArticleListFailed(int code, String msg);

    void getTopArticleListSuccess(int code, List<ArticleBean> data);

    void getTopArticleListFailed(int code, String msg);
}
