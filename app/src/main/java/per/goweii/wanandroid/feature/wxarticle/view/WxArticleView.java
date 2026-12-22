package per.goweii.wanandroid.feature.wxarticle.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.main.model.ArticleListBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface WxArticleView extends BaseView {
    void getWxArticleListSuccess(int code, ArticleListBean data);

    void getWxArticleListFailed(int code, String msg);

    void getWxArticleListSearchSuccess(int code, ArticleListBean data);

    void getWxArticleListSearchFailed(int code, String msg);
}
