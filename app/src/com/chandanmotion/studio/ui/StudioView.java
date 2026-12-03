package com.chandanmotion.studio.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.chandanmotion.studio.audio.Sfx;
import com.chandanmotion.studio.audio.VoiceSync;
import com.chandanmotion.studio.data.MotionJson;
import com.chandanmotion.studio.data.ProjectStore;
import com.chandanmotion.studio.data.Prompts;
import com.chandanmotion.studio.data.SrtParser;
import com.chandanmotion.studio.export.VideoExporter;
import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Element;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FontManager;

import java.io.File;
import java.util.Locale;

/**
 * Full Video Production Studio: Multi-Scene Storyboard, Live Canvas Preview,
 * Tap-to-Edit Element Inspector, Cartesia + Voice Auto-Sync, { } Code Editor, and MP4 Export.
 */
public class StudioView extends FrameLayout {

    public interface Actions {
        void onBack();
        void onPickVoice();
        void onPickLogo();
        void onCopyAndOpenCartesia(String script);
        void onCopyText(String text, String toast);
    }

    private final Project project;
    private final Actions actions;

    private final FilmView filmView;
    private final Scrubber scrubber;
    private final TextView playBtn;
    private final TextView timeTxt;
    private final TextView editToggleBtn;
    private final LinearLayout sceneChipsRow;
    private final LinearLayout inspectorBox;
    private final TextView voiceStatusTxt;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean playing = false;
    private long playStartWallMs;
    private long playBaseTimeMs;
    private long currentMs = 0;
    private int lastSfxCueIdx = -1;
    private MediaPlayer voicePlayer;
    private MediaPlayer bgmPlayer;
    private TextView bgmStatusTxt;
    private Element selectedEl;

    private final Runnable loop = new Runnable() {
        public void run() {
            if (!playing) return;
            long dur = Math.max(1500, project.endMs());
            long elapsed = SystemClock.uptimeMillis() - playStartWallMs;
            currentMs = playBaseTimeMs + elapsed;
            if (currentMs >= dur) {
                currentMs = 0;
                playBaseTimeMs = 0;
                playStartWallMs = SystemClock.uptimeMillis();
                lastSfxCueIdx = -1;
                if (voicePlayer != null) {
                    try { voicePlayer.seekTo(0); voicePlayer.start(); } catch (Exception ignored) {}
                }
            }
            filmView.setTime(currentMs);
            scrubber.setTime(currentMs);
            updateTimeLabel(currentMs, dur);

            // Live SFX trigger on scene boundary
            if (project.sfx) {
                for (int i = 0; i < project.cues.size(); i++) {
                    Cue c = project.cues.get(i);
                    if (currentMs >= c.start && currentMs <= c.end) {
                        if (i != lastSfxCueIdx) {
                            lastSfxCueIdx = i;
                            Sfx.play(Sfx.forCue(c, i));
                        }
                        break;
                    }
                }
            }
            handler.postDelayed(this, 33);
        }
    };

