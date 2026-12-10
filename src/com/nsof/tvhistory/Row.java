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
 * every other row keeps its margin. Here, after the focus moves, the row is moved onto the nearest
 * card boundary that still keeps the focused card whole, so the left card always sits on the same
 * margin the row has at rest.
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

    @Override public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        if (step <= 0) return;
        int width = getWidth();
        if (width <= 0) return;
        int shift = getScrollX();
        int left = focused.getLeft();
        int right = focused.getRight();
        View content = getChildAt(0);
        int max = content == null ? 0 : Math.max(0, content.getWidth() - width);

        // The two boundaries around the current position; take the one closest to it that still
        // shows the focused card whole.
        int base = (shift / step) * step;
        int target = shift;
        int best = Integer.MAX_VALUE;
        for (int c = base; c <= base + step; c += step) {
            int at = Math.max(0, Math.min(c, max));
            if (left < at || right > at + width) continue;
            int distance = Math.abs(at - shift);
            if (distance < best) {
                best = distance;
                target = at;
            }
        }
        if (target != shift) scrollTo(target, 0);
    }

    /**
     * The row must not paint outside itself. The page above it turns child clipping off so a focused
     * card may grow, and a scrolled row would then leave the tail of the previous card in the page
     * margin.
     */
    @Override protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        // The canvas arrives already shifted by the row's scroll, so the visible window is drawn
        // at the scroll offset, not at zero.
        canvas.clipRect(getScrollX(), getScrollY(),
                getScrollX() + getWidth(), getScrollY() + getHeight());
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }
}
