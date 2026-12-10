package com.nsof.tvhistory;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.service.dreams.DreamService;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * The screensaver: a big clock, the date and the weather over the wallpaper (or a dark backdrop).
 * Chosen in the TV settings under "Screensaver"; it does not touch the system one unless picked.
 */
public class Screensaver extends DreamService {

    private TextView clock;
    private TextView date;
    private TextView weather;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            handler.postDelayed(this, 20_000);
        }
    };

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setFullscreen(true);
        setScreenBright(false);

        Prefs prefs = new Prefs(this);
        T.init(prefs);
        boolean rtl = T.isArabic();

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF000000);

        ImageView wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        File file = Wallpaper.file(this);
        if (file != null) {
            Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (bmp != null) wallpaper.setImageBitmap(bmp);
        }
        screen.addView(wallpaper, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackgroundColor(0xB3000000);
        screen.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(rtl ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.START | Gravity.CENTER_VERTICAL);
        box.setPadding(dp(72), 0, dp(72), 0);

        clock = new TextView(this);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 96);
        clock.setTextColor(0xFFF2F2F5);
        clock.setIncludeFontPadding(false);
        box.addView(clock);

        date = new TextView(this);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        date.setTextColor(0xFFCAC4CE);
        date.setPadding(0, dp(10), 0, 0);
        box.addView(date);

        weather = new TextView(this);
        weather.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        weather.setTextColor(0xFF7FD8C9);
        weather.setPadding(0, dp(8), 0, 0);
        box.addView(weather);

        screen.addView(box, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);

        update();
        String cached = Weather.cached(this);
        if (cached != null) weather.setText(cached);
        Weather.load(this, new Weather.Callback() {
            @Override public void onResult(String line) {
                if (line != null) weather.setText(line);
            }
        });
        handler.postDelayed(tick, 20_000);
    }

    @Override public void onDetachedFromWindow() {
        handler.removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private void update() {
        Date now = new Date();
        java.util.Locale locale = java.util.Locale.forLanguageTag(T.code());
        if (clock != null) clock.setText(new SimpleDateFormat("HH:mm", locale).format(now));
        if (date != null) {
            String text = new SimpleDateFormat("EEEE, d MMMM", locale).format(now);
            if (text.length() > 0) text = text.substring(0, 1).toUpperCase(locale) + text.substring(1);
            date.setText(text);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