    public StudioView(final Context ctx, final Project p, final Actions actions) {
        super(ctx);
        this.project = p;
        this.actions = actions;
        setBackgroundColor(Theme.BG);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        // 1. Top Toolbar
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(Theme.SURFACE);
        Theme.pad(top, ctx, 10, 10, 10, 10);

        TextView back = new TextView(ctx);
        back.setText("←");
        back.setTextColor(Theme.CYAN);
        back.setTextSize(18);
        Theme.pad(back, ctx, 8, 4, 12, 4);
        AnimHelper.applySpringTouch(back);
        back.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { stopPlayback(); actions.onBack(); }
        });
        top.addView(back);

        TextView title = new TextView(ctx);
        title.setText(p.name == null || p.name.isEmpty() ? "ChandanMotion Studio" : p.name);
        title.setTextColor(Theme.TEXT);
        title.setTextSize(15);
        title.setSingleLine(true);
        title.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView codeBtn = topChip(ctx, "{ } Code", Theme.CYAN);
        codeBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { openCodeEditor(); }
        });
        top.addView(codeBtn);

        TextView multiBtn = topChip(ctx, "🎬 সব সিন", Theme.VIOLET);
        multiBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { openMultiScenePreview(); }
        });
        top.addView(multiBtn);

        TextView saveBtn = topChip(ctx, "Save", Theme.EMERALD);
        saveBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                ProjectStore.save(ctx, project);
                Toast.makeText(ctx, "প্রজেক্ট সেভ হয়েছে", Toast.LENGTH_SHORT).show();
            }
        });
        top.addView(saveBtn);

        TextView exportBtn = new TextView(ctx);
        exportBtn.setText("Export");
        exportBtn.setTextColor(Theme.TEXT_DARK);
        exportBtn.setTextSize(12);
        exportBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        exportBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10));
        Theme.pad(exportBtn, ctx, 12, 7, 12, 7);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.leftMargin = Theme.dp(ctx, 6);
        AnimHelper.applySpringTouch(exportBtn);
        exportBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { startExportDialog(); }
        });
        top.addView(exportBtn, elp);
        root.addView(top);

        // 2. Multi-Scene Storyboard Chips
        HorizontalScrollView sceneScroll = new HorizontalScrollView(ctx);
        sceneScroll.setHorizontalScrollBarEnabled(false);
        sceneScroll.setBackgroundColor(0xFF0C111C);
        sceneChipsRow = new LinearLayout(ctx);
        sceneChipsRow.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(sceneChipsRow, ctx, 10, 8, 10, 8);
        sceneScroll.addView(sceneChipsRow);
        root.addView(sceneScroll);

        // 3. Live Canvas Preview
        FrameLayout stageWrap = new FrameLayout(ctx);
        stageWrap.setBackgroundColor(0xFF04060A);
        filmView = new FilmView(ctx);
        filmView.setProject(project);
        loadLogoIfPresent();
        stageWrap.addView(filmView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        editToggleBtn = new TextView(ctx);
        editToggleBtn.setText("✎ Edit চালু");
        editToggleBtn.setTextColor(Theme.TEXT_DARK);
        editToggleBtn.setTextSize(12);
        editToggleBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        editToggleBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 16));
        Theme.pad(editToggleBtn, ctx, 12, 6, 12, 6);
        FrameLayout.LayoutParams edLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        edLp.setMargins(Theme.dp(ctx, 10), 0, 0, Theme.dp(ctx, 10));
        AnimHelper.applySpringTouch(editToggleBtn);
        editToggleBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                boolean next = !filmView.isEditMode();
                filmView.setEditMode(next);
                if (next && playing) togglePlay();
                editToggleBtn.setText(next ? "✓ Edit চলছে (ট্যাপ করুন)" : "✎ Edit চালু");
                editToggleBtn.setBackground(next
                        ? Theme.gradBtn(ctx, Theme.CYAN, 0xFF0891B2, 16)
                        : Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 16));
                if (!next) inspectorBox.setVisibility(GONE);
            }
        });
        stageWrap.addView(editToggleBtn, edLp);
        root.addView(stageWrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Theme.dp(ctx, 270)));

        filmView.setElementListener(new FilmView.ElementListener() {
            public void onElementSelected(Element el) {
                selectedEl = el;
                buildInspector(el);
            }
            public void onElementMoved(Element el) {
                // Live drag feedback
            }
        });

        // 4. Playback Controls & Scrubber
        LinearLayout playRow = new LinearLayout(ctx);
        playRow.setOrientation(LinearLayout.HORIZONTAL);
        playRow.setGravity(Gravity.CENTER_VERTICAL);
        playRow.setBackgroundColor(Theme.SURFACE);
        Theme.pad(playRow, ctx, 10, 4, 10, 4);

        playBtn = new TextView(ctx);
        playBtn.setText("▶");
        playBtn.setTextColor(Theme.TEXT_DARK);
        playBtn.setTextSize(14);
        playBtn.setGravity(Gravity.CENTER);
        playBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10));
        Theme.pad(playBtn, ctx, 12, 6, 12, 6);
        AnimHelper.applySpringTouch(playBtn);
        playBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { togglePlay(); }
        });
        playRow.addView(playBtn);

        scrubber = new Scrubber(ctx);
        scrubber.setProject(project);
        scrubber.setListener(new Scrubber.Listener() {
            public void onSeek(long ms, boolean fromUser) {
                currentMs = ms;
                playBaseTimeMs = ms;
                playStartWallMs = SystemClock.uptimeMillis();
                filmView.setTime(ms);
                updateTimeLabel(ms, project.endMs());
                if (voicePlayer != null && fromUser) {
                    try { voicePlayer.seekTo((int) ms); } catch (Exception ignored) {}
                }
            }
        });
        playRow.addView(scrubber, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        timeTxt = new TextView(ctx);
        timeTxt.setTextColor(Theme.TEXT_DIM);
        timeTxt.setTextSize(11);
        timeTxt.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        updateTimeLabel(0, project.endMs());
        playRow.addView(timeTxt);
        root.addView(playRow);

        // 5. Bottom Controls Scroll Area
        ScrollView toolsScroll = new ScrollView(ctx);
        toolsScroll.setVerticalScrollBarEnabled(false);
        LinearLayout tools = new LinearLayout(ctx);
        tools.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(tools, ctx, 12, 10, 12, 24);

        // Element Inspector (visible when element tapped in Edit mode)
        inspectorBox = new LinearLayout(ctx);
        inspectorBox.setOrientation(LinearLayout.VERTICAL);
        inspectorBox.setVisibility(GONE);
        inspectorBox.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.GOLD, 12));
        Theme.pad(inspectorBox, ctx, 12, 10, 12, 10);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.bottomMargin = Theme.dp(ctx, 10);
        tools.addView(inspectorBox, ilp);

        // Voice & Auto-Sync Card
        LinearLayout voiceCard = new LinearLayout(ctx);
        voiceCard.setOrientation(LinearLayout.VERTICAL);
        voiceCard.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 14));
        Theme.pad(voiceCard, ctx, 12, 12, 12, 12);

        TextView vHead = new TextView(ctx);
        vHead.setText("🎙️ Voice ও অটো-সিঙ্ক (Cartesia / নিজস্ব)");
        vHead.setTextColor(Theme.GOLD);
        vHead.setTextSize(13);
        vHead.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        voiceCard.addView(vHead);

        voiceStatusTxt = new TextView(ctx);
        voiceStatusTxt.setTextSize(11);
        voiceStatusTxt.setTextColor(Theme.TEXT_DIM);
        Theme.pad(voiceStatusTxt, ctx, 0, 2, 0, 8);
        updateVoiceStatus();
        voiceCard.addView(voiceStatusTxt);

        LinearLayout vBtnRow = new LinearLayout(ctx);
        vBtnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView cartBtn = actionBtn(ctx, "Cartesia Copy", Theme.CYAN, Theme.TEXT_DARK);
        cartBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                actions.onCopyAndOpenCartesia(Prompts.buildCartesiaScript(project));
            }
        });
        vBtnRow.addView(cartBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView pickVBtn = actionBtn(ctx, "Voice দিন", Theme.CARD_ALT, Theme.TEXT);
        LinearLayout.LayoutParams pvlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        pvlp.leftMargin = Theme.dp(ctx, 6);
        pickVBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onPickVoice(); }
        });
        vBtnRow.addView(pickVBtn, pvlp);

        TextView syncBtn = actionBtn(ctx, "⚡ মিলিয়ে দিন", Theme.EMERALD, Theme.TEXT_DARK);
        LinearLayout.LayoutParams sylp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        sylp.leftMargin = Theme.dp(ctx, 6);
        syncBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { runVoiceSync(); }
        });
        vBtnRow.addView(syncBtn, sylp);

        voiceCard.addView(vBtnRow);
        tools.addView(voiceCard);

        // Quick Toggles Row
        HorizontalScrollView tglScroll = new HorizontalScrollView(ctx);
        tglScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tglRow = new LinearLayout(ctx);
        tglRow.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(tglRow, ctx, 0, 10, 0, 6);

        tglRow.addView(toggleChip(ctx, "Subtitle", project.showSubtitle, new OnToggle() {
            public void onChanged(boolean on) { project.showSubtitle = on; filmView.invalidate(); }
        }));
        tglRow.addView(toggleChip(ctx, "SFX", project.sfx, new OnToggle() {
            public void onChanged(boolean on) { project.sfx = on; }
        }));
        tglRow.addView(toggleChip(ctx, "Particles", project.particles, new OnToggle() {
            public void onChanged(boolean on) { project.particles = on; filmView.invalidate(); }
        }));
        tglRow.addView(toggleChip(ctx, "Safe Zone", false, new OnToggle() {
            public void onChanged(boolean on) { filmView.setSafeZone(on); }
        }));
        TextView logoChip = topChip(ctx, "Logo দিন", Theme.VIOLET);
        logoChip.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onPickLogo(); }
        });
        tglRow.addView(logoChip);

        TextView explainChip = topChip(ctx, "🔍 JSON বুঝুন", Theme.GOLD);
        explainChip.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { openExplainJson(); }
        });
        tglRow.addView(explainChip);

        TextView fullChip = topChip(ctx, "⛶ ফুলস্ক্রিন প্রিভিউ", Theme.EMERALD);
        fullChip.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { openFullscreenPreview(); }
        });
        tglRow.addView(fullChip);

        TextView cartoonChip = topChip(ctx, "🎭 কার্টুন / স্টিকার", Theme.GOLD);
        cartoonChip.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { openCartoonStickerPicker(); }
        });
        tglRow.addView(cartoonChip);

        tglScroll.addView(tglRow);
        tools.addView(tglScroll);

        // In-Built Background Music & Audio Mixer + Trim Card
        LinearLayout bgmCard = new LinearLayout(ctx);
        bgmCard.setOrientation(LinearLayout.VERTICAL);
        bgmCard.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 14));
        Theme.pad(bgmCard, ctx, 12, 12, 12, 12);
        LinearLayout.LayoutParams bclp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bclp.topMargin = Theme.dp(ctx, 6);

        TextView bHead = new TextView(ctx);
        bHead.setText("🎵 In-Built মিউজিক ও অডিও মিক্সার / Trim");
        bHead.setTextColor(Theme.CYAN);
        bHead.setTextSize(13);
        bHead.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        bgmCard.addView(bHead);

        bgmStatusTxt = new TextView(ctx);
        bgmStatusTxt.setText("মিউজিক: " + project.bgmName);
        bgmStatusTxt.setTextColor(Theme.TEXT_DIM);
        bgmStatusTxt.setTextSize(11);
        Theme.pad(bgmStatusTxt, ctx, 0, 2, 0, 6);
        bgmCard.addView(bgmStatusTxt);

        HorizontalScrollView bgmScroll = new HorizontalScrollView(ctx);
        bgmScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout bgmRow = new LinearLayout(ctx);
        bgmRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] bgmFiles = {"none", "nasheed_ambient.m4a", "cinematic_epic.m4a", "lofi_chill.m4a", "tech_coder.m4a", "inspirational_piano.m4a"};
        final String[] bgmLbls = {"বন্ধ", "Nasheed", "Cinematic", "Lo-Fi", "Tech Coder", "Piano"};
        for (int i = 0; i < bgmFiles.length; i++) {
            final int idx = i;
            TextView bb = topChip(ctx, bgmLbls[i], bgmFiles[i].equals(project.bgmName) ? Theme.GOLD : Theme.TEXT_DIM);
            bb.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.bgmName = bgmFiles[idx];
                    bgmStatusTxt.setText("মিউজিক: " + bgmLbls[idx] + " (" + project.bgmName + ")");
                    ProjectStore.save(ctx, project);
                    if (playing) { stopPlayback(); togglePlay(); }
                }
            });
            bgmRow.addView(bb);
        }
        bgmScroll.addView(bgmRow);
        bgmCard.addView(bgmScroll);

        addMixerSlider(ctx, bgmCard, "Voice ভলিউম", Math.round(project.voiceVolume * 100), 150, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) {
                    project.voiceVolume = p / 100f;
                    if (voicePlayer != null) voicePlayer.setVolume(Math.min(1f, project.voiceVolume), Math.min(1f, project.voiceVolume));
                }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        addMixerSlider(ctx, bgmCard, "BGM মিউজিক ভলিউম", Math.round(project.bgmVolume * 100), 100, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) {
                    project.bgmVolume = p / 100f;
                    if (bgmPlayer != null) bgmPlayer.setVolume(project.bgmVolume, project.bgmVolume);
                }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        addMixerSlider(ctx, bgmCard, "Voice Trim Start (0–10s)", (int) (project.audioTrimStartMs / 100), 100, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) project.audioTrimStartMs = p * 100L;
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });

        tools.addView(bgmCard, bclp);

        // Visual FX Overlays Card (Rain / Snow / Bokeh / Vignette)
        LinearLayout fxCard = new LinearLayout(ctx);
        fxCard.setOrientation(LinearLayout.VERTICAL);
        fxCard.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 14));
        Theme.pad(fxCard, ctx, 12, 10, 12, 10);
        LinearLayout.LayoutParams fclp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        fclp.topMargin = Theme.dp(ctx, 8);

        TextView fxH = new TextView(ctx);
        fxH.setText("✨ ফ্রেম-বাই-ফ্রেম FX Overlay (" + project.fxOverlay + ")");
        fxH.setTextColor(Theme.VIOLET);
        fxH.setTextSize(12);
        fxH.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        fxCard.addView(fxH);

        HorizontalScrollView fxScroll = new HorizontalScrollView(ctx);
        fxScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout fxRow = new LinearLayout(ctx);
        fxRow.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(fxRow, ctx, 0, 6, 0, 0);
        final String[] fxKeys = {"none", "rain", "snow", "bokeh", "vignette"};
        final String[] fxLbls = {"বন্ধ", "🌧️ বৃষ্টি (Rain)", "❄️ তুষার (Snow)", "✨ Bokeh", "🎬 Vignette"};
        for (int i = 0; i < fxKeys.length; i++) {
            final int idx = i;
            TextView fb = topChip(ctx, fxLbls[i], fxKeys[i].equals(project.fxOverlay) ? Theme.GOLD : Theme.TEXT_DIM);
            fb.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.fxOverlay = fxKeys[idx];
                    fxH.setText("✨ ফ্রেম-বাই-ফ্রেম FX Overlay (" + fxLbls[idx] + ")");
                    ProjectStore.save(ctx, project);
                    filmView.invalidate();
                }
            });
            fxRow.addView(fb);
        }
        fxScroll.addView(fxRow);
        fxCard.addView(fxScroll);
        tools.addView(fxCard, fclp);

        toolsScroll.addView(tools);
        root.addView(toolsScroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        refreshSceneChips();
    }

    private interface OnToggle { void onChanged(boolean on); }

    private TextView toggleChip(final Context ctx, final String label, boolean init, final OnToggle cb) {
        final TextView tv = new TextView(ctx);
        final boolean[] state = {init};
        tv.setText((init ? "✓ " : "") + label);
        tv.setTextSize(12);
        tv.setTextColor(init ? Theme.TEXT_DARK : Theme.TEXT_DIM);
        tv.setBackground(init ? Theme.gradBtn(ctx, Theme.CYAN, 0xFF0891B2, 16)
                : Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 16));
        Theme.pad(tv, ctx, 12, 7, 12, 7);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Theme.dp(ctx, 8);
        tv.setLayoutParams(lp);
        AnimHelper.applySpringTouch(tv);
        tv.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                state[0] = !state[0];
                tv.setText((state[0] ? "✓ " : "") + label);
                tv.setTextColor(state[0] ? Theme.TEXT_DARK : Theme.TEXT_DIM);
                tv.setBackground(state[0] ? Theme.gradBtn(ctx, Theme.CYAN, 0xFF0891B2, 16)
                        : Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 16));
                cb.onChanged(state[0]);
            }
        });
        return tv;
    }

    private TextView topChip(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(12);
        tv.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        tv.setBackground(Theme.cardBg(ctx, Theme.CARD, color, 10));
        Theme.pad(tv, ctx, 9, 6, 9, 6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Theme.dp(ctx, 6);
        tv.setLayoutParams(lp);
        AnimHelper.applySpringTouch(tv);
        return tv;
    }

    private TextView actionBtn(Context ctx, String text, int bg, int fg) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(12);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        tv.setBackground(Theme.cardBg(ctx, bg, 0, 10));
        Theme.pad(tv, ctx, 8, 10, 8, 10);
        AnimHelper.applySpringTouch(tv);
        return tv;
    }

    public void refreshSceneChips() {
        sceneChipsRow.removeAllViews();
        final Context ctx = getContext();
        for (int i = 0; i < project.cues.size(); i++) {
            final int sceneIdx = i;
            final Cue c = project.cues.get(i);
            TextView ch = new TextView(ctx);
            ch.setText(String.format(Locale.US, "%d. %s %.1fs", i + 1,
                    (c.name == null || c.name.isEmpty() ? "Scene" : c.name), c.durMs() / 1000.0));
            ch.setTextColor(Theme.TEXT);
            ch.setTextSize(11);
            ch.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            ch.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 14));
            Theme.pad(ch, ctx, 10, 5, 10, 5);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Theme.dp(ctx, 6);
            AnimHelper.applySpringTouch(ch);
            ch.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    currentMs = c.start + 50;
                    playBaseTimeMs = currentMs;
                    playStartWallMs = SystemClock.uptimeMillis();
                    filmView.setTime(currentMs);
                    scrubber.setTime(currentMs);
                    updateTimeLabel(currentMs, project.endMs());
                }
            });
            ch.setOnLongClickListener(new OnLongClickListener() {
                public boolean onLongClick(View v) {
                    openSceneOptionsDialog(sceneIdx);
                    return true;
                }
            });
            sceneChipsRow.addView(ch, lp);
        }

        // Add Scene button
        TextView addSc = new TextView(ctx);
        addSc.setText("＋ সিন");
        addSc.setTextColor(Theme.GOLD);
        addSc.setTextSize(11);
        addSc.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        addSc.setBackground(Theme.cardBg(ctx, Theme.CARD_ALT, Theme.GOLD, 14));
        Theme.pad(addSc, ctx, 10, 5, 10, 5);
        addSc.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                Cue nc = new Cue();
                nc.id = "s" + (project.cues.size() + 1);
                nc.name = "নতুন সিন";
                nc.start = project.cues.isEmpty() ? 0 : project.endMs();
                nc.end = nc.start + 3000;
                nc.text = "নতুন মোশন টেক্সট";
                nc.voiceText = nc.text;
                Element te = new Element("t_" + nc.id, "text");
                te.text = nc.text;
                te.x = 0.5f; te.y = 0.45f; te.size = 0.055f;
                nc.elements.add(te);
                SrtParser.distributeWords(nc);
                project.cues.add(nc);
                refreshSceneChips();
                scrubber.setProject(project);
                filmView.invalidate();
            }
        });
        sceneChipsRow.addView(addSc);
    }

    private void buildInspector(final Element el) {
        inspectorBox.removeAllViews();
        if (el == null) {
            inspectorBox.setVisibility(GONE);
            return;
        }
        inspectorBox.setVisibility(VISIBLE);
        final Context ctx = getContext();

        TextView head = new TextView(ctx);
        head.setText("✎ নির্বাচিত: " + el.id + " (" + el.type + ")");
        head.setTextColor(Theme.GOLD);
        head.setTextSize(13);
        head.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        inspectorBox.addView(head);

        if ("text".equalsIgnoreCase(el.type) || "pillgrow".equalsIgnoreCase(el.type)
                || "badge".equalsIgnoreCase(el.type) || "codeblock".equalsIgnoreCase(el.type)) {
            final EditText txtEd = new EditText(ctx);
            txtEd.setText(el.text);
            txtEd.setTextColor(Theme.TEXT);
            txtEd.setTextSize(13);
            txtEd.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 8));
            Theme.pad(txtEd, ctx, 10, 8, 10, 8);
            inspectorBox.addView(txtEd);

            TextView applyTxt = actionBtn(ctx, "লেখা আপডেট", Theme.CYAN, Theme.TEXT_DARK);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Theme.dp(ctx, 6);
            applyTxt.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    el.text = txtEd.getText().toString();
                    filmView.invalidate();
                }
            });
            inspectorBox.addView(applyTxt, lp);
        }

        // Scale & Inner Pan sliders
        addSlider(ctx, "সাইজ (Scale)", Math.round(el.scale * 50), 200, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                if (u) { el.scale = Math.max(0.2f, p / 50f); filmView.invalidate(); }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });

        if ("mockup".equalsIgnoreCase(el.type) || "image".equalsIgnoreCase(el.type) || "photoframe".equalsIgnoreCase(el.type)) {
            addSlider(ctx, "ছবি উপর-নিচ (Pan Y)", Math.round(el.panY * 100), 100, new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar sb, int p, boolean u) {
                    if (u) { el.panY = p / 100f; filmView.invalidate(); }
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
        }

        // Quick Color Swatches
        LinearLayout pal = new LinearLayout(ctx);
        pal.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(pal, ctx, 0, 8, 0, 2);
        int[] cols = {0xFFFFFFFF, 0xFFF5B731, 0xFF22D3EE, 0xFF10B981, 0xFFF43F5E, 0xFFA78BFA};
        for (final int col : cols) {
            View sw = new View(ctx);
            sw.setBackground(Theme.cardBg(ctx, col, 0x55FFFFFF, 14));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Theme.dp(ctx, 28), Theme.dp(ctx, 28));
            slp.rightMargin = Theme.dp(ctx, 8);
            sw.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    if ("pillgrow".equalsIgnoreCase(el.type)) el.bgColor = col;
                    else el.color = col;
                    filmView.invalidate();
                }
            });
            pal.addView(sw, slp);
        }
        inspectorBox.addView(pal);
    }

    private void addSlider(Context ctx, String label, int val, int max, SeekBar.OnSeekBarChangeListener l) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Theme.TEXT_DIM);
        tv.setTextSize(11);
        Theme.pad(tv, ctx, 0, 6, 0, 2);
        inspectorBox.addView(tv);
        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max);
        sb.setProgress(Math.max(0, Math.min(max, val)));
        sb.setOnSeekBarChangeListener(l);
        inspectorBox.addView(sb);
    }

    private void togglePlay() {
        if (playing) {
            stopPlayback();
        } else {
            playing = true;
            playBtn.setText("❚❚");
            lastSfxCueIdx = -1;
            playBaseTimeMs = currentMs;
            playStartWallMs = SystemClock.uptimeMillis();
            if (project.audioPath != null && !project.audioPath.isEmpty() && new File(project.audioPath).exists()) {
                try {
                    if (voicePlayer != null) voicePlayer.release();
                    voicePlayer = new MediaPlayer();
                    voicePlayer.setDataSource(project.audioPath);
                    voicePlayer.prepare();
                    float vv = Math.min(1f, project.voiceVolume);
                    voicePlayer.setVolume(vv, vv);
                    long seekPos = Math.min(currentMs + project.audioTrimStartMs, Math.max(0, voicePlayer.getDuration() - 50));
                    voicePlayer.seekTo((int) seekPos);
                    voicePlayer.start();
                } catch (Exception ignored) {}
            }
            if (project.bgmName != null && !project.bgmName.isEmpty() && !"none".equals(project.bgmName)) {
                try {
                    if (bgmPlayer != null) bgmPlayer.release();
                    android.content.res.AssetFileDescriptor afd = getContext().getAssets().openFd("bgm/" + project.bgmName);
                    bgmPlayer = new MediaPlayer();
                    bgmPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                    afd.close();
                    bgmPlayer.setLooping(true);
                    bgmPlayer.prepare();
                    float bv = project.bgmVolume * 0.8f;
                    bgmPlayer.setVolume(bv, bv);
                    bgmPlayer.seekTo((int) (currentMs % Math.max(1000, bgmPlayer.getDuration())));
                    bgmPlayer.start();
                } catch (Exception ignored) {}
            }
            handler.post(loop);
        }
    }

    public void stopPlayback() {
        playing = false;
        playBtn.setText("▶");
        handler.removeCallbacks(loop);
        if (voicePlayer != null) {
            try { voicePlayer.stop(); voicePlayer.release(); } catch (Exception ignored) {}
            voicePlayer = null;
        }
        if (bgmPlayer != null) {
            try { bgmPlayer.stop(); bgmPlayer.release(); } catch (Exception ignored) {}
            bgmPlayer = null;
        }
    }

    public void onVoicePicked(String path) {
        project.audioPath = path;
        ProjectStore.save(getContext(), project);
        updateVoiceStatus();
        Toast.makeText(getContext(), "ভয়েস ফাইল যুক্ত হয়েছে! এবার 'মিলিয়ে দিন' চাপুন", Toast.LENGTH_LONG).show();
    }

    public void onLogoPicked(String path) {
        project.logoPath = path;
        project.showLogo = true;
        loadLogoIfPresent();
        ProjectStore.save(getContext(), project);
    }

    private void loadLogoIfPresent() {
        if (project.logoPath != null && !project.logoPath.isEmpty() && new File(project.logoPath).exists()) {
            try {
                Bitmap b = BitmapFactory.decodeFile(project.logoPath);
                filmView.setLogo(b);
            } catch (Exception ignored) {}
        }
    }

    private void updateVoiceStatus() {
        if (project.audioPath != null && !project.audioPath.isEmpty() && new File(project.audioPath).exists()) {
            voiceStatusTxt.setText("✓ অডিও যুক্ত আছে: " + new File(project.audioPath).getName());
            voiceStatusTxt.setTextColor(Theme.EMERALD);
        } else {
            voiceStatusTxt.setText("Cartesia থেকে ভয়েস বানিয়ে আনুন, তারপর 'Voice দিন' ও 'মিলিয়ে দিন' চাপুন");
            voiceStatusTxt.setTextColor(Theme.TEXT_DIM);
        }
    }

    private void runVoiceSync() {
        final Context ctx = getContext();
        if (project.audioPath == null || project.audioPath.isEmpty() || !new File(project.audioPath).exists()) {
            Toast.makeText(ctx, "আগে 'Voice দিন' থেকে অডিও সিলেক্ট করুন", Toast.LENGTH_SHORT).show();
            return;
        }
        voiceStatusTxt.setText("⏳ অডিও বিশ্লেষণ ও সিঙ্ক হচ্ছে…");
        new Thread(new Runnable() {
            public void run() {
                final VoiceSync.SyncResult res = VoiceSync.sync(project, new File(project.audioPath));
                handler.post(new Runnable() {
                    public void run() {
                        if (res.ok) {
                            ProjectStore.save(ctx, project);
                            refreshSceneChips();
                            scrubber.setProject(project);
                            filmView.invalidate();
                            updateTimeLabel(currentMs, project.endMs());
                            voiceStatusTxt.setText("✓ " + res.message);
                            voiceStatusTxt.setTextColor(Theme.EMERALD);
                        } else {
                            voiceStatusTxt.setText("✕ " + res.message);
                            voiceStatusTxt.setTextColor(Theme.ROSE);
                        }
                    }
                });
            }
        }).start();
    }

    private void openSceneOptionsDialog(final int idx) {
        final Context ctx = getContext();
        if (idx < 0 || idx >= project.cues.size()) return;
        final Cue c = project.cues.get(idx);
        final String[] opts = {
                "⏱️ সময় +১ সেকেন্ড বাড়ান",
                "⏱️ সময় -১ সেকেন্ড কমান",
                "✨ Transition বদলান (" + c.transition + ")",
                "⬅️ বামে সরান",
                "➡️ ডানে সরান",
                "📋 Duplicate সিন",
                "🗑 সিন ডিলিট"
        };
        new AlertDialog.Builder(ctx)
                .setTitle("🎬 সিন " + (idx + 1) + ": " + c.name)
                .setItems(opts, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        if (w == 0) {
                            c.end += 1000;
                            repackSceneTimes();
                        } else if (w == 1) {
                            if (c.durMs() > 1400) c.end -= 1000;
                            repackSceneTimes();
                        } else if (w == 2) {
                            final String[] trs = {"iris", "zoom", "slide", "shake", "rotate", "blur", "none"};
                            new AlertDialog.Builder(ctx).setTitle("Transition").setItems(trs, new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface dd, int tw) {
                                    c.transition = trs[tw];
                                    ProjectStore.save(ctx, project);
                                    filmView.invalidate();
                                }
                            }).show();
                            return;
                        } else if (w == 3 && idx > 0) {
                            java.util.Collections.swap(project.cues, idx, idx - 1);
                            repackSceneTimes();
                        } else if (w == 4 && idx < project.cues.size() - 1) {
                            java.util.Collections.swap(project.cues, idx, idx + 1);
                            repackSceneTimes();
                        } else if (w == 5) {
                            Cue dup = new Cue();
                            dup.id = c.id + "_copy";
                            dup.name = c.name + " Copy";
                            dup.end = c.durMs();
                            dup.text = c.text;
                            dup.voiceText = c.voiceText;
                            dup.transition = c.transition;
                            dup.sfx = c.sfx;
                            dup.elements.addAll(c.elements);
                            SrtParser.distributeWords(dup);
                            project.cues.add(idx + 1, dup);
                            repackSceneTimes();
                        } else if (w == 6 && project.cues.size() > 1) {
                            project.cues.remove(idx);
                            repackSceneTimes();
                        }
                    }
                })
                .show();
    }

    private void repackSceneTimes() {
        long cur = 0;
        for (Cue c : project.cues) {
            long d = c.durMs();
            c.start = cur;
            c.end = cur + d;
            cur = c.end;
            SrtParser.distributeWords(c);
        }
        ProjectStore.save(getContext(), project);
        refreshSceneChips();
        scrubber.setProject(project);
        filmView.invalidate();
        updateTimeLabel(currentMs, project.endMs());
    }

    private void openExplainJson() {
        final Context ctx = getContext();
        ScrollView sv = new ScrollView(ctx);
        TextView tv = new TextView(ctx);
        tv.setText(MotionJson.explainJson(project));
        tv.setTextColor(Theme.TEXT);
        tv.setTextSize(13);
        tv.setTypeface(FontManager.get(ctx, "HindSiliguri-Regular.ttf"));
        Theme.pad(tv, ctx, 16, 12, 16, 12);
        sv.addView(tv);
        new AlertDialog.Builder(ctx)
                .setTitle("🔍 JSON কী কাজ করছে")
                .setView(sv)
                .setPositiveButton("বুঝেছি", null)
                .show();
    }

    private void openMultiScenePreview() {
        final Context ctx = getContext();
        stopPlayback();
        final android.app.Dialog dlg = new android.app.Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);
        Theme.pad(root, ctx, 12, 14, 12, 14);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView hd = new TextView(ctx);
        hd.setText("🎬 Multi-Scene প্রিভিউ (" + project.cues.size() + "টি সিন)");
        hd.setTextColor(Theme.GOLD);
        hd.setTextSize(16);
        hd.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        top.addView(hd, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView cls = topChip(ctx, "✕ বন্ধ", Theme.ROSE);
        cls.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { dlg.dismiss(); }
        });
        top.addView(cls);
        root.addView(top);

        ScrollView sv = new ScrollView(ctx);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(list, ctx, 0, 10, 0, 12);

        com.chandanmotion.studio.render.FilmRenderer thumbRen = new com.chandanmotion.studio.render.FilmRenderer(ctx, project);
        int tw = project.w >= project.h ? 320 : 180;
        int th = project.w >= project.h ? 180 : 320;

        for (int i = 0; i < project.cues.size(); i++) {
            final Cue c = project.cues.get(i);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 12));
            Theme.pad(card, ctx, 10, 10, 10, 10);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = Theme.dp(ctx, 10);

            Bitmap bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
            thumbRen.draw(cv, c.start + c.durMs() / 2);

            android.widget.ImageView iv = new android.widget.ImageView(ctx);
            iv.setImageBitmap(bmp);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            card.addView(iv, new LinearLayout.LayoutParams(Theme.dp(ctx, 84), Theme.dp(ctx, 110)));

            LinearLayout info = new LinearLayout(ctx);
            info.setOrientation(LinearLayout.VERTICAL);
            Theme.pad(info, ctx, 12, 0, 0, 0);

            TextView t1 = new TextView(ctx);
            t1.setText(String.format(Locale.US, "সিন %d: %s (%.1fs)", i + 1,
                    (c.name == null || c.name.isEmpty() ? "Scene" : c.name), c.durMs() / 1000.0));
            t1.setTextColor(Theme.GOLD);
            t1.setTextSize(14);
            t1.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            info.addView(t1);

            TextView t2 = new TextView(ctx);
            t2.setText("এন্ট্রি: " + c.transition + "  •  সাউন্ড: " + c.sfx + "  •  উপাদান: " + c.elements.size());
            t2.setTextColor(Theme.CYAN);
            t2.setTextSize(11);
            info.addView(t2);

            String vt = (c.voiceText != null && !c.voiceText.isEmpty()) ? c.voiceText : c.text;
            if (vt != null && !vt.isEmpty()) {
                TextView t3 = new TextView(ctx);
                t3.setText("🎙️ " + vt);
                t3.setTextColor(Theme.TEXT);
                t3.setTextSize(12);
                Theme.pad(t3, ctx, 0, 4, 0, 0);
                info.addView(t3);
            }

            card.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            AnimHelper.applySpringTouch(card);
            card.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    dlg.dismiss();
                    currentMs = c.start + 50;
                    playBaseTimeMs = currentMs;
                    playStartWallMs = SystemClock.uptimeMillis();
                    filmView.setTime(currentMs);
                    scrubber.setTime(currentMs);
                    updateTimeLabel(currentMs, project.endMs());
                    togglePlay();
                }
            });
            list.addView(card, clp);
        }
        thumbRen.clearCache();
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        TextView playAllBtn = actionBtn(ctx, "▶ পুরো ভিডিও একসাথে দেখুন (Fullscreen)", Theme.GOLD, Theme.TEXT_DARK);
        playAllBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                dlg.dismiss();
                openFullscreenPreview();
            }
        });
        root.addView(playAllBtn);

        dlg.setContentView(root);
        dlg.show();
    }

    private void openFullscreenPreview() {
        final Context ctx = getContext();
        stopPlayback();
        final android.app.Dialog dlg = new android.app.Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF04060A);

        final FilmView fv = new FilmView(ctx);
        fv.setProject(project);
        root.addView(fv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Theme.SURFACE);
        Theme.pad(bar, ctx, 12, 10, 12, 10);

        final TextView pBtn = actionBtn(ctx, "❚❚ থামান", Theme.GOLD, Theme.TEXT_DARK);
        bar.addView(pBtn);
        TextView closeBtn = topChip(ctx, "✕ বন্ধ", Theme.ROSE);
        bar.addView(closeBtn);
        root.addView(bar);

        final long[] fsMs = {0};
        final boolean[] fsPlay = {true};
        final long[] fsStart = {SystemClock.uptimeMillis()};
        final Runnable fsLoop = new Runnable() {
            public void run() {
                if (!fsPlay[0]) return;
                long dur = Math.max(1500, project.endMs());
                fsMs[0] = (SystemClock.uptimeMillis() - fsStart[0]) % dur;
                fv.setTime(fsMs[0]);
                handler.postDelayed(this, 33);
            }
        };

        pBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                fsPlay[0] = !fsPlay[0];
                pBtn.setText(fsPlay[0] ? "❚❚ থামান" : "▶ চালান");
                if (fsPlay[0]) {
                    fsStart[0] = SystemClock.uptimeMillis() - fsMs[0];
                    handler.post(fsLoop);
                } else {
                    handler.removeCallbacks(fsLoop);
                }
            }
        });
        closeBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { dlg.dismiss(); }
        });
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            public void onDismiss(DialogInterface d) {
                fsPlay[0] = false;
                handler.removeCallbacks(fsLoop);
            }
        });

        dlg.setContentView(root);
        dlg.show();
        handler.post(fsLoop);
    }

    private void addMixerSlider(Context ctx, LinearLayout parent, String label, int val, int max, SeekBar.OnSeekBarChangeListener l) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Theme.TEXT_DIM);
        tv.setTextSize(11);
        Theme.pad(tv, ctx, 0, 8, 0, 2);
        parent.addView(tv);
        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max);
        sb.setProgress(Math.max(0, Math.min(max, val)));
        sb.setOnSeekBarChangeListener(l);
        parent.addView(sb);
    }

    private void openCartoonStickerPicker() {
        final Context ctx = getContext();
        final String[] labels = {
                "🧑 ২ডি কার্টুন: হোস্ট (Host)",
                "💻 ২ডি কার্টুন: কোডার (Coder)",
                "🕌 ২ডি কার্টুন: ইসলামিক (Islamic)",
                "🎓 ২ডি কার্টুন: টিচার (Teacher)",
                "👦 ২ডি কার্টুন: ছেলে (Boy)",
                "👧 ২ডি কার্টুন: মেয়ে (Girl)",
                "💼 ২ডি কার্টুন: বিজনেসম্যান",
                "🩺 ২ডি কার্টুন: ডাক্তার (Doctor)",
                "🚀 স্টিকার: রকেট (Rocket)",
                "🔥 স্টিকার: ফায়ার (Fire)",
                "💡 স্টিকার: আইডিয়া বাল্ব",
                "🏆 স্টিকার: ট্রফি (Trophy)",
                "❤️ স্টিকার: হার্ট (Heart)",
                "▶ স্টিকার: SUBSCRIBE বাটন"
        };
        final String[] types = {
                "cartoon_host", "cartoon_coder", "cartoon_islamic", "cartoon_teacher",
                "cartoon_boy", "cartoon_girl", "cartoon_businessman", "cartoon_doctor",
                "sticker_rocket", "sticker_fire", "sticker_lightbulb", "sticker_trophy",
                "sticker_heart", "sticker_subscribe"
        };
        new AlertDialog.Builder(ctx)
                .setTitle("🎭 কার্টুন ও স্টিকার যোগ করুন")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        Cue target = null;
                        for (Cue c : project.cues) {
                            if (currentMs >= c.start && currentMs <= c.end) { target = c; break; }
                        }
                        if (target == null && !project.cues.isEmpty()) target = project.cues.get(0);
                        if (target == null) return;
                        Element el = new Element("cs_" + System.currentTimeMillis() % 10000, types[which]);
                        el.x = 0.5f;
                        el.y = 0.52f;
                        el.w = types[which].startsWith("cartoon_") ? 0.45f : 0.24f;
                        el.h = types[which].startsWith("cartoon_") ? 0.30f : 0.16f;
                        target.elements.add(el);
                        ProjectStore.save(ctx, project);
                        filmView.invalidate();
                        Toast.makeText(ctx, "যুক্ত হয়েছে! 'Edit চালু' দিয়ে সরান বা বড় করুন", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void openCodeEditor() {
        final Context ctx = getContext();
        final String[] mode = {"json"};

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(wrap, ctx, 10, 8, 10, 8);

        LinearLayout tabs = new LinearLayout(ctx);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(tabs, ctx, 0, 0, 0, 8);

        final EditText ed = new EditText(ctx);
        ed.setText(MotionJson.toJson(project));
        ed.setTextColor(Theme.CYAN);
        ed.setBackgroundColor(0xFF0A0E17);
        ed.setTextSize(11);
        ed.setMinLines(10);
        ed.setMaxLines(14);
        ed.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        Theme.pad(ed, ctx, 10, 10, 10, 10);

        TextView tJson = topChip(ctx, "{ } JSON", Theme.GOLD);
        tJson.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                mode[0] = "json";
                ed.setText(MotionJson.toJson(project));
            }
        });
        tabs.addView(tJson);

        TextView tHyper = topChip(ctx, "🌐 HyperFrames", Theme.CYAN);
        tHyper.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                mode[0] = "html";
                ed.setText(com.chandanmotion.studio.data.PythonExporter.toHyperFramesHtml(project));
            }
        });
        tabs.addView(tHyper);

        TextView tPy = topChip(ctx, "🐍 Python", Theme.EMERALD);
        tPy.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                mode[0] = "py";
                ed.setText(com.chandanmotion.studio.data.PythonExporter.toPythonScript(project));
            }
        });
        tabs.addView(tPy);

        TextView tRun = topChip(ctx, "▶ HTML Run", Theme.VIOLET);
        tRun.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String html = "html".equals(mode[0]) ? ed.getText().toString()
                        : com.chandanmotion.studio.data.PythonExporter.toHyperFramesHtml(project);
                openHyperFramesPreview(html);
            }
        });
        tabs.addView(tRun);

        wrap.addView(tabs);
        wrap.addView(ed);

        new AlertDialog.Builder(ctx)
                .setTitle("💻 Pro Coder Studio (JSON / HyperFrames / Python)")
                .setView(wrap)
                .setPositiveButton("Apply JSON", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        if (!"json".equals(mode[0])) {
                            actions.onCopyText(ed.getText().toString(), "কোড কপি হয়েছে!");
                            return;
                        }
                        String err = MotionJson.applyToProject(project, ed.getText().toString());
                        if (err != null) {
                            Toast.makeText(ctx, err, Toast.LENGTH_LONG).show();
                        } else {
                            ProjectStore.save(ctx, project);
                            filmView.setProject(project);
                            refreshSceneChips();
                            scrubber.setProject(project);
                            Toast.makeText(ctx, "JSON আপডেট হয়েছে!", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNeutralButton("Copy Code", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        actions.onCopyText(ed.getText().toString(), "কোড কপি হয়েছে");
                    }
                })
                .setNegativeButton("বন্ধ", null)
                .show();
    }

    private void openHyperFramesPreview(String html) {
        final Context ctx = getContext();
        final android.app.Dialog dlg = new android.app.Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);

        final android.webkit.WebView wv = new android.webkit.WebView(ctx);
        wv.getSettings().setJavaScriptEnabled(true);
        wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
        root.addView(wv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Theme.SURFACE);
        Theme.pad(bar, ctx, 12, 10, 12, 10);

        SeekBar sb = new SeekBar(ctx);
        final int totalDs = Math.max(20, (int) (project.endMs() / 100));
        sb.setMax(totalDs);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                wv.evaluateJavascript("if(window.__seekTo) window.__seekTo(" + (p / 10.0) + ");", null);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        bar.addView(sb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView cls = topChip(ctx, "✕ বন্ধ", Theme.ROSE);
        cls.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { dlg.dismiss(); }
        });
        bar.addView(cls);
        root.addView(bar);

        dlg.setContentView(root);
        dlg.show();
    }

    private void startExportDialog() {
        final Context ctx = getContext();
        stopPlayback();
        final String[] opts = {
                "720p HD • 30 FPS (দ্রুত এক্সপোর্ট)",
                "1080p Full HD • 30 FPS (হাই কোয়ালিটি)",
                "1080p Full HD • 60 FPS Pro (২৪ Mbps সুপার স্মুথ)"
        };
        new AlertDialog.Builder(ctx)
                .setTitle("🎬 Pro MP4 ভিডিও এক্সপোর্ট")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        VideoExporter.ExportConfig cfg = new VideoExporter.ExportConfig();
                        cfg.hd1080 = (which >= 1);
                        cfg.fps60 = (which == 2);
                        cfg.proBitrate = (which == 2);
                        runExport(cfg);
                    }
                })
                .show();
    }

    private void runExport(final VideoExporter.ExportConfig cfg) {
        final Context ctx = getContext();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(box, ctx, 20, 16, 20, 16);
        final TextView msg = new TextView(ctx);
        msg.setText("প্রস্তুত হচ্ছে…");
        msg.setTextColor(Theme.TEXT);
        box.addView(msg);
        final ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        Theme.pad(pb, ctx, 0, 12, 0, 0);
        box.addView(pb);

        final boolean[] cancelled = {false};
        final AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle("MP4 রেন্ডার হচ্ছে")
                .setView(box)
                .setCancelable(false)
                .setNegativeButton("বাতিল", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { cancelled[0] = true; }
                })
                .create();
        dlg.show();

        new Thread(new Runnable() {
            public void run() {
                File af = (project.audioPath != null && !project.audioPath.isEmpty())
                        ? new File(project.audioPath) : null;
                Bitmap logo = null;
                if (project.showLogo && project.logoPath != null && !project.logoPath.isEmpty()) {
                    try { logo = BitmapFactory.decodeFile(project.logoPath); } catch (Exception ignored) {}
                }
                final VideoExporter.Result res = VideoExporter.export(ctx, project, af, logo, cfg, new VideoExporter.Progress() {
                    public void onProgress(final float frac, final String stage) {
                        handler.post(new Runnable() {
                            public void run() {
                                msg.setText(stage);
                                pb.setProgress(Math.round(frac * 100));
                            }
                        });
                    }
                    public boolean isCancelled() { return cancelled[0]; }
                });
                handler.post(new Runnable() {
                    public void run() {
                        dlg.dismiss();
                        if (res.cancelled) {
                            Toast.makeText(ctx, "এক্সপোর্ট বাতিল করা হয়েছে", Toast.LENGTH_SHORT).show();
                        } else if (res.error != null) {
                            new AlertDialog.Builder(ctx).setTitle("এক্সপোর্ট ব্যর্থ").setMessage(res.error).setPositiveButton("ঠিক আছে", null).show();
                        } else {
                            new AlertDialog.Builder(ctx)
                                    .setTitle("✓ MP4 সেভ হয়েছে!")
                                    .setMessage("গ্যালারির Movies/ChandanMotion ফোল্ডারে সেভ হয়েছে।")
                                    .setPositiveButton("দারুণ!", null)
                                    .show();
                        }
                    }
                });
            }
        }).start();
    }

    private void updateTimeLabel(long cur, long total) {
        timeTxt.setText(String.format(Locale.US, " %d:%02d / %d:%02d",
                (cur / 1000) / 60, (cur / 1000) % 60,
                (total / 1000) / 60, (total / 1000) % 60));
    }
}
