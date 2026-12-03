package com.chandanmotion.studio.ui;

import android.content.Context;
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
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.chandanmotion.studio.audio.VoiceSync;
import com.chandanmotion.studio.data.CodeValidator;
import com.chandanmotion.studio.data.ProjectStore;
import com.chandanmotion.studio.data.Prompts;
import com.chandanmotion.studio.data.SrtParser;
import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FontManager;
import com.chandanmotion.studio.render.PyCartoonEngine;

import java.io.File;
import java.util.List;

/**
 * Full Python 2D Cartoon Frame-by-Frame Studio with:
 * - Built-in Audio + SRT Import + Offline Voice Auto-Sync + SRT->2D Cartoon Auto-Converter
 * - Real-time Syntax & Function Validator (shows line numbers & Bangla fix hints)
 * - Claude Python Prompt Copy + Auto Clipboard Detection
 */
public class PythonCartoonStudioView extends FrameLayout {

    public interface Actions {
        void onBack();
        void onPickAudio();
        void onPickSrt();
        void onCopyAndOpenClaude(String prompt, String toast);
        void onOpenInStudio(Project p);
    }

    private final Actions actions;
    private final Project project;
    private final EditText storyBox;
    private final EditText codeBox;
    private final TextView errorBox;
    private final TextView mediaStatusTxt;
    private final FilmView preview;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean playing = true;
    private long startMs = SystemClock.uptimeMillis();
    private MediaPlayer voicePlayer;

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!playing) return;
            long dur = Math.max(2000, project.endMs());
            long ms = (SystemClock.uptimeMillis() - startMs) % dur;
            preview.setTime(ms);
            handler.postDelayed(this, 33);
        }
    };

    public PythonCartoonStudioView(final Context ctx, final Project p, final Actions actions) {
        super(ctx);
        this.project = p;
        this.actions = actions;
        setBackgroundColor(Theme.BG);

        if (project.pythonCode == null || project.pythonCode.trim().isEmpty()) {
            project.pythonCode = PyCartoonEngine.SAMPLE_PYTHON_CARTOON;
        }
        syncCodeToProject(project.pythonCode);

        LinearLayout outer = new LinearLayout(ctx);
        outer.setOrientation(LinearLayout.VERTICAL);

        // Top Bar
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(Theme.SURFACE);
        Theme.pad(top, ctx, 10, 10, 10, 10);

        TextView back = new TextView(ctx);
        back.setText("← হোম");
        back.setTextColor(Theme.CYAN);
        back.setTextSize(14);
        back.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(back, ctx, 6, 4, 10, 4);
        AnimHelper.applySpringTouch(back);
        back.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { stop(); actions.onBack(); }
        });
        top.addView(back);

        TextView title = new TextView(ctx);
        title.setText("🐍 Python 2D Cartoon");
        title.setTextColor(Theme.GOLD);
        title.setTextSize(15);
        title.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView studioBtn = new TextView(ctx);
        studioBtn.setText("🚀 Studio & MP4");
        studioBtn.setTextColor(Theme.TEXT_DARK);
        studioBtn.setTextSize(12);
        studioBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        studioBtn.setBackground(Theme.gradBtn(ctx, Theme.EMERALD, 0xFF059669, 10));
        Theme.pad(studioBtn, ctx, 10, 7, 10, 7);
        AnimHelper.applySpringTouch(studioBtn);
        studioBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                syncCodeToProject(codeBox.getText().toString());
                ProjectStore.save(ctx, project);
                stop();
                actions.onOpenInStudio(project);
            }
        });
        top.addView(studioBtn);
        outer.addView(top);

        // Live Preview Stage
        preview = new FilmView(ctx);
        preview.setProject(project);
        outer.addView(preview, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Theme.dp(ctx, 215)));

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(body, ctx, 12, 10, 12, 24);

        // Live Error / Syntax Box
        errorBox = new TextView(ctx);
        errorBox.setTextSize(11);
        errorBox.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(errorBox, ctx, 10, 8, 10, 8);
        LinearLayout.LayoutParams eblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        eblp.bottomMargin = Theme.dp(ctx, 8);
        body.addView(errorBox, eblp);

        // Audio + SRT Bar directly inside Python Studio!
        LinearLayout mediaCard = new LinearLayout(ctx);
        mediaCard.setOrientation(LinearLayout.VERTICAL);
        mediaCard.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 12));
        Theme.pad(mediaCard, ctx, 10, 10, 10, 10);
        LinearLayout.LayoutParams mclp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mclp.bottomMargin = Theme.dp(ctx, 8);

        mediaStatusTxt = new TextView(ctx);
        mediaStatusTxt.setTextSize(11);
        mediaStatusTxt.setTextColor(Theme.TEXT_DIM);
        Theme.pad(mediaStatusTxt, ctx, 0, 0, 0, 6);
        updateMediaStatus();
        mediaCard.addView(mediaStatusTxt);

        LinearLayout mBtnRow = new LinearLayout(ctx);
        mBtnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView audBtn = makeBtn(ctx, "🎙️ Audio দিন", Theme.CARD_ALT, Theme.CYAN);
        audBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onPickAudio(); }
        });
        mBtnRow.addView(audBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView srtBtn = makeBtn(ctx, "📄 SRT → কার্টুন", Theme.CARD_ALT, Theme.GOLD);
        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        srlp.leftMargin = Theme.dp(ctx, 6);
        srtBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onPickSrt(); }
        });
        mBtnRow.addView(srtBtn, srlp);

        TextView syncBtn = makeBtn(ctx, "⚡ মিলিয়ে দিন", Theme.EMERALD, Theme.TEXT_DARK);
        LinearLayout.LayoutParams sylp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        sylp.leftMargin = Theme.dp(ctx, 6);
        syncBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { runVoiceSync(); }
        });
        mBtnRow.addView(syncBtn, sylp);
        mediaCard.addView(mBtnRow);
        body.addView(mediaCard, mclp);

        // Claude Story -> Python Prompt Card
        LinearLayout claudeCard = new LinearLayout(ctx);
        claudeCard.setOrientation(LinearLayout.VERTICAL);
        claudeCard.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 12));
        Theme.pad(claudeCard, ctx, 12, 10, 12, 10);

        TextView cHead = new TextView(ctx);
        cHead.setText("গল্প লিখুন → ফ্রি Claude দিয়ে ২ডি কার্টুন Python কোড বানান");
        cHead.setTextColor(Theme.GOLD);
        cHead.setTextSize(12);
        cHead.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        claudeCard.addView(cHead);

        storyBox = new EditText(ctx);
        storyBox.setHint("যেমন: গ্রামের এক ছেলে কোডিং শিখে নিজের অ্যাপ বানায়...");
        storyBox.setHintTextColor(Theme.TEXT_DIM);
        storyBox.setTextColor(Theme.TEXT);
        storyBox.setTextSize(12);
        storyBox.setMinLines(2);
        storyBox.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 8));
        Theme.pad(storyBox, ctx, 10, 8, 10, 8);
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sblp.topMargin = Theme.dp(ctx, 6);
        claudeCard.addView(storyBox, sblp);

        TextView askClaudeBtn = makeBtn(ctx, "📋 Claude Python Prompt Copy & খুলুন", Theme.GOLD, Theme.TEXT_DARK);
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        aclp.topMargin = Theme.dp(ctx, 8);
        askClaudeBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String prompt = Prompts.buildPythonCartoonPrompt(project, storyBox.getText().toString());
                actions.onCopyAndOpenClaude(prompt, "Python 2D Cartoon Prompt কপি হয়েছে! Claude-এ Paste করুন");
            }
        });
        claudeCard.addView(askClaudeBtn, aclp);
        body.addView(claudeCard);

        // Code Paste & Run Row
        LinearLayout actionRow = new LinearLayout(ctx);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        arlp.topMargin = Theme.dp(ctx, 10);

        TextView pastePyBtn = makeBtn(ctx, "📋 Paste Python Code", Theme.CYAN, Theme.TEXT_DARK);
        pastePyBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String clip = readClip(ctx);
                if (clip.isEmpty()) Toast.makeText(ctx, "ক্লিপবোর্ডে কোড নেই", Toast.LENGTH_SHORT).show();
                else {
                    codeBox.setText(extractPython(clip));
                    runCodeNow();
                }
            }
        });
        actionRow.addView(pastePyBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f));

        TextView runBtn = makeBtn(ctx, "▶ চেক ও রান করুন", Theme.EMERALD, Theme.TEXT_DARK);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rlp.leftMargin = Theme.dp(ctx, 8);
        runBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { runCodeNow(); }
        });
        actionRow.addView(runBtn, rlp);
        body.addView(actionRow, arlp);

        // Expanded Quick Snippet Inserts
        HorizontalScrollView snScroll = new HorizontalScrollView(ctx);
        snScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout snRow = new LinearLayout(ctx);
        snRow.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(snRow, ctx, 0, 8, 0, 6);
        final String[] snLbls = {"+ Host/Boy", "+ Chart", "+ Counter", "+ Classroom", "+ City", "+ Rain", "+ গাড়ি", "✨ Sample"};
        final String[] snCodes = {
                "\n    draw_cartoon(\"cartoon_boy\", 0.5, 0.62, 1.15)",
                "\n    draw_chart(0.5, 0.55)",
                "\n    draw_counter(0.5, 0.40, 100, \"%\")",
                "\n    draw_classroom()",
                "\n    draw_city()",
                "\n    draw_rain()",
                "\n    draw_car(0.2 + 0.6*(t/dur), 0.76, \"#F5B731\", t)",
                ""
        };
        for (int i = 0; i < snLbls.length; i++) {
            final int idx = i;
            TextView ch = new TextView(ctx);
            ch.setText(snLbls[i]);
            ch.setTextColor(Theme.CYAN);
            ch.setTextSize(11);
            ch.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 12));
            Theme.pad(ch, ctx, 10, 5, 10, 5);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = Theme.dp(ctx, 6);
            ch.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    if (idx == snLbls.length - 1) {
                        codeBox.setText(PyCartoonEngine.SAMPLE_PYTHON_CARTOON);
                        runCodeNow();
                    } else {
                        codeBox.append(snCodes[idx]);
                    }
                }
            });
            snRow.addView(ch, clp);
        }
        snScroll.addView(snRow);
        body.addView(snScroll);

        // Python Code Editor
        codeBox = new EditText(ctx);
        codeBox.setText(project.pythonCode);
        codeBox.setTextColor(0xFF7DD3FC);
        codeBox.setBackground(Theme.cardBg(ctx, 0xFF0A0E17, Theme.BORDER, 10));
        codeBox.setTextSize(11);
        codeBox.setMinLines(12);
        codeBox.setGravity(Gravity.TOP | Gravity.START);
        codeBox.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        Theme.pad(codeBox, ctx, 10, 10, 10, 10);
        body.addView(codeBox);

        scroll.addView(body);
        outer.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(outer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        validateAndShow(project.pythonCode);
        handler.post(tick);
    }

    public void onAudioPicked(String path) {
        project.audioPath = path;
        ProjectStore.save(getContext(), project);
        updateMediaStatus();
        restartAudio();
        Toast.makeText(getContext(), "অডিও যুক্ত হয়েছে! 'মিলিয়ে দিন' চাপুন", Toast.LENGTH_SHORT).show();
    }

    public void onSrtLoaded(String srt) {
        List<Cue> cues = SrtParser.parse(srt);
        if (cues.isEmpty()) {
            Toast.makeText(getContext(), "SRT ফাইলে কোনো সাবটাইটেল পাওয়া যায়নি", Toast.LENGTH_SHORT).show();
            return;
        }
        project.srtText = srt;
        String py = PyCartoonEngine.srtToPythonCartoon(cues, project.w, project.h);
        codeBox.setText(py);
        runCodeNow();
        updateMediaStatus();
        Toast.makeText(getContext(), "✓ SRT থেকে " + cues.size() + "টি ২ডি কার্টুন সিন তৈরি হয়েছে!", Toast.LENGTH_LONG).show();
    }

    private void runVoiceSync() {
        final Context ctx = getContext();
        if (project.audioPath == null || project.audioPath.isEmpty() || !new File(project.audioPath).exists()) {
            Toast.makeText(ctx, "আগে 'Audio দিন' থেকে ভয়েস ফাইল দিন", Toast.LENGTH_SHORT).show();
            return;
        }
        mediaStatusTxt.setText("⏳ অডিওর সাথে ২ডি কার্টুন সিন মিলছে…");
        new Thread(new Runnable() {
            public void run() {
                final VoiceSync.SyncResult res = VoiceSync.sync(project, new File(project.audioPath));
                handler.post(new Runnable() {
                    public void run() {
                        if (res.ok) {
                            ProjectStore.save(ctx, project);
                            mediaStatusTxt.setText("✓ " + res.message);
                            mediaStatusTxt.setTextColor(Theme.EMERALD);
                            restartAudio();
                        } else {
                            mediaStatusTxt.setText("✕ " + res.message);
                            mediaStatusTxt.setTextColor(Theme.ROSE);
                        }
                    }
                });
            }
        }).start();
    }

    private void restartAudio() {
        if (voicePlayer != null) {
            try { voicePlayer.stop(); voicePlayer.release(); } catch (Exception ignored) {}
            voicePlayer = null;
        }
        if (playing && project.audioPath != null && !project.audioPath.isEmpty() && new File(project.audioPath).exists()) {
            try {
                voicePlayer = new MediaPlayer();
                voicePlayer.setDataSource(project.audioPath);
                voicePlayer.setLooping(true);
                voicePlayer.prepare();
                voicePlayer.start();
            } catch (Exception ignored) {}
        }
        startMs = SystemClock.uptimeMillis();
    }

    private void updateMediaStatus() {
        String aName = (project.audioPath != null && !project.audioPath.isEmpty() && new File(project.audioPath).exists())
                ? new File(project.audioPath).getName() : "নেই";
        String sInfo = project.cues.size() + " সিন";
        mediaStatusTxt.setText("🎙️ Audio: " + aName + "  •  🎬 " + sInfo);
        mediaStatusTxt.setTextColor(aName.equals("নেই") ? Theme.TEXT_DIM : Theme.CYAN);
    }

    public void onClipboardDetected(String raw) {
        if (raw == null) return;
        String ext = extractPython(raw);
        if (ext.contains("def scene_") || ext.contains("draw_cartoon") || ext.contains("draw_sky")) {
            if (!ext.equals(codeBox.getText().toString().trim())) {
                codeBox.setText(ext);
                runCodeNow();
                Toast.makeText(getContext(), "✦ ক্লিপবোর্ড থেকে Python কার্টুন কোড লোড হয়েছে!", Toast.LENGTH_LONG).show();
            }
        }
    }

    private boolean validateAndShow(String code) {
        CodeValidator.Result r = CodeValidator.validatePython(code);
        errorBox.setText(r.summary());
        errorBox.setTextColor(r.ok ? (r.warnings.isEmpty() ? Theme.EMERALD : Theme.GOLD) : Theme.ROSE);
        errorBox.setBackground(Theme.cardBg(getContext(),
                r.ok ? 0xFF0F221A : 0xFF281018,
                r.ok ? Theme.EMERALD : Theme.ROSE, 10));
        return r.ok;
    }

    private void runCodeNow() {
        String code = extractPython(codeBox.getText().toString());
        validateAndShow(code);
        syncCodeToProject(code);
        preview.setProject(project);
        startMs = SystemClock.uptimeMillis();
        ProjectStore.save(getContext(), project);
        updateMediaStatus();
        restartAudio();
    }

    private void syncCodeToProject(String code) {
        project.pythonCode = code;
        PyCartoonEngine.PyProgram prog = PyCartoonEngine.parse(code);
        if (prog.title != null && !prog.title.isEmpty()) project.name = prog.title;
        project.fps = prog.fps;
        if (project.bgmName == null || "none".equals(project.bgmName)) {
            project.bgmName = "inspirational_piano.m4a";
        }
        project.cues.clear();
        for (int i = 0; i < prog.scenes.size(); i++) {
            PyCartoonEngine.PyScene ps = prog.scenes.get(i);
            Cue c = new Cue();
            c.id = "py" + (i + 1);
            c.name = ps.name;
            c.start = Math.round(ps.startSec * 1000f);
            c.end = Math.round((ps.startSec + ps.durSec) * 1000f);
            c.voiceText = ps.voiceText;
            c.text = ps.voiceText;
            c.sfx = (i % 2 == 0) ? "whoosh" : "pop";
            SrtParser.distributeWords(c);
            project.cues.add(c);
        }
    }

    private String extractPython(String raw) {
        String s = raw == null ? "" : raw.trim();
        int f = s.indexOf("```");
        if (f >= 0) {
            int nl = s.indexOf('\n', f);
            int ef = s.lastIndexOf("```");
            if (nl > f && ef > nl) s = s.substring(nl + 1, ef).trim();
        }
        return s;
    }

    private String readClip(Context ctx) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(ctx);
                return cs == null ? "" : cs.toString().trim();
            }
        } catch (Exception ignored) {}
        return "";
    }

    private TextView makeBtn(Context ctx, String text, int bg, int fg) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(11);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        tv.setBackground(Theme.cardBg(ctx, bg, 0, 10));
        Theme.pad(tv, ctx, 8, 10, 8, 10);
        AnimHelper.applySpringTouch(tv);
        return tv;
    }

    public void stop() {
        playing = false;
        handler.removeCallbacks(tick);
        if (voicePlayer != null) {
            try { voicePlayer.stop(); voicePlayer.release(); } catch (Exception ignored) {}
            voicePlayer = null;
        }
    }
}
