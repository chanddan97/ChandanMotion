package com.chandanmotion.studio.ui;

import android.content.Context;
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

import com.chandanmotion.studio.data.ProjectStore;
import com.chandanmotion.studio.data.Prompts;
import com.chandanmotion.studio.data.SrtParser;
import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FontManager;
import com.chandanmotion.studio.render.PyCartoonEngine;

/**
 * Dedicated Python 2D Cartoon Frame-by-Frame Studio:
 * Story -> Claude Python Prompt -> Edit/Paste Python Code -> Live Frame-by-Frame Preview -> Full Studio & MP4 Export.
 */
public class PythonCartoonStudioView extends FrameLayout {

    public interface Actions {
        void onBack();
        void onCopyAndOpenClaude(String prompt, String toast);
        void onOpenInStudio(Project p);
    }

    private final Actions actions;
    private final Project project;
    private final EditText storyBox;
    private final EditText codeBox;
    private final FilmView preview;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean playing = true;
    private long startMs = SystemClock.uptimeMillis();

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
        title.setText("🐍 Python 2D Cartoon Studio");
        title.setTextColor(Theme.GOLD);
        title.setTextSize(15);
        title.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView studioBtn = new TextView(ctx);
        studioBtn.setText("🚀 Studio & Export");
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

        // Live Frame-by-Frame 2D Cartoon Preview
        preview = new FilmView(ctx);
        preview.setProject(project);
        outer.addView(preview, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Theme.dp(ctx, 230)));

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(body, ctx, 12, 10, 12, 24);

        // Claude Story -> Python Prompt Card
        LinearLayout claudeCard = new LinearLayout(ctx);
        claudeCard.setOrientation(LinearLayout.VERTICAL);
        claudeCard.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 12));
        Theme.pad(claudeCard, ctx, 12, 12, 12, 12);

        TextView cHead = new TextView(ctx);
        cHead.setText("১) গল্প লিখুন → Claude দিয়ে ২ডি কার্টুন Python কোড বানান");
        cHead.setTextColor(Theme.GOLD);
        cHead.setTextSize(13);
        cHead.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        claudeCard.addView(cHead);

        storyBox = new EditText(ctx);
        storyBox.setHint("যেমন: গ্রামের এক ছেলে কোডিং শিখে মোবাইল অ্যাপ বানায় এবং সফল হয়...");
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

        TextView askClaudeBtn = new TextView(ctx);
        askClaudeBtn.setText("📋 Claude Python Prompt Copy & খুলুন");
        askClaudeBtn.setTextColor(Theme.TEXT_DARK);
        askClaudeBtn.setTextSize(13);
        askClaudeBtn.setGravity(Gravity.CENTER);
        askClaudeBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        askClaudeBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10));
        Theme.pad(askClaudeBtn, ctx, 12, 10, 12, 10);
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        aclp.topMargin = Theme.dp(ctx, 8);
        AnimHelper.applySpringTouch(askClaudeBtn);
        askClaudeBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String prompt = Prompts.buildPythonCartoonPrompt(project, storyBox.getText().toString());
                actions.onCopyAndOpenClaude(prompt, "Python 2D Cartoon Prompt কপি হয়েছে! Claude-এ Paste করুন");
            }
        });
        claudeCard.addView(askClaudeBtn, aclp);
        body.addView(claudeCard);

        // Code Paste & Actions Row
        LinearLayout actionRow = new LinearLayout(ctx);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        arlp.topMargin = Theme.dp(ctx, 10);

        TextView pastePyBtn = makeBtn(ctx, "📋 Paste Python Code", Theme.CYAN, Theme.TEXT_DARK);
        pastePyBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String clip = readClip(ctx);
                if (clip.isEmpty()) {
                    Toast.makeText(ctx, "ক্লিপবোর্ডে Python কোড নেই", Toast.LENGTH_SHORT).show();
                } else {
                    codeBox.setText(extractPython(clip));
                    runCodeNow();
                }
            }
        });
        actionRow.addView(pastePyBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f));

        TextView runBtn = makeBtn(ctx, "▶ ফ্রেম রান ও প্রিভিউ", Theme.EMERALD, Theme.TEXT_DARK);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rlp.leftMargin = Theme.dp(ctx, 8);
        runBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { runCodeNow(); }
        });
        actionRow.addView(runBtn, rlp);
        body.addView(actionRow, arlp);

        // Quick Snippet Inserts
        HorizontalScrollView snScroll = new HorizontalScrollView(ctx);
        snScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout snRow = new LinearLayout(ctx);
        snRow.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(snRow, ctx, 0, 8, 0, 6);
        final String[] snLbls = {"+ কার্টুন", "+ গাড়ি", "+ বাড়ি/গাছ", "+ ডায়ালগ", "+ রকেট", "✨ Sample"};
        final String[] snCodes = {
                "\n    draw_cartoon(\"cartoon_host\", 0.5, 0.62, 1.1)",
                "\n    draw_car(0.2 + 0.6*(t/dur), 0.76, \"#F5B731\", t)",
                "\n    draw_tree(0.18, 0.68, 1.0)\n    draw_house(0.76, 0.68, 1.0)",
                "\n    draw_speech_bubble(0.5, 0.32, \"নতুন ২ডি কার্টুন!\")",
                "\n    draw_sticker(\"sticker_rocket\", 0.75, 0.45 - 0.1*(t/dur), 1.0)",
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

        handler.post(tick);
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

    private void runCodeNow() {
        String code = extractPython(codeBox.getText().toString());
        syncCodeToProject(code);
        preview.setProject(project);
        startMs = SystemClock.uptimeMillis();
        ProjectStore.save(getContext(), project);
        Toast.makeText(getContext(), "✓ " + project.cues.size() + "টি ২ডি কার্টুন সিন রেন্ডার হচ্ছে!", Toast.LENGTH_SHORT).show();
    }

    private void syncCodeToProject(String code) {
        project.pythonCode = code;
        PyCartoonEngine.PyProgram prog = PyCartoonEngine.parse(code);
        if (prog.title != null && !prog.title.isEmpty()) project.name = prog.title;
        project.fps = prog.fps;
        project.bgmName = "inspirational_piano.m4a";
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
        tv.setTextSize(12);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        tv.setBackground(Theme.cardBg(ctx, bg, 0, 10));
        Theme.pad(tv, ctx, 10, 10, 10, 10);
        AnimHelper.applySpringTouch(tv);
        return tv;
    }

    public void stop() {
        playing = false;
        handler.removeCallbacks(tick);
    }
}
