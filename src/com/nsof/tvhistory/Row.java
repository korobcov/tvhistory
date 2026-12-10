package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.widget.HorizontalScrollView;

/**
 * A shelf row that scrolls by whole cards.
 *
 * The system scrolls a row just far enough to show the focused card, and the leftover pixels leave
 * the card on the left cut off at the screen edge: the row then starts flush against the edge while
 * every other row keeps its margin. Here, after the focus moves, the row is moved onto a card
 * boundary that still keeps the focused card whole, so the left card always sits on the same margin
 * the row has at rest.
 */
final class Row extends HorizontalScrollView {

    /** Card width plus the gap after it; zero until the row is filled. */
    private int step;

    Row(Context context) {
        super(context);
    }

    void setStep(int px) {
        step = px;
    }

    /** The last card of the row: Right must not jump into the shelf below. */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (e.getAction() == android.view.KeyEvent.ACTION_DOWN
                && e.getKeyCode() == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
            View focus = findFocus();
            if (focus != null && focus.getParent() instanceof android.view.ViewGroup) {
                android.view.ViewGroup parent = (android.view.ViewGroup) focus.getParent();
                if (parent.indexOfChild(focus) == parent.getChildCount() - 1) return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        // The system may scroll once more after this callback, inside the same key event, so the
        // row is aligned on the next frame — by then every scroll of this event has been applied.
        final View card = focused;
        post(new Runnable() {
            @Override public void run() {
                align(card);
            }
        });
    }

    private void align(View focused) {
        if (step <= 0) return;
        int width = getWidth();
        if (width <= 0) return;
        View content = getChildAt(0);
        int max = content == null ? 0 : Math.max(0, content.getWidth() - width);

        // A boundary that keeps the card whole lies between "the card's right edge at the window's
        // right edge" and "the card's left edge at the window's left edge".
        int lo = Math.max(0, focused.getRight() - width);
        int hi = Math.min(max, Math.max(0, focused.getLeft()));
        if (lo > hi) return;

        // Nearest such boundary to where the system left the row.
        int target = Math.min(Math.max(getScrollX(), lo), hi);
        target = (target / step) * step;
        if (target < lo) target += step;
        if (target > hi) target -= step;
        if (target < 0) target = 0;
        if (target > max) target = max;

        if (target != getScrollX()) scrollTo(target, 0);
    }

    /**
     * The row must not paint outside itself: a focused card may grow, so the page above turns child
     * clipping off, and a scrolled row would then leave the tail of the previous card in the page
     * margin.
     */
    @Override protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        // The canvas arrives already shifted by the row's scroll, so the visible window is drawn at
        // the scroll offset, not at zero.
        canvas.clipRect(getScrollX(), getScrollY(),
                getScrollX() + getWidth(), getScrollY() + getHeight());
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }
}
