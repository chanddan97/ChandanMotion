package com.chandanmotion.studio.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.chandanmotion.studio.data.CodeValidator;
import com.chandanmotion.studio.data.ProjectStore;
import com.chandanmotion.studio.data.Prompts;
import com.chandanmotion.studio.export.HyperFrameExporter;
import com.chandanmotion.studio.export.VideoExporter;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FontManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Built-in HyperFrames Studio (HTML5 + CSS + GSAP + Official HyperFrames Skill & Themes).
 * Runs 100% offline via Android WebView deterministic seek + Frame-by-Frame MP4 capture.
 */
public class HyperFramesStudioView extends FrameLayout {

    public interface Actions {
        void onBack();
        void onCopyAndOpenClaude(String prompt, String toast);
    }

    private final Project project;
    private final Actions actions;
    private final WebView webView;
    private final EditText ideaBox;
    private final EditText htmlBox;
    private final TextView errorBox;
    private final SeekBar scrubber;
    private final TextView timeLbl;
    private final TextView playBtn;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean playing = false;
    private double curSec = 0.0;
    private double totalSec = 10.0;
    private long playWallStart;
    private double playBaseSec;

    private final Runnable loop = new Runnable() {
        public void run() {
            if (!playing) return;
            curSec = (playBaseSec + (SystemClock.uptimeMillis() - playWallStart) / 1000.0) % Math.max(2.0, totalSec);
            seekWeb(curSec);
            scrubber.setProgress((int) Math.round(curSec * 10));
            updateTimeLabel();
            handler.postDelayed(this, 33);
        }
    };

