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
        box.setBackgroundColor(0xFF0E0E10);
        box.setPadding(dp(host, 48), dp(host, 36), dp(host, 48), dp(host, 32));

        TextView title = new TextView(host);
        title.setText(T.of("Доступно обновление ") + release.version);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTextColor(0xFFF2F2F5);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(host, 40));
        box.addView(title);

        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setClipChildren(false);

        LinearLayout left = new LinearLayout(host);
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f);
        llp.rightMargin = dp(host, 40);
        body.addView(left, llp);

        TextView installed = new TextView(host);
        installed.setText(T.of("Установленная версия: ") + Updater.installedVersion(host));
        installed.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        installed.setTextColor(0xFFB6B6BE);
        installed.setLineSpacing(dp(host, 3), 1f);
        left.addView(installed);

        TextView found = new TextView(host);
        found.setText(T.of("Найдена новая версия: ") + release.version);
        found.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        found.setTextColor(0xFFF2F2F5);
        found.setLineSpacing(dp(host, 3), 1f);
        found.setPadding(0, dp(host, 8), 0, 0);
        left.addView(found);

        // Older releases are listed too, so the notes really describe everything that changed.
        ScrollView scroll = new ScrollView(host);
        scroll.setFocusable(false);
        TextView changes = new TextView(host);
        changes.setText(notes.isEmpty() ? T.of("Список изменений пуст") : notes);
        changes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        changes.setTextColor(0xFFCFCFD6);
        changes.setLineSpacing(dp(host, 4), 1f);
        scroll.addView(changes);
        body.addView(scroll, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1.25f));

        box.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setClipChildren(false);
        row.setPadding(0, dp(host, 26), 0, 0);

        View cancel = button(host, T.of("Отмена"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Do not nag about the same version again; the settings row still offers it.
                prefs.offeredVersion(release.version);
                dialog.dismiss();
            }
        });
        row.addView(cancel);

        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ulp.leftMargin = dp(host, 14);
        View update = button(host, T.of("Установить"), true);
        update.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                prefs.offeredVersion(release.version);
                download(host, release);
            }
        });
        update.setLayoutParams(ulp);
        row.addView(update);
        box.addView(row);

        Ui.rtl(box);
        dialog.setContentView(box);
        dialog.setCancelable(true);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dialog.getWindow().setGravity(Gravity.CENTER);
            android.util.DisplayMetrics dm = host.getResources().getDisplayMetrics();
            dialog.getWindow().setLayout(dm.widthPixels, dm.heightPixels);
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
        b.setAllCaps(true);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(dp(host, 190));
        b.setPadding(dp(host, 22), dp(host, 12), dp(host, 22), dp(host, 12));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(Ui.accent(new Prefs(host)));
        b.setBackground(face(host, primary, false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(host, primary, focused));
            }
        });
        return b;
    }

    private static GradientDrawable face(Activity host, boolean primary, boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(host, 6));
        if (focused) {
            d.setColor(Ui.focusSurface(new Prefs(host)));
            d.setStroke(dp(host, 2), Ui.accent(new Prefs(host)));
        } else {
            d.setColor(0x00000000);
            d.setStroke(dp(host, 1), 0xFF3A3A42);
        }
        return d;
    }

    private static int dp(Activity host, int value) {
        return Math.round(value * host.getResources().getDisplayMetrics().density);
    }
}
