package com.chandanmotion.studio.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.chandanmotion.studio.model.Element;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FilmRenderer;

/** Live Canvas preview surface with interactive Tap-to-Select & Drag-to-Move element editing. */
public class FilmView extends View {
    public interface ElementListener {
        void onElementSelected(Element el);
        void onElementMoved(Element el);
    }

    private Project project;
    private FilmRenderer renderer;
    private long timeMs = 0;
    private boolean editMode = false;
    private Element selectedEl = null;
    private ElementListener elementListener;

    private float dragStartX, dragStartY, elStartX, elStartY;
    private final RectF stageRect = new RectF();

    public FilmView(Context ctx) {
        super(ctx);
    }

    public void setProject(Project p) {
        this.project = p;
        if (this.renderer != null) this.renderer.clearCache();
        this.renderer = new FilmRenderer(getContext(), p);
        this.selectedEl = null;
        invalidate();
    }

    public FilmRenderer getRenderer() {
        return renderer;
    }

    public void setLogo(Bitmap b) {
        if (renderer != null) renderer.setLogo(b);
        invalidate();
    }

    public void setTime(long ms) {
        this.timeMs = ms;
        invalidate();
    }

    public void setEditMode(boolean edit) {
        this.editMode = edit;
        if (!edit && renderer != null) {
            renderer.selectedElementId = "";
            selectedEl = null;
        }
        invalidate();
    }

    public boolean isEditMode() {
        return editMode;
    }

    public void setSafeZone(boolean show) {
        if (renderer != null) renderer.showSafeZone = show;
        invalidate();
    }

    public void setElementListener(ElementListener l) {
        this.elementListener = l;
    }

    public void selectElement(Element el) {
        this.selectedEl = el;
        if (renderer != null) {
            renderer.selectedElementId = el != null ? el.id : "";
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int vw = getWidth(), vh = getHeight();
        if (vw <= 0 || vh <= 0 || project == null || renderer == null) return;

        float targetAspect = project.w / (float) Math.max(1, project.h);
        float viewAspect = vw / (float) vh;
        float sw, sh;
        if (viewAspect > targetAspect) {
            sh = vh;
            sw = sh * targetAspect;
        } else {
            sw = vw;
            sh = sw / targetAspect;
        }
        float left = (vw - sw) * 0.5f;
        float top = (vh - sh) * 0.5f;
        stageRect.set(left, top, left + sw, top + sh);

        canvas.save();
        canvas.translate(left, top);
        canvas.scale(sw / project.w, sh / project.h);
        // Clip to project bounds
        canvas.clipRect(0, 0, project.w, project.h);
        // Create virtual canvas scaling via save/clip so FilmRenderer draws at project.w x project.h
        canvas.restore();

        // Draw offscreen or directly using scaled matrix? Canvas.getWidth() returns view width,
        // so let's render into a reusable stage bitmap sized to view-fitted stage for crisp exact coordinates!
        if (stageBmp == null || stageBmp.getWidth() != Math.max(2, Math.round(sw))
                || stageBmp.getHeight() != Math.max(2, Math.round(sh))) {
            if (stageBmp != null) stageBmp.recycle();
            stageBmp = Bitmap.createBitmap(Math.max(2, Math.round(sw)), Math.max(2, Math.round(sh)), Bitmap.Config.ARGB_8888);
            stageCanvas = new Canvas(stageBmp);
        }
        stageBmp.eraseColor(0xFF000000);
        renderer.draw(stageCanvas, timeMs);
        canvas.drawBitmap(stageBmp, null, stageRect, null);
    }

    private Bitmap stageBmp;
    private Canvas stageCanvas;

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!editMode || renderer == null || stageRect.width() <= 0) {
            return super.onTouchEvent(ev);
        }
        float nx = (ev.getX() - stageRect.left) / stageRect.width();
        float ny = (ev.getY() - stageRect.top) / stageRect.height();

        int act = ev.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            Element hit = renderer.hitTest(nx, ny, timeMs);
            selectedEl = hit;
            renderer.selectedElementId = hit != null ? hit.id : "";
            if (hit != null) {
                dragStartX = nx;
                dragStartY = ny;
                elStartX = hit.x;
                elStartY = hit.y;
                if (elementListener != null) elementListener.onElementSelected(hit);
            } else {
                if (elementListener != null) elementListener.onElementSelected(null);
            }
            invalidate();
            return true;
        } else if (act == MotionEvent.ACTION_MOVE && selectedEl != null) {
            selectedEl.x = Math.max(0.05f, Math.min(0.95f, elStartX + (nx - dragStartX)));
            selectedEl.y = Math.max(0.05f, Math.min(0.95f, elStartY + (ny - dragStartY)));
            invalidate();
            if (elementListener != null) elementListener.onElementMoved(selectedEl);
            return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (renderer != null) renderer.clearCache();
        if (stageBmp != null) {
            stageBmp.recycle();
            stageBmp = null;
        }
    }
}
