package org.telegram.ui.Components;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;

/** The account's avatar in the header of the chat list: tap, long press, and a swipe in any direction to change the account. */
@SuppressLint("ViewConstructor")
public class AccountAvatarView extends BackupImageView {

    private final Utilities.Callback<Boolean> onSwipe;
    private final int touchSlop;
    private float startX, startY;
    private boolean swiping;

    /** @param onSwipe true for the next account (left or up), false for the previous one (right or down) */
    public AccountAvatarView(Context context, Utilities.Callback<Boolean> onSwipe) {
        super(context);
        this.onSwipe = onSwipe;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            startX = event.getRawX();
            startY = event.getRawY();
            swiping = false;
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            return super.onTouchEvent(event);
        }

        final float dx = event.getRawX() - startX, dy = event.getRawY() - startY;
        final boolean horizontal = Math.abs(dx) >= Math.abs(dy);
        final float distance = horizontal ? dx : dy;

        if (action == MotionEvent.ACTION_MOVE && !swiping && Math.abs(distance) > touchSlop) {
            swiping = true;
            // neither a tap nor a long press any more
            final MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.onTouchEvent(cancel);
            cancel.recycle();
        }
        if (!swiping) {
            return super.onTouchEvent(event);
        }

        if (action == MotionEvent.ACTION_MOVE) {
            final float shift = Utilities.clamp(distance / 4f, AndroidUtilities.dp(8), -AndroidUtilities.dp(8));
            setTranslationX(horizontal ? shift : 0);
            setTranslationY(horizontal ? 0 : shift);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            swiping = false;
            animate().translationX(0).translationY(0).setDuration(150).start();
            if (action == MotionEvent.ACTION_UP && Math.abs(distance) >= AndroidUtilities.dp(24)) {
                try {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                } catch (Exception ignored) {}
                onSwipe.run(distance < 0);
            }
        }
        return true;
    }
}
