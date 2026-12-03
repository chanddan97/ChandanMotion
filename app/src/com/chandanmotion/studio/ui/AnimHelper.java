package com.chandanmotion.studio.ui;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** Reusable spring touch, stagger entrance, and glow pulse animations for all UI controls. */
public class AnimHelper {

    public static void applySpringTouch(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View view, MotionEvent ev) {
                int act = ev.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.94f).scaleY(0.94f).alpha(0.88f)
                            .setDuration(90).setInterpolator(new DecelerateInterpolator()).start();
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).alpha(1f)
                            .setDuration(180).setInterpolator(new OvershootInterpolator(1.8f)).start();
                }
                return false;
            }
        });
    }

    public static void staggerIn(View v, int index) {
        v.setAlpha(0f);
        v.setTranslationY(36f);
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(Math.min(450, index * 55L))
                .setDuration(380)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }

    public static ObjectAnimator pulseGlow(View v) {
        ObjectAnimator anim = ObjectAnimator.ofPropertyValuesHolder(
                v,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.025f, 1f),
                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.025f, 1f)
        );
        anim.setDuration(2200);
        anim.setRepeatCount(ObjectAnimator.INFINITE);
        anim.start();
        return anim;
    }
}
