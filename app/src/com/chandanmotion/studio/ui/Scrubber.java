package com.chandanmotion.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Project;

/** Custom timeline scrubber with scene boundary ticks and glowing gold playhead. */
public class Scrubber extends View {
    public interface Listener {
        void onSeek(long ms, boolean fromUser);
    }

    private Project project;
    private long currentMs;
    private Listener listener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Scrubber(Context ctx) {
        super(ctx);
    }

    public void setProject(Project p) {
        this.project = p;
        invalidate();
    }

    public void setTime(long ms) {
        this.currentMs = ms;
        invalidate();
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    @Override
    protected void onMeasure(int ws, int hs) {
        setMeasuredDimension(MeasureSpec.getSize(ws), Theme.dp(getContext(), 32));
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0) return;
        float pad = Theme.dp(getContext(), 12);
        float trackW = Math.max(1f, w - pad * 2);
        float cy = h * 0.5f;
        long total = project == null ? 5000 : Math.max(1000, project.endMs());
        float frac = Math.max(0f, Math.min(1f, currentMs / (float) total));

        // Base track
        p.setColor(0xFF232D45);
        c.drawRoundRect(pad, cy - 3, pad + trackW, cy + 3, 3, 3, p);

        // Scene tick marks
        if (project != null) {
            p.setColor(0x7722D3EE);
            for (Cue cue : project.cues) {
                float tx = pad + trackW * Math.min(1f, cue.start / (float) total);
                c.drawRect(tx - 1, cy - 7, tx + 1, cy + 7, p);
            }
        }

        // Progress fill
        p.setColor(Theme.GOLD);
        c.drawRoundRect(pad, cy - 3, pad + trackW * frac, cy + 3, 3, 3, p);

        // Playhead knob
        float kx = pad + trackW * frac;
        p.setColor(0x44F5B731);
        c.drawCircle(kx, cy, Theme.dp(getContext(), 10), p);
        p.setColor(Theme.GOLD);
        c.drawCircle(kx, cy, Theme.dp(getContext(), 6), p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int act = ev.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE || act == MotionEvent.ACTION_UP) {
            float pad = Theme.dp(getContext(), 12);
            float trackW = Math.max(1f, getWidth() - pad * 2);
            float frac = Math.max(0f, Math.min(1f, (ev.getX() - pad) / trackW));
            long total = project == null ? 5000 : Math.max(1000, project.endMs());
            long ms = Math.round(total * frac);
            currentMs = ms;
            invalidate();
            if (listener != null) listener.onSeek(ms, true);
            return true;
        }
        return super.onTouchEvent(ev);
    }
}
