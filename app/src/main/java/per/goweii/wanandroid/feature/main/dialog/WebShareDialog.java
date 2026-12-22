package per.goweii.wanandroid.feature.main.dialog;

import android.content.Context;
import android.view.Gravity;
import android.view.View;

import androidx.annotation.NonNull;

import per.goweii.anylayer.AnyLayer;
import per.goweii.anylayer.Layer;
import per.goweii.anylayer.widget.SwipeLayout;
import per.goweii.wanandroid.R;

/**
 * @author CuiZhen
 * @date 2019/5/20
 * GitHub: https://github.com/goweii
 */
public class WebShareDialog {

    public static void show(@NonNull Context context,
                            @NonNull OnShareClickListener listener) {
        AnyLayer.dialog(context)
                .setContentView(R.layout.dialog_web_share)
                .setGravity(Gravity.BOTTOM)
                .setBackgroundDimDefault()
                .setSwipeDismiss(SwipeLayout.Direction.BOTTOM)
                .addOnClickToDismissListener(new Layer.OnClickListener() {
                                                 @Override
                                                 public void onClick(@NonNull Layer layer, @NonNull View v) {
                                                     int id = v.getId();
                                                     if (id == R.id.dialog_web_share_iv_capture) {
                                                             listener.onCapture();
                                                     } else if (id == R.id.dialog_web_share_iv_qrcode) {
                                                             listener.onQrcode();
                                                     }
                                      }
                                  },
                        R.id.dialog_web_share_iv_capture,
                        R.id.dialog_web_share_iv_qrcode,
                        R.id.dialog_web_share_iv_dismiss)
                .show();
    }

    public interface OnShareClickListener {
        void onCapture();

        void onQrcode();
    }

}
