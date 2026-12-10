package com.nsof.tvhistory;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Every app installed on the box, in a grid: the card at the end of the apps row opens this. */
public class AppsActivity extends Activity {

    private static final int COLUMNS = 6;

    private Prefs prefs;
    private final java.util.List<View> tiles = new java.util.ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0E0E10);

        ScrollView scroller = new ScrollView(this);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(24), dp(48), dp(36));
        root.setClipChildren(false);
        root.setClipToPadding(false);

        TextView title = new TextView(this);
        title.setText(T.of("Все приложения"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTextColor(0xFFF2F2F5);
        title.setPadding(0, 0, 0, dp(16));
        root.addView(title);

        List<AppList.App> apps = AppList.launchers(this);
        LinearLayout row = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                root.addView(row);
            }
            row.addView(tile(apps.get(i)));
        }
        if (apps.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(T.of("Приложений не найдено"));
            none.setTextColor(0xFF9C9CA6);
            root.addView(none);
        }

        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        screen.addView(scroller, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);

        if (!tiles.isEmpty()) tiles.get(0).requestFocus();
    }

    private View tile(final AppList.App app) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setPadding(dp(8), dp(10), dp(8), dp(10));
        box.setBackground(face(false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(150),
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(6), dp(10));
        box.setLayoutParams(lp);

        ImageView icon = new ImageView(this);
        Bitmap bmp = toBitmap(app.icon, dp(64));
        if (bmp != null) icon.setImageBitmap(bmp);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(64), dp(64));
        ilp.bottomMargin = dp(8);
        box.addView(icon, ilp);

        TextView label = new TextView(this);
        label.setText(app.label);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        label.setTextColor(0xFFCAC4CE);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(label, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) { v.setBackground(face(focused)); }
        });
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(app.launch);
                } catch (Throwable ignored) {
                }
            }
        });
        tiles.add(box);
        return box;
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(12));
        d.setColor(focused ? 0x1AFFFFFF : 0x00000000);
        d.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x333F3E46);
        return d;
    }

    private Bitmap toBitmap(Drawable drawable, int size) {
        if (drawable == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
