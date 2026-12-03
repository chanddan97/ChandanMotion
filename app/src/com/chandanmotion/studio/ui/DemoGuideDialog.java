package com.chandanmotion.studio.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import com.chandanmotion.studio.R;
import com.chandanmotion.studio.render.FontManager;

/**
 * Full-screen built-in Demo Video Guide player playing R.raw.demo_guide
 * with Play/Pause, SeekBar, and quick chapter buttons.
 */
public class DemoGuideDialog {

    public static void show(final Context ctx) {
        final Dialog dlg = new Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);
        Theme.pad(root, ctx, 14, 16, 14, 14);

        // Top bar
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("▶  ChandanMotion — শুরু থেকে শেষ গাইড");
        title.setTextColor(Theme.GOLD);
        title.setTextSize(16);
        title.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView close = new TextView(ctx);
        close.setText("✕ বন্ধ");
        close.setTextColor(Theme.TEXT);
        close.setTextSize(13);
        close.setBackground(Theme.cardBg(ctx, Theme.CARD_ALT, Theme.BORDER, 10));
        Theme.pad(close, ctx, 12, 6, 12, 6);
        AnimHelper.applySpringTouch(close);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { dlg.dismiss(); }
        });
        top.addView(close);
        root.addView(top);

        // VideoView container
        final VideoView video = new VideoView(ctx);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        vlp.topMargin = Theme.dp(ctx, 10);
        vlp.bottomMargin = Theme.dp(ctx, 10);
        root.addView(video, vlp);

        // SeekBar + Play/Pause
        LinearLayout ctrl = new LinearLayout(ctx);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.setGravity(Gravity.CENTER_VERTICAL);
        ctrl.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 14));
        Theme.pad(ctrl, ctx, 10, 8, 10, 8);

        final TextView playBtn = new TextView(ctx);
        playBtn.setText("❚❚");
        playBtn.setTextColor(Theme.TEXT_DARK);
        playBtn.setTextSize(14);
        playBtn.setGravity(Gravity.CENTER);
        playBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10));
        Theme.pad(playBtn, ctx, 14, 8, 14, 8);
        AnimHelper.applySpringTouch(playBtn);
        ctrl.addView(playBtn);

        final SeekBar seek = new SeekBar(ctx);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = Theme.dp(ctx, 8);
        ctrl.addView(seek, slp);
        root.addView(ctrl);

        // Step chapter quick-jump chips
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(ctx);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(chips, ctx, 0, 10, 0, 4);

        final String[] chNames = {"Intro", "১. ছবি দিন", "২. সেটআপ", "৩. ভয়েস সুইচ", "৪. Plan", "৫. Auto-Detect", "৬. Full JSON", "৭. Cartesia + সিঙ্ক", "৮. এডিট ও Export"};
        final int[] chMs = {0, 4500, 9500, 14500, 19500, 24500, 29500, 34500, 39500};
        for (int i = 0; i < chNames.length; i++) {
            final int ms = chMs[i];
            TextView ch = new TextView(ctx);
            ch.setText(chNames[i]);
            ch.setTextColor(Theme.CYAN);
            ch.setTextSize(12);
            ch.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            ch.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 16));
            Theme.pad(ch, ctx, 12, 6, 12, 6);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = Theme.dp(ctx, 8);
            AnimHelper.applySpringTouch(ch);
            ch.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    video.seekTo(ms);
                    if (!video.isPlaying()) { video.start(); playBtn.setText("❚❚"); }
                }
            });
            chips.addView(ch, clp);
        }
        hsv.addView(chips);
        root.addView(hsv);

        Uri uri = Uri.parse("android.resource://" + ctx.getPackageName() + "/" + R.raw.demo_guide);
        video.setVideoURI(uri);

        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable tick = new Runnable() {
            public void run() {
                try {
                    if (video.getDuration() > 0) {
                        seek.setMax(video.getDuration());
                        seek.setProgress(video.getCurrentPosition());
                    }
                } catch (Exception ignored) {}
                h.postDelayed(this, 250);
            }
        };

        video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            public void onPrepared(MediaPlayer mp) {
                mp.setLooping(true);
                seek.setMax(mp.getDuration());
                video.start();
                h.post(tick);
            }
        });

        playBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (video.isPlaying()) {
                    video.pause();
                    playBtn.setText("▶");
                } else {
                    video.start();
                    playBtn.setText("❚❚");
                }
            }
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) video.seekTo(progress);
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });

        dlg.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface d) {
                h.removeCallbacks(tick);
                try { video.stopPlayback(); } catch (Exception ignored) {}
            }
        });

        dlg.setContentView(root);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }
        dlg.show();
    }
}
