package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** The update offer: what is new since the installed version, and two buttons. */
final class UpdateUi {

    private UpdateUi() {}

    static void offer(final Activity host, final Updater.Release release, final String notes) {
        final Prefs prefs = new Prefs(host);
        T.init(prefs);

        final Dialog dialog = new Dialog(host);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(host, 28);
        box.setPadding(pad, dp(host, 24), pad, dp(host, 20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(host, 14));
        box.setBackground(bg);

        TextView title = new TextView(host);
        title.setText(T.of("Доступно обновление ") + release.version);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTextColor(0xFFF2F2F5);
        box.addView(title);

        TextView head = new TextView(host);
        head.setText(T.of("Что нового") + " · " + Updater.installedVersion(host) + " → " + release.version);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        head.setTextColor(0xFF9C9CA6);
        head.setPadding(0, dp(host, 6), 0, dp(host, 12));
        box.addView(head);

        // Older releases are listed too, so the notes really describe everything that changed.
        ScrollView scroll = new ScrollView(host);
        scroll.setFocusable(false);
        TextView body = new TextView(host);
        body.setText(notes.isEmpty() ? T.of("Список изменений пуст") : notes);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        body.setTextColor(0xFFCFCFD6);
        body.setLineSpacing(dp(host, 3), 1f);
        scroll.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        box.addView(scroll, slp);

        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setPadding(0, dp(host, 14), 0, 0);

        View update = button(host, T.of("Обновить"), true);
        update.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                prefs.offeredVersion(release.version);
                download(host, release);
            }
        });
        row.addView(update);

        View cancel = button(host, T.of("Отмена"), false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(host, 16);
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Do not nag about the same version again; the settings row still offers it.
                prefs.offeredVersion(release.version);
                dialog.dismiss();
            }
        });
        row.addView(cancel);
        box.addView(row);

        Ui.rtl(box);
        dialog.setContentView(box);
        dialog.setCancelable(true);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dialog.getWindow().setGravity(Gravity.CENTER);
            android.util.DisplayMetrics dm = host.getResources().getDisplayMetrics();
            int width = Math.min(dp(host, 820), Math.round(dm.widthPixels * 0.86f));
            int height = Math.min(dp(host, 560), Math.round(dm.heightPixels * 0.80f));
            dialog.getWindow().setLayout(width, height);
        }
        update.requestFocus();
    }

    private static void download(final Activity host, final Updater.Release release) {
        final Dialog progress = new Dialog(host);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(host, 28), dp(host, 24), dp(host, 28), dp(host, 24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(host, 14));
        box.setBackground(bg);
        final TextView text = new TextView(host);
        text.setText(T.of("Скачиваю обновление…"));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        text.setTextColor(0xFFF2F2F5);
        text.setGravity(Gravity.START);
        box.addView(text);
        progress.setContentView(box);
        progress.setCancelable(false);
        progress.show();

        Updater.download(host, release, new Updater.DownloadCallback() {
            @Override public void onProgress(String status) {
                text.setText(status);
            }

            @Override public void onDone(final File apk) {
                progress.dismiss();
                if (!Updater.canInstall(host)) {
                    askPermission(host, apk);
                    return;
                }
                Updater.install(host, apk);
            }

            @Override public void onError(String message) {
                progress.dismiss();
                Toast.makeText(host, T.of("Не удалось скачать обновление: ") + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Android 8+ needs the viewer to allow installs from this app once. */
    private static void askPermission(final Activity host, final File apk) {
        final Dialog dialog = new Dialog(host);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(host, 28), dp(host, 24), dp(host, 28), dp(host, 20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(host, 14));
        box.setBackground(bg);

        TextView title = new TextView(host);
        title.setText(T.of("Разрешите установку"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(0xFFF2F2F5);
        box.addView(title);

        TextView text = new TextView(host);
        text.setText(T.of("Android просит разрешить этому приложению устанавливать обновления. "
                + "Включите переключатель и вернитесь сюда."));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        text.setTextColor(0xFFCFCFD6);
        text.setPadding(0, dp(host, 8), 0, dp(host, 16));
        box.addView(text);

        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);

        View allow = button(host, T.of("Разрешить"), true);
        allow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                Updater.requestInstallPermission(host);
            }
        });
        row.addView(allow);

        View cancel = button(host, T.of("Отмена"), false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(host, 16);
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        row.addView(cancel);
        box.addView(row);

        Ui.rtl(box);
        dialog.setContentView(box);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dialog.getWindow().setGravity(Gravity.CENTER);
            dialog.getWindow().setLayout(dp(host, 700), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        allow.requestFocus();
    }

    private static View button(Activity host, String label, boolean primary) {
        TextView b = new TextView(host);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(host, 26), dp(host, 13), dp(host, 26), dp(host, 13));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(face(host, primary, primary));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(host, primary, focused));
            }
        });
        return b;
    }

    private static GradientDrawable face(Activity host, boolean primary, boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(host, 10));
        if (focused) {
            d.setColor(Ui.focusSurface(new Prefs(host)));
            d.setStroke(dp(host, 2), Ui.accent(new Prefs(host)));
        } else {
            d.setColor(primary ? 0xFF232227 : 0xFF1F1F24);
            d.setStroke(dp(host, 2), 0xFF33323A);
        }
        return d;
    }

    private static int dp(Activity host, int value) {
        return Math.round(value * host.getResources().getDisplayMetrics().density);
    }
}
