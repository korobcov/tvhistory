package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Modal dialogs shared by SettingsActivity (text input, proxy, confirmation, Plex OAuth PIN). */
final class SettingsDialogs {

    interface TextSaver {
        void save(String value);
    }

    interface FocusRefresher {
        void onDone(String focusLabel);
    }

    static void askPlexLogin(final Activity host, final Prefs prefs, final FocusRefresher done) {
        final Dialog d = new Dialog(host);
        LinearLayout box = dialogBox(host);

        TextView t = new TextView(host);
        t.setText(T.of("Вход в Plex"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        final TextView status = new TextView(host);
        status.setText(T.of("Создаю код входа…"));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        status.setTextColor(0xFF8C96A6);
        status.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 12));
        box.addView(status);

        final TextView codeView = new TextView(host);
        codeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        codeView.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        codeView.setTextColor(0xFFFFFFFF);
        codeView.setGravity(Gravity.CENTER);
        codeView.setPadding(0, Ui.dp(host, 6), 0, Ui.dp(host, 4));
        codeView.setVisibility(View.GONE);
        box.addView(codeView);

        final TextView hint = new TextView(host);
        hint.setText(T.of("Откройте plex.tv/link на телефоне или компьютере и введите код."));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C96A6);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, 0, 0, Ui.dp(host, 12));
        hint.setVisibility(View.GONE);
        box.addView(hint);

        final boolean[] cancelled = {false};
        View cancel = dialogButton(host, prefs, T.of("Отмена"));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                cancelled[0] = true;
                d.dismiss();
            }
        });
        box.addView(cancel);

        d.setContentView(box);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setGravity(Gravity.CENTER);
            d.getWindow().setLayout(Ui.dp(host, 700), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface di) { cancelled[0] = true; }
        });

        final String clientId = prefs.plexClientId();
        // Dedicated thread: long-polls Plex OAuth PIN for up to 5 minutes.
        new Thread(new Runnable() {
            @Override public void run() {
                final String[] pin = Plex.createPin(clientId);
                if (cancelled[0] || host.isFinishing()) return;
                if (pin == null) {
                    host.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (host.isFinishing() || !d.isShowing()) return;
                            status.setText(T.of("Не удалось создать код. Проверьте интернет."));
                        }
                    });
                    return;
                }
                final String pinId = pin[0];
                final String code = pin[1];
                host.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (host.isFinishing() || !d.isShowing()) return;
                        status.setText(T.of("Жду подтверждения…"));
                        codeView.setText(code);
                        codeView.setVisibility(View.VISIBLE);
                        hint.setVisibility(View.VISIBLE);
                    }
                });
                for (int i = 0; i < 150 && !cancelled[0] && !host.isFinishing(); i++) {
                    String token = Plex.pollPin(clientId, pinId);
                    if (token != null) {
                        final String tkn = token;
                        host.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (host.isFinishing() || cancelled[0]) return;
                                prefs.plexToken(tkn);
                                if (d.isShowing()) d.dismiss();
                                done.onDone(T.of("Plex"));
                                Toast.makeText(host, T.of("Plex подключён"), Toast.LENGTH_SHORT).show();
                            }
                        });
                        return;
                    }
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                host.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (host.isFinishing() || !d.isShowing()) return;
                        status.setText(T.of("Код истёк. Попробуйте ещё раз."));
                    }
                });
            }
        }, "plex-oauth").start();
    }

    static void askProxy(final Activity host, final Prefs prefs, final boolean images,
                         final FocusRefresher done) {
        final String rowLabel = T.of(images ? "Свой прокси картинок" : "Свой прокси API");
        askInput(host, prefs, rowLabel,
                T.of(images
                        ? "Например https://imagetmdb.com — адрес, к которому дописывается путь картинки"
                        : "Например https://apitmdb.cub.red/3 — адрес, к которому дописывается путь запроса"),
                images ? prefs.tmdbImageProxy() : prefs.tmdbApiProxy(),
                null, 700, true, new TextSaver() {
                    @Override public void save(String raw) {
                        String value = Proxy.trimEnd(raw);
                        if (images) prefs.tmdbImageProxy(value); else prefs.tmdbApiProxy(value);
                    }
                }, rowLabel, done);
    }

    static void askText(final Activity host, final Prefs prefs, final String heading, String hintText,
                        String current, String placeholder, final TextSaver saver,
                        final String focusLabel, final FocusRefresher done) {
        askInput(host, prefs, T.of(heading), T.of(hintText), current, placeholder, 720, false, saver,
                T.of(focusLabel), done);
    }

    private static void askInput(final Activity host, final Prefs prefs, String heading, String hintText,
                                 String current, String placeholder, int widthDp, boolean centerWindow,
                                 final TextSaver saver, final String focusLabel, final FocusRefresher done) {
        final Dialog d = new Dialog(host);
        LinearLayout box = dialogBox(host);

        TextView t = new TextView(host);
        t.setText(heading);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(host);
        hint.setText(hintText);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C96A6);
        hint.setPadding(0, Ui.dp(host, 6), 0, Ui.dp(host, 12));
        box.addView(hint);

        final EditText input = new EditText(host);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(current == null ? "" : current);
        input.setSelection(input.getText().length());
        if (placeholder != null) {
            input.setHint(placeholder);
            input.setHintTextColor(0xFF6E7685);
        }
        input.setTextColor(0xFFE8E8EA);
        styleInput(host, input);
        box.addView(input);

        LinearLayout buttons = new LinearLayout(host);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, Ui.dp(host, 16), 0, 0);

        View save = dialogButton(host, prefs, T.of("Сохранить"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                saver.save(input.getText().toString());
                d.dismiss();
                if (done != null) done.onDone(focusLabel);
            }
        });
        buttons.addView(save);

        View cancel = dialogButton(host, prefs, T.of("Отмена"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(host, centerWindow ? 14 : 12);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            if (centerWindow) d.getWindow().setGravity(Gravity.CENTER);
            d.getWindow().setLayout(Ui.dp(host, widthDp), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        input.requestFocus();
    }

    static void askConfirm(final Activity host, final Prefs prefs, String titleText, String subtitleText,
                           final String focusLabel, final Runnable onConfirm, final FocusRefresher done) {
        final Dialog d = new Dialog(host);
        LinearLayout box = dialogBox(host);

        TextView t = new TextView(host);
        t.setText(titleText);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView sub = new TextView(host);
        sub.setText(subtitleText);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 16));
        box.addView(sub);

        LinearLayout buttons = new LinearLayout(host);
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        View ok = dialogButton(host, prefs, T.of("Очистить"));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                onConfirm.run();
                d.dismiss();
                if (done != null) done.onDone(focusLabel);
            }
        });
        buttons.addView(ok);

        View cancel = dialogButton(host, prefs, T.of("Отмена"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(host, 12);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setLayout(Ui.dp(host, 640), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        ok.requestFocus();
    }

    static LinearLayout dialogBox(Activity host) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(host, 28), Ui.dp(host, 22), Ui.dp(host, 28), Ui.dp(host, 22));
        box.setBackground(Ui.roundStroke(0xF5181C24, Ui.dp(host, 14), Ui.dp(host, 1), 0x29FFFFFF));
        Ui.rtl(box);
        return box;
    }

    static void styleInput(Activity host, EditText input) {
        input.setBackground(Ui.roundStroke(0xFF232834, Ui.dp(host, 8), Ui.dp(host, 1), 0x38FFFFFF));
        input.setPadding(Ui.dp(host, 14), Ui.dp(host, 10), Ui.dp(host, 14), Ui.dp(host, 10));
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    }

    static View dialogButton(final Activity host, final Prefs prefs, String label) {
        final TextView b = new TextView(host);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(host, 24), Ui.dp(host, 12), Ui.dp(host, 24), Ui.dp(host, 12));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(dialogBtnFace(host, prefs, false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(dialogBtnFace(host, prefs, focused));
                b.setTextColor(focused ? 0xFFFFFFFF : 0xFFE6E1E6);
            }
        });
        return b;
    }

    private static Drawable dialogBtnFace(Activity host, Prefs prefs, boolean focused) {
        return Ui.roundStroke(focused ? 0xFF283442 : 0xFF222630,
                Ui.dp(host, 10), Ui.dp(host, focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x26FFFFFF);
    }

    private SettingsDialogs() {}
}