    public HyperFramesStudioView(final Context ctx, final Project p, final Actions actions) {
        super(ctx);
        this.project = p;
        this.actions = actions;
        setBackgroundColor(Theme.BG);

        if (project.hyperHtml == null || project.hyperHtml.trim().isEmpty()) {
            project.hyperHtml = readAsset(ctx, "hyperframes/demo_composition.html");
        }
        parseDuration(project.hyperHtml);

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
        title.setText("🌐 HyperFrames");
        title.setTextColor(Theme.GOLD);
        title.setTextSize(15);
        title.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView helpBtn = chip(ctx, "❓ How to Work", Theme.CYAN);
        helpBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { showHowToWorkDialog(); }
        });
        top.addView(helpBtn);

        TextView expBtn = new TextView(ctx);
        expBtn.setText("MP4");
        expBtn.setTextColor(Theme.TEXT_DARK);
        expBtn.setTextSize(12);
        expBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        expBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10));
        Theme.pad(expBtn, ctx, 12, 7, 12, 7);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.leftMargin = Theme.dp(ctx, 6);
        AnimHelper.applySpringTouch(expBtn);
        expBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { startRenderDialog(); }
        });
        top.addView(expBtn, elp);
        outer.addView(top);

        // Live WebView Stage (fixed 9:16 or 16:9 fitted frame)
        FrameLayout stageWrap = new FrameLayout(ctx);
        stageWrap.setBackgroundColor(0xFF04060A);
        webView = new WebView(ctx);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setAllowFileAccess(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.setWebViewClient(new WebViewClient() {
            public void onPageFinished(WebView view, String url) {
                seekWeb(curSec);
            }
        });
        int stageW = Theme.dp(ctx, 145);
        int stageH = Theme.dp(ctx, 240);
        FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(stageW, stageH, Gravity.CENTER);
        stageWrap.addView(webView, wlp);
        outer.addView(stageWrap, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Theme.dp(ctx, 250)));

        // Scrubber Row
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Theme.SURFACE);
        Theme.pad(bar, ctx, 10, 6, 10, 6);

        playBtn = new TextView(ctx);
        playBtn.setText("▶");
        playBtn.setTextColor(Theme.TEXT_DARK);
        playBtn.setTextSize(13);
        playBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 8));
        Theme.pad(playBtn, ctx, 12, 6, 12, 6);
        playBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { togglePlay(); }
        });
        bar.addView(playBtn);

        scrubber = new SeekBar(ctx);
        scrubber.setMax((int) Math.round(totalSec * 10));
        scrubber.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int prog, boolean fromUser) {
                if (fromUser) {
                    curSec = prog / 10.0;
                    playBaseSec = curSec;
                    playWallStart = SystemClock.uptimeMillis();
                    seekWeb(curSec);
                    updateTimeLabel();
                }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        bar.addView(scrubber, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        timeLbl = new TextView(ctx);
        timeLbl.setTextColor(Theme.TEXT_DIM);
        timeLbl.setTextSize(11);
        timeLbl.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        updateTimeLabel();
        bar.addView(timeLbl);
        outer.addView(bar);

        // Scrollable Studio Body
        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(body, ctx, 12, 10, 12, 24);

        // Live Linter / Error Checker Box
        errorBox = new TextView(ctx);
        errorBox.setTextSize(11);
        errorBox.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(errorBox, ctx, 10, 8, 10, 8);
        body.addView(errorBox);

        // Official Theme Switcher
        HorizontalScrollView thScroll = new HorizontalScrollView(ctx);
        thScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout thRow = new LinearLayout(ctx);
        thRow.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(thRow, ctx, 0, 8, 0, 6);

        final String[] thFiles = {"bold.css", "editorial.css", "neutral.css"};
        final String[] thNames = {"Theme: Bold", "Theme: Editorial", "Theme: Neutral"};
        for (int i = 0; i < thFiles.length; i++) {
            final int idx = i;
            TextView tb = chip(ctx, thNames[i], Theme.VIOLET);
            tb.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    String html = htmlBox.getText().toString()
                            .replace("themes/bold.css", "themes/" + thFiles[idx])
                            .replace("themes/editorial.css", "themes/" + thFiles[idx])
                            .replace("themes/neutral.css", "themes/" + thFiles[idx]);
                    htmlBox.setText(html);
                    applyHtml(html);
                }
            });
            thRow.addView(tb);
        }
        TextView demoBtn = chip(ctx, "✨ Demo লোড", Theme.GOLD);
        demoBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String demo = readAsset(ctx, "hyperframes/demo_composition.html");
                htmlBox.setText(demo);
                applyHtml(demo);
            }
        });
        thRow.addView(demoBtn);

        TextView skillBtn = chip(ctx, "📖 Skill দেখুন", Theme.EMERALD);
        skillBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { showSkillViewer(); }
        });
        thRow.addView(skillBtn);
        thScroll.addView(thRow);
        body.addView(thScroll);

        // Free AI Prompt Builder (Optional — 100% Free Chat)
        LinearLayout aiCard = new LinearLayout(ctx);
        aiCard.setOrientation(LinearLayout.VERTICAL);
        aiCard.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 12));
        Theme.pad(aiCard, ctx, 12, 10, 12, 10);

        TextView aiH = new TextView(ctx);
        aiH.setText("ফ্রি AI দিয়ে নতুন HyperFrames ভিডিও কোড (Claude/Gemini ফ্রি চ্যাট)");
        aiH.setTextColor(Theme.GOLD);
        aiH.setTextSize(12);
        aiH.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        aiCard.addView(aiH);

        ideaBox = new EditText(ctx);
        ideaBox.setHint("ভিডিওর আইডিয়া লিখুন (যেমন: টেক চ্যানেল ইন্ট্রো বা বাংলা মোটিভেশন)...");
        ideaBox.setHintTextColor(Theme.TEXT_DIM);
        ideaBox.setTextColor(Theme.TEXT);
        ideaBox.setTextSize(12);
        ideaBox.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 8));
        Theme.pad(ideaBox, ctx, 10, 8, 10, 8);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Theme.dp(ctx, 6);
        aiCard.addView(ideaBox, ilp);

        TextView copyPromptBtn = new TextView(ctx);
        copyPromptBtn.setText("📋 HyperFrames Skill + Prompt Copy → Claude খুলুন");
        copyPromptBtn.setTextColor(Theme.TEXT_DARK);
        copyPromptBtn.setTextSize(12);
        copyPromptBtn.setGravity(Gravity.CENTER);
        copyPromptBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        copyPromptBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10));
        Theme.pad(copyPromptBtn, ctx, 10, 10, 10, 10);
        LinearLayout.LayoutParams cplp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cplp.topMargin = Theme.dp(ctx, 8);
        AnimHelper.applySpringTouch(copyPromptBtn);
        copyPromptBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String pr = Prompts.buildHyperFramesPrompt(ctx, project, ideaBox.getText().toString());
                actions.onCopyAndOpenClaude(pr, "HyperFrames Skill সহ প্রম্পট কপি হয়েছে! Claude-এ Paste করুন");
            }
        });
        aiCard.addView(copyPromptBtn, cplp);
        body.addView(aiCard);

        // Paste & Run Row
        LinearLayout prRow = new LinearLayout(ctx);
        prRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prlp.topMargin = Theme.dp(ctx, 10);

        TextView pasteBtn = new TextView(ctx);
        pasteBtn.setText("📋 Paste HTML");
        pasteBtn.setTextColor(Theme.TEXT_DARK);
        pasteBtn.setTextSize(12);
        pasteBtn.setGravity(Gravity.CENTER);
        pasteBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        pasteBtn.setBackground(Theme.gradBtn(ctx, Theme.CYAN, 0xFF0891B2, 10));
        Theme.pad(pasteBtn, ctx, 10, 10, 10, 10);
        pasteBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String c = readClip(ctx);
                if (c.isEmpty()) Toast.makeText(ctx, "ক্লিপবোর্ড খালি", Toast.LENGTH_SHORT).show();
                else {
                    String html = extractHtml(c);
                    htmlBox.setText(html);
                    applyHtml(html);
                }
            }
        });
        prRow.addView(pasteBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView runBtn = new TextView(ctx);
        runBtn.setText("▶ Lint ও রান করুন");
        runBtn.setTextColor(Theme.TEXT_DARK);
        runBtn.setTextSize(12);
        runBtn.setGravity(Gravity.CENTER);
        runBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        runBtn.setBackground(Theme.gradBtn(ctx, Theme.EMERALD, 0xFF059669, 10));
        Theme.pad(runBtn, ctx, 10, 10, 10, 10);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rlp.leftMargin = Theme.dp(ctx, 8);
        runBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { applyHtml(extractHtml(htmlBox.getText().toString())); }
        });
        prRow.addView(runBtn, rlp);
        body.addView(prRow, prlp);

        // HTML Code Editor
        htmlBox = new EditText(ctx);
        htmlBox.setText(project.hyperHtml);
        htmlBox.setTextColor(0xFF93C5FD);
        htmlBox.setBackground(Theme.cardBg(ctx, 0xFF0A0E17, Theme.BORDER, 10));
        htmlBox.setTextSize(11);
        htmlBox.setMinLines(10);
        htmlBox.setGravity(Gravity.TOP | Gravity.START);
        htmlBox.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        Theme.pad(htmlBox, ctx, 10, 10, 10, 10);
        LinearLayout.LayoutParams hblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hblp.topMargin = Theme.dp(ctx, 8);
        body.addView(htmlBox, hblp);

        scroll.addView(body);
        outer.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(outer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        applyHtml(project.hyperHtml);
    }

    public void onClipboardDetected(String raw) {
        if (raw == null) return;
        String ext = extractHtml(raw);
        if (ext.contains("data-composition-id") || ext.contains("window.__timelines")) {
            if (!ext.equals(htmlBox.getText().toString().trim())) {
                htmlBox.setText(ext);
                applyHtml(ext);
                Toast.makeText(getContext(), "✦ ক্লিপবোর্ড থেকে HyperFrames কোড লোড হয়েছে!", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void applyHtml(String html) {
        project.hyperHtml = html;
        CodeValidator.Result vr = CodeValidator.validateHyperFrames(html);
        errorBox.setText(vr.summary());
        errorBox.setTextColor(vr.ok ? (vr.warnings.isEmpty() ? Theme.EMERALD : Theme.GOLD) : Theme.ROSE);
        errorBox.setBackground(Theme.cardBg(getContext(),
                vr.ok ? 0xFF0F221A : 0xFF281018,
                vr.ok ? Theme.EMERALD : Theme.ROSE, 10));

        parseDuration(html);
        scrubber.setMax((int) Math.round(totalSec * 10));
        curSec = 0;
        webView.loadDataWithBaseURL("file:///android_asset/hyperframes/", html, "text/html", "UTF-8", null);
        ProjectStore.save(getContext(), project);
    }

    private void parseDuration(String html) {
        totalSec = 10.0;
        if (html == null) return;
        Matcher m = Pattern.compile("data-duration=\"([0-9.]+)\"").matcher(html);
        if (m.find()) {
            try { totalSec = Math.max(2.0, Double.parseDouble(m.group(1))); } catch (Exception ignored) {}
        }
    }

    private void seekWeb(double sec) {
        webView.evaluateJavascript(String.format(Locale.US, "if(window.__hfSeek) window.__hfSeek(%.4f);", sec), null);
    }

    private void togglePlay() {
        if (playing) {
            stop();
        } else {
            playing = true;
            playBtn.setText("❚❚");
            playBaseSec = curSec;
            playWallStart = SystemClock.uptimeMillis();
            handler.post(loop);
        }
    }

    public void stop() {
        playing = false;
        playBtn.setText("▶");
        handler.removeCallbacks(loop);
    }

    private void updateTimeLabel() {
        timeLbl.setText(String.format(Locale.US, " %.1fs / %.1fs", curSec, totalSec));
    }

    private void startRenderDialog() {
        stop();
        final Context ctx = getContext();
        final String[] opts = {"720p HD (30 FPS)", "1080p Full HD (30 FPS)"};
        new AlertDialog.Builder(ctx)
                .setTitle("🎬 HyperFrames MP4 এক্সপোর্ট")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        runExport(which == 1);
                    }
                })
                .show();
    }

    private void runExport(final boolean hd1080) {
        final Context ctx = getContext();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(box, ctx, 20, 16, 20, 16);
        final TextView msg = new TextView(ctx);
        msg.setText("WebView প্রস্তুত হচ্ছে…");
        msg.setTextColor(Theme.TEXT);
        box.addView(msg);
        final ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        Theme.pad(pb, ctx, 0, 12, 0, 0);
        box.addView(pb);

        final boolean[] cancelled = {false};
        final AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle("HyperFrames রেন্ডার হচ্ছে")
                .setView(box)
                .setCancelable(false)
                .setNegativeButton("বাতিল", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { cancelled[0] = true; }
                })
                .create();
        dlg.show();

        final int w = hd1080 ? 1080 : 720;
        final int h = hd1080 ? 1920 : 1280;
        final long durMs = Math.round(totalSec * 1000.0);

        new Thread(new Runnable() {
            public void run() {
                File af = (project.audioPath != null && !project.audioPath.isEmpty())
                        ? new File(project.audioPath) : null;
                final VideoExporter.Result res = HyperFrameExporter.export(
                        ctx, project, webView, w, h, 30, durMs, af, new VideoExporter.Progress() {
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
                            Toast.makeText(ctx, "বাতিল করা হয়েছে", Toast.LENGTH_SHORT).show();
                        } else if (res.error != null) {
                            new AlertDialog.Builder(ctx).setTitle("এরর").setMessage(res.error).setPositiveButton("ঠিক আছে", null).show();
                        } else {
                            new AlertDialog.Builder(ctx)
                                    .setTitle("✓ HyperFrames MP4 রেডি!")
                                    .setMessage("গ্যালারির Movies/ChandanMotion ফোল্ডারে সেভ হয়েছে।")
                                    .setPositiveButton("দারুণ!", null)
                                    .show();
                        }
                    }
                });
            }
        }).start();
    }

    private void showHowToWorkDialog() {
        String txt = ""
                + "🌐 HyperFrames কীভাবে কাজ করে?\n\n"
                + "১) সাধারণ ভিডিওর মতো সময় ধরে নয়, HyperFrames HTML5 + CSS + GSAP টাইমলাইনকে প্রতিটি ফ্রেমে (0.00s, 0.03s, 0.06s...) নির্ভুলভাবে Seek করে।\n\n"
                + "২) ডেমো দেখতে:\n"
                + "   • উপরে '▶' বাটন চাপুন বা স্ক্রাবার টানুন—সাথে সাথেই HTML5 + GSAP অ্যানিমেশন চলবে!\n"
                + "   • থিম বদলাতে 'Bold / Editorial / Neutral' চিপে চাপুন।\n\n"
                + "৩) নতুন ভিডিও বানাতে:\n"
                + "   • AI ছাড়াই: Demo কোড এডিট করে লেখা/সময় বদলান।\n"
                + "   • ফ্রি AI দিয়ে: আইডিয়া লিখে 'HyperFrames Skill + Prompt Copy' চাপুন → ফ্রি Claude/Gemini থেকে HTML কোড এনে Paste করুন।\n\n"
                + "৪) ভুল ধরতে:\n"
                + "   • কোডে কোনো ভুল থাকলে উপরের সবুজ/লাল Linter বক্স সাথে সাথে বলে দেবে।\n\n"
                + "৫) MP4 এক্সপোর্ট:\n"
                + "   • ডান-উপরের 'MP4' চাপলে WebView প্রতিটি ফ্রেম ক্যাপচার করে 1080p ভিডিও বানাবে!";
        new AlertDialog.Builder(getContext())
                .setTitle("❓ HyperFrames টিউটোরিয়াল")
                .setMessage(txt)
                .setPositiveButton("বুঝেছি!", null)
                .show();
    }

    private void showSkillViewer() {
        ScrollView sv = new ScrollView(getContext());
        TextView tv = new TextView(getContext());
        tv.setText(readAsset(getContext(), "hyperframes/skills/SKILL.md"));
        tv.setTextColor(Theme.TEXT);
        tv.setTextSize(11);
        tv.setTypeface(FontManager.get(getContext(), "JetBrainsMono-Regular.ttf"));
        Theme.pad(tv, getContext(), 12, 10, 12, 10);
        sv.addView(tv);
        new AlertDialog.Builder(getContext())
                .setTitle("📖 Built-in HyperFrames SKILL.md")
                .setView(sv)
                .setPositiveButton("বন্ধ", null)
                .show();
    }

    private TextView chip(Context ctx, String txt, int col) {
        TextView tv = new TextView(ctx);
        tv.setText(txt);
        tv.setTextColor(col);
        tv.setTextSize(11);
        tv.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        tv.setBackground(Theme.cardBg(ctx, Theme.CARD, col, 12));
        Theme.pad(tv, ctx, 9, 5, 9, 5);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Theme.dp(ctx, 6);
        tv.setLayoutParams(lp);
        AnimHelper.applySpringTouch(tv);
        return tv;
    }

    private String extractHtml(String raw) {
        String s = raw == null ? "" : raw.trim();
        int f = s.indexOf("```");
        if (f >= 0) {
            int nl = s.indexOf('\n', f);
            int ef = s.lastIndexOf("```");
            if (nl > f && ef > nl) s = s.substring(nl + 1, ef).trim();
        }
        return s;
    }

    private String readAsset(Context ctx, String path) {
        try {
            InputStream in = ctx.getAssets().open(path);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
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
}
