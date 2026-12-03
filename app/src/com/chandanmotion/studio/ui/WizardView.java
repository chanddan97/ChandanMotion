package com.chandanmotion.studio.ui;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.chandanmotion.studio.data.MotionJson;
import com.chandanmotion.studio.data.ProjectStore;
import com.chandanmotion.studio.data.Prompts;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.model.Tpl;
import com.chandanmotion.studio.model.Tpls;
import com.chandanmotion.studio.render.FontManager;

import java.util.List;
import java.util.Locale;

/**
 * 4-Step Animated Video Creation Wizard mirroring the full AI + Photos + Voice workflow:
 * Step 1: Photos (img1..imgN)
 * Step 2: Size, Look (22 themes), Language & Prompt
 * Step 3: Subtitle Style, Font & "পরে নিজের voice দেব"
 * Step 4: Two-Step Claude Prompt -> Scene Plan -> Full JSON
 */
public class WizardView extends FrameLayout {

    public interface Actions {
        void onBack();
        void onPickImages();
        void onPickSrt();
        void onCopyAndOpenClaude(String promptText, String toastMsg);
        void onProjectReady(Project p);
    }

    private final Actions actions;
    private final Project project;

    private LinearLayout mediaGrid;
    private LinearLayout step1Card;
    private EditText promptInput;
    private EditText claudeReplyBox;
    private LinearLayout planCardsBox;
    private TextView planStatusBanner;
    private TextView buildJsonBtn;
    private TextView autoClipBanner;
    private boolean scriptOnlyMode = false;
    private TextView modePhotoBtn, modeScriptBtn;

    private final TextView[] aspectBtns = new TextView[4];
    private final TextView[] langBtns = new TextView[3];
    private final TextView[] durBtns = new TextView[5];
    private final TextView[] posBtns = new TextView[3];
    private LinearLayout lookRow;
    private LinearLayout subRow;
    private LinearLayout fontRow;

    public WizardView(final Context ctx, final Project p, final Actions actions) {
        super(ctx);
        this.project = p;
        this.actions = actions;

        addView(new AnimatedBgView(ctx), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout outer = new LinearLayout(ctx);
        outer.setOrientation(LinearLayout.VERTICAL);

        // Top Bar
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0xDD0B0F1A);
        Theme.pad(top, ctx, 12, 12, 12, 12);

        TextView back = new TextView(ctx);
        back.setText("← হোম");
        back.setTextColor(Theme.CYAN);
        back.setTextSize(14);
        back.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(back, ctx, 8, 6, 12, 6);
        AnimHelper.applySpringTouch(back);
        back.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onBack(); }
        });
        top.addView(back);

        TextView title = new TextView(ctx);
        title.setText("নতুন ভিডিও স্টুডিও");
        title.setTextColor(Theme.TEXT);
        title.setTextSize(17);
        title.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView srtBtn = new TextView(ctx);
        srtBtn.setText("SRT দিন");
        srtBtn.setTextColor(Theme.GOLD);
        srtBtn.setTextSize(12);
        srtBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        srtBtn.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.GOLD, 10));
        Theme.pad(srtBtn, ctx, 10, 6, 10, 6);
        AnimHelper.applySpringTouch(srtBtn);
        srtBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onPickSrt(); }
        });
        top.addView(srtBtn);
        outer.addView(top);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(body, ctx, 14, 14, 14, 32);

        // ---------------- MODE SWITCH: PHOTO+AI vs SCRIPT->JSON ----------------
        LinearLayout modeRow = new LinearLayout(ctx);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        Theme.pad(modeRow, ctx, 0, 0, 0, 8);
        modePhotoBtn = new TextView(ctx);
        modePhotoBtn.setText("🖼️ ছবি + AI মোড");
        modePhotoBtn.setGravity(Gravity.CENTER);
        modePhotoBtn.setTextSize(13);
        modePhotoBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(modePhotoBtn, ctx, 10, 10, 10, 10);
        AnimHelper.applySpringTouch(modePhotoBtn);
        modePhotoBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { setScriptMode(false); }
        });
        modeRow.addView(modePhotoBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        modeScriptBtn = new TextView(ctx);
        modeScriptBtn.setText("📜 Script → ভিডিও");
        modeScriptBtn.setGravity(Gravity.CENTER);
        modeScriptBtn.setTextSize(13);
        modeScriptBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(modeScriptBtn, ctx, 10, 10, 10, 10);
        LinearLayout.LayoutParams mslp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        mslp.leftMargin = Theme.dp(ctx, 8);
        AnimHelper.applySpringTouch(modeScriptBtn);
        modeScriptBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { setScriptMode(true); }
        });
        modeRow.addView(modeScriptBtn, mslp);
        body.addView(modeRow);

        // ---------------- STEP 1: PHOTOS ----------------
        body.addView(sectionHeader(ctx, "ধাপ ১", "ছবি দিন (img1, img2, ...)"));
        step1Card = makeCard(ctx);

        TextView addImgBtn = new TextView(ctx);
        addImgBtn.setText("＋ গ্যালারি থেকে ছবি যোগ করুন");
        addImgBtn.setTextColor(Theme.TEXT_DARK);
        addImgBtn.setTextSize(14);
        addImgBtn.setGravity(Gravity.CENTER);
        addImgBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        addImgBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 12));
        Theme.pad(addImgBtn, ctx, 14, 12, 14, 12);
        AnimHelper.applySpringTouch(addImgBtn);
        addImgBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onPickImages(); }
        });
        step1Card.addView(addImgBtn);

        mediaGrid = new LinearLayout(ctx);
        mediaGrid.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView mediaScroll = new HorizontalScrollView(ctx);
        mediaScroll.setHorizontalScrollBarEnabled(false);
        mediaScroll.addView(mediaGrid);
        Theme.pad(mediaScroll, ctx, 0, 10, 0, 0);
        step1Card.addView(mediaScroll);
        body.addView(step1Card);

        // ---------------- STEP 2: SIZE, LOOK, LANGUAGE & PROMPT ----------------
        body.addView(sectionHeader(ctx, "ধাপ ২", "সাইজ, Look ও ভিডিও বিবরণ"));
        LinearLayout step2Card = makeCard(ctx);

        step2Card.addView(subLabel(ctx, "ভিডিও সাইজ (Aspect Ratio)"));
        LinearLayout aspRow = new LinearLayout(ctx);
        aspRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] aspects = {"9:16", "16:9", "1:1", "4:5"};
        final String[] aspSub = {"Reels", "YouTube", "Post", "Feed"};
        final int[] aspW = {720, 1280, 1080, 1080};
        final int[] aspH = {1280, 720, 1080, 1350};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView b = new TextView(ctx);
            b.setText(aspects[i] + "\n" + aspSub[i]);
            b.setGravity(Gravity.CENTER);
            b.setTextSize(12);
            b.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            Theme.pad(b, ctx, 6, 10, 6, 10);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = Theme.dp(ctx, 6);
            AnimHelper.applySpringTouch(b);
            b.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.aspect = aspects[idx];
                    project.w = aspW[idx];
                    project.h = aspH[idx];
                    refreshSelections();
                }
            });
            aspectBtns[i] = b;
            aspRow.addView(b, lp);
        }
        step2Card.addView(aspRow);

        step2Card.addView(subLabel(ctx, "Look / থিম (২২টি প্রফেশনাল লুক)"));
        lookRow = new LinearLayout(ctx);
        lookRow.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView lookScroll = new HorizontalScrollView(ctx);
        lookScroll.setHorizontalScrollBarEnabled(false);
        lookScroll.addView(lookRow);
        step2Card.addView(lookScroll);

        step2Card.addView(subLabel(ctx, "ভাষা"));
        LinearLayout langRow = new LinearLayout(ctx);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] langs = {"বাংলা + English", "শুদ্ধ বাংলা", "English"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView b = new TextView(ctx);
            b.setText(langs[i]);
            b.setGravity(Gravity.CENTER);
            b.setTextSize(12);
            b.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            Theme.pad(b, ctx, 6, 8, 6, 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = Theme.dp(ctx, 6);
            AnimHelper.applySpringTouch(b);
            b.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.language = langs[idx];
                    refreshSelections();
                }
            });
            langBtns[i] = b;
            langRow.addView(b, lp);
        }
        step2Card.addView(langRow);

        step2Card.addView(subLabel(ctx, "কেমন ভিডিও চান লিখুন"));
        promptInput = new EditText(ctx);
        promptInput.setHint("যেমন: যে ছবিগুলো দিলাম সেগুলো দিয়ে অ্যাপ প্রোমো ভিডিও হবে, প্রিমিয়াম ব্যাকগ্রাউন্ড...");
        promptInput.setHintTextColor(Theme.TEXT_DIM);
        promptInput.setTextColor(Theme.TEXT);
        promptInput.setTextSize(13);
        promptInput.setMinLines(3);
        promptInput.setGravity(Gravity.TOP | Gravity.START);
        promptInput.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 10));
        Theme.pad(promptInput, ctx, 12, 10, 12, 10);
        promptInput.setText(project.promptText);
        step2Card.addView(promptInput);

        step2Card.addView(subLabel(ctx, "দৈর্ঘ্য"));
        LinearLayout durRow = new LinearLayout(ctx);
        durRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] durs = {"Auto", "15s", "30s", "45s", "60s"};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView b = new TextView(ctx);
            b.setText(durs[i]);
            b.setGravity(Gravity.CENTER);
            b.setTextSize(12);
            Theme.pad(b, ctx, 4, 8, 4, 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = Theme.dp(ctx, 6);
            b.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.durationPref = durs[idx];
                    refreshSelections();
                }
            });
            durBtns[i] = b;
            durRow.addView(b, lp);
        }
        step2Card.addView(durRow);

        LinearLayout planSwRow = new LinearLayout(ctx);
        planSwRow.setOrientation(LinearLayout.HORIZONTAL);
        planSwRow.setGravity(Gravity.CENTER_VERTICAL);
        Theme.pad(planSwRow, ctx, 0, 12, 0, 0);
        TextView planSwLbl = new TextView(ctx);
        planSwLbl.setText("আগে Scene Plan বানান (ভুল কম হয়)");
        planSwLbl.setTextColor(Theme.TEXT);
        planSwLbl.setTextSize(13);
        planSwRow.addView(planSwLbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        final Switch planSw = new Switch(ctx);
        planSw.setChecked(project.planFirst);
        planSw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean c) { project.planFirst = c; }
        });
        planSwRow.addView(planSw);
        step2Card.addView(planSwRow);
        body.addView(step2Card);

        // ---------------- STEP 3: SUBTITLE & VOICE LATER ----------------
        body.addView(sectionHeader(ctx, "ধাপ ৩", "সাবটাইটেল ও ভয়েস সুইচ"));
        LinearLayout step3Card = makeCard(ctx);

        step3Card.addView(subLabel(ctx, "সাবটাইটেল স্টাইল"));
        subRow = new LinearLayout(ctx);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView subScroll = new HorizontalScrollView(ctx);
        subScroll.setHorizontalScrollBarEnabled(false);
        subScroll.addView(subRow);
        step3Card.addView(subScroll);

        step3Card.addView(subLabel(ctx, "সাবটাইটেল পজিশন"));
        LinearLayout posRow = new LinearLayout(ctx);
        posRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] posKeys = {"bottom", "upper", "center"};
        final String[] posLbls = {"নিচে", "একটু উপরে", "মাঝে"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView b = new TextView(ctx);
            b.setText(posLbls[i]);
            b.setGravity(Gravity.CENTER);
            b.setTextSize(12);
            Theme.pad(b, ctx, 6, 8, 6, 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = Theme.dp(ctx, 6);
            b.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.subPos = posKeys[idx];
                    refreshSelections();
                }
            });
            posBtns[i] = b;
            posRow.addView(b, lp);
        }
        step3Card.addView(posRow);

        step3Card.addView(subLabel(ctx, "বাংলা ফন্ট (৮টি প্রিমিয়াম ফন্ট)"));
        fontRow = new LinearLayout(ctx);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView fontScroll = new HorizontalScrollView(ctx);
        fontScroll.setHorizontalScrollBarEnabled(false);
        fontScroll.addView(fontRow);
        step3Card.addView(fontScroll);

        // Prominent "পরে নিজের voice দেব" switch
        LinearLayout voiceBox = new LinearLayout(ctx);
        voiceBox.setOrientation(LinearLayout.HORIZONTAL);
        voiceBox.setGravity(Gravity.CENTER_VERTICAL);
        voiceBox.setBackground(Theme.cardBg(ctx, 0xFF1A241E, Theme.EMERALD, 12));
        Theme.pad(voiceBox, ctx, 12, 12, 12, 12);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Theme.dp(ctx, 12);

        LinearLayout vInfo = new LinearLayout(ctx);
        vInfo.setOrientation(LinearLayout.VERTICAL);
        TextView vTitle = new TextView(ctx);
        vTitle.setText("🎙️ পরে নিজের voice দেব");
        vTitle.setTextColor(Theme.EMERALD);
        vTitle.setTextSize(14);
        vTitle.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        vInfo.addView(vTitle);
        TextView vSub = new TextView(ctx);
        vSub.setText("চালু রাখলে Claude প্রতি সিনের voiceText লিখে দেবে");
        vSub.setTextColor(Theme.TEXT_DIM);
        vSub.setTextSize(11);
        vInfo.addView(vSub);
        voiceBox.addView(vInfo, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Switch voiceSw = new Switch(ctx);
        voiceSw.setChecked(project.voiceLater);
        voiceSw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean c) { project.voiceLater = c; }
        });
        voiceBox.addView(voiceSw);
        step3Card.addView(voiceBox, vlp);
        body.addView(step3Card);

        // ---------------- STEP 4: CLAUDE TWO-STEP BRIDGE ----------------
        body.addView(sectionHeader(ctx, "ধাপ ৪", "Claude-এ পাঠান ও JSON বসান"));
        LinearLayout step4Card = makeCard(ctx);

        TextView copyOpenBtn = new TextView(ctx);
        copyOpenBtn.setText("📋 Copy করুন → Claude-এ Paste করুন");
        copyOpenBtn.setTextColor(Theme.TEXT_DARK);
        copyOpenBtn.setTextSize(14);
        copyOpenBtn.setGravity(Gravity.CENTER);
        copyOpenBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        copyOpenBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 12));
        Theme.pad(copyOpenBtn, ctx, 14, 14, 14, 14);
        AnimHelper.applySpringTouch(copyOpenBtn);
        copyOpenBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                project.promptText = promptInput.getText().toString().trim();
                String prompt;
                if (scriptOnlyMode) {
                    prompt = Prompts.buildScriptPrompt(project, project.promptText);
                } else {
                    prompt = project.planFirst
                            ? Prompts.buildPlanPrompt(project)
                            : Prompts.buildFullJsonPrompt(project);
                }
                actions.onCopyAndOpenClaude(prompt, "প্রম্পট কপি হয়েছে! Claude-এ Paste করে Send করুন");
            }
        });
        step4Card.addView(copyOpenBtn);

        autoClipBanner = new TextView(ctx);
        autoClipBanner.setVisibility(GONE);
        autoClipBanner.setTextColor(Theme.CYAN);
        autoClipBanner.setTextSize(12);
        autoClipBanner.setBackground(Theme.cardBg(ctx, 0xFF102230, Theme.CYAN, 10));
        Theme.pad(autoClipBanner, ctx, 10, 8, 10, 8);
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        aclp.topMargin = Theme.dp(ctx, 10);
        step4Card.addView(autoClipBanner, aclp);

        step4Card.addView(subLabel(ctx, "Claude-এর উত্তর (নিচের 'Paste' বাটনে চাপুন বা বক্সে দিন)"));
        claudeReplyBox = new EditText(ctx);
        claudeReplyBox.setHint("{\"bm\":\"plan\", ...} অথবা পুরো ভিডিও JSON এখানে Paste করুন");
        claudeReplyBox.setHintTextColor(Theme.TEXT_DIM);
        claudeReplyBox.setTextColor(Theme.CYAN);
        claudeReplyBox.setTextSize(11);
        claudeReplyBox.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        claudeReplyBox.setMinLines(4);
        claudeReplyBox.setMaxLines(7);
        claudeReplyBox.setGravity(Gravity.TOP | Gravity.START);
        claudeReplyBox.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 10));
        Theme.pad(claudeReplyBox, ctx, 10, 10, 10, 10);
        step4Card.addView(claudeReplyBox);

        // Dedicated Paste + Clear Row
        LinearLayout pasteRow = new LinearLayout(ctx);
        pasteRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prlp.topMargin = Theme.dp(ctx, 8);

        TextView pasteClipBtn = new TextView(ctx);
        pasteClipBtn.setText("📋 ক্লিপবোর্ড থেকে Paste");
        pasteClipBtn.setTextColor(Theme.TEXT_DARK);
        pasteClipBtn.setTextSize(12);
        pasteClipBtn.setGravity(Gravity.CENTER);
        pasteClipBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        pasteClipBtn.setBackground(Theme.gradBtn(ctx, Theme.CYAN, 0xFF0891B2, 10));
        Theme.pad(pasteClipBtn, ctx, 10, 10, 10, 10);
        AnimHelper.applySpringTouch(pasteClipBtn);
        pasteClipBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                String clip = readClipboard(ctx);
                if (clip.isEmpty()) {
                    Toast.makeText(ctx, "ক্লিপবোর্ডে কোনো টেক্সট নেই", Toast.LENGTH_SHORT).show();
                } else {
                    claudeReplyBox.setText(clip);
                    Toast.makeText(ctx, "Paste হয়েছে! এখন 'উত্তর প্রসেস করুন' চাপুন", Toast.LENGTH_SHORT).show();
                }
            }
        });
        pasteRow.addView(pasteClipBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));

        TextView clearBtn = new TextView(ctx);
        clearBtn.setText("✕ Clear");
        clearBtn.setTextColor(Theme.ROSE);
        clearBtn.setTextSize(12);
        clearBtn.setGravity(Gravity.CENTER);
        clearBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        clearBtn.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.ROSE, 10));
        Theme.pad(clearBtn, ctx, 10, 10, 10, 10);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f);
        clp.leftMargin = Theme.dp(ctx, 8);
        AnimHelper.applySpringTouch(clearBtn);
        clearBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { claudeReplyBox.setText(""); }
        });
        pasteRow.addView(clearBtn, clp);
        step4Card.addView(pasteRow, prlp);

        TextView applyReplyBtn = new TextView(ctx);
        applyReplyBtn.setText("⚡ উত্তর প্রসেস করুন (Plan / ভিডিও তৈরি)");
        applyReplyBtn.setTextColor(Theme.TEXT);
        applyReplyBtn.setTextSize(13);
        applyReplyBtn.setGravity(Gravity.CENTER);
        applyReplyBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        applyReplyBtn.setBackground(Theme.cardBg(ctx, Theme.CARD_ALT, Theme.GOLD, 10));
        Theme.pad(applyReplyBtn, ctx, 12, 12, 12, 12);
        LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        arlp.topMargin = Theme.dp(ctx, 8);
        AnimHelper.applySpringTouch(applyReplyBtn);
        applyReplyBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                handleClaudeReply(claudeReplyBox.getText().toString());
            }
        });
        step4Card.addView(applyReplyBtn, arlp);

        TextView offlineGenBtn = new TextView(ctx);
        offlineGenBtn.setText("⚡ অফলাইন অটো-ভিডিও বানান (Claude ছাড়াই ২ডি কার্টুন + ছবি)");
        offlineGenBtn.setTextColor(Theme.TEXT_DARK);
        offlineGenBtn.setTextSize(13);
        offlineGenBtn.setGravity(Gravity.CENTER);
        offlineGenBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        offlineGenBtn.setBackground(Theme.gradBtn(ctx, Theme.VIOLET, 0xFF7C3AED, 12));
        Theme.pad(offlineGenBtn, ctx, 12, 13, 12, 13);
        LinearLayout.LayoutParams oglp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        oglp.topMargin = Theme.dp(ctx, 10);
        AnimHelper.applySpringTouch(offlineGenBtn);
        offlineGenBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                project.promptText = promptInput.getText().toString().trim();
                com.chandanmotion.studio.data.OfflineGenerator.generate(project, project.promptText, "cartoon_host");
                ProjectStore.save(ctx, project);
                actions.onProjectReady(project);
            }
        });
        step4Card.addView(offlineGenBtn, oglp);

        planStatusBanner = new TextView(ctx);
        planStatusBanner.setVisibility(GONE);
        planStatusBanner.setTextColor(Theme.EMERALD);
        planStatusBanner.setTextSize(13);
        planStatusBanner.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(planStatusBanner, ctx, 2, 10, 2, 4);
        step4Card.addView(planStatusBanner);

        planCardsBox = new LinearLayout(ctx);
        planCardsBox.setOrientation(LinearLayout.VERTICAL);
        step4Card.addView(planCardsBox);

        buildJsonBtn = new TextView(ctx);
        buildJsonBtn.setVisibility(GONE);
        buildJsonBtn.setText("✓ ঠিক আছে — JSON বানাতে বলুন (+ ছবি Attach করুন)");
        buildJsonBtn.setTextColor(Theme.TEXT_DARK);
        buildJsonBtn.setTextSize(13);
        buildJsonBtn.setGravity(Gravity.CENTER);
        buildJsonBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        buildJsonBtn.setBackground(Theme.gradBtn(ctx, Theme.EMERALD, 0xFF059669, 12));
        Theme.pad(buildJsonBtn, ctx, 12, 13, 12, 13);
        LinearLayout.LayoutParams bjlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bjlp.topMargin = Theme.dp(ctx, 8);
        AnimHelper.applySpringTouch(buildJsonBtn);
        buildJsonBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                project.promptText = promptInput.getText().toString().trim();
                String p2 = Prompts.buildFullJsonPrompt(project);
                actions.onCopyAndOpenClaude(p2, "JSON প্রম্পট কপি হয়েছে! Claude-এ Paste করে + চেপে ছবি Attach করুন");
            }
        });
        step4Card.addView(buildJsonBtn, bjlp);

        body.addView(step4Card);

        scroll.addView(body);
        outer.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(outer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        refreshMediaGrid();
        refreshLookRow();
        refreshSubRow();
        refreshFontRow();
        refreshSelections();
        setScriptMode(false);
    }

    public void setScriptMode(boolean scriptMode) {
        this.scriptOnlyMode = scriptMode;
        Context ctx = getContext();
        styleChip(ctx, modePhotoBtn, !scriptMode);
        styleChip(ctx, modeScriptBtn, scriptMode);
        if (step1Card != null) step1Card.setVisibility(scriptMode ? GONE : VISIBLE);
        if (promptInput != null) {
            promptInput.setHint(scriptMode
                    ? "এখানে আপনার পুরো বাংলা বা English স্ক্রিপ্ট/গল্প লিখুন বা Paste করুন..."
                    : "যেমন: যে ছবিগুলো দিলাম সেগুলো দিয়ে অ্যাপ প্রোমো ভিডিও হবে, প্রিমিয়াম ব্যাকগ্রাউন্ড...");
        }
    }

    private String readClipboard(Context ctx) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(ctx);
                return cs == null ? "" : cs.toString().trim();
            }
        } catch (Exception ignored) {}
        return "";
    }

    public void onClipboardDetected(String raw) {
        if (raw == null || raw.trim().isEmpty()) return;
        String clean = MotionJson.extractJsonObject(raw);
        if (clean.isEmpty() || !clean.contains("\"scenes\"")) return;
        if (clean.equals(claudeReplyBox.getText().toString().trim())) return;
        claudeReplyBox.setText(clean);
        autoClipBanner.setVisibility(VISIBLE);
        autoClipBanner.setText("✦ ক্লিপবোর্ড থেকে Claude-এর উত্তর অটো পাওয়া গেছে!");
        handleClaudeReply(clean);
    }

    public void handleClaudeReply(String raw) {
        Context ctx = getContext();
        if (raw == null || raw.trim().isEmpty()) {
            Toast.makeText(ctx, "আগে Claude-এর উত্তর Paste করুন", Toast.LENGTH_SHORT).show();
            return;
        }
        if (MotionJson.looksLikePlan(raw)) {
            MotionJson.PlanResult pr = MotionJson.parsePlan(raw);
            project.planJson = MotionJson.extractJsonObject(raw);
            if (!pr.title.isEmpty()) project.name = pr.title;
            planStatusBanner.setVisibility(VISIBLE);
            planStatusBanner.setText("✓ Scene Plan ঠিক আছে (" + pr.scenes.size() + "টি সিন)");
            planCardsBox.removeAllViews();
            for (MotionJson.PlanScene ps : pr.scenes) {
                LinearLayout c = new LinearLayout(ctx);
                c.setOrientation(LinearLayout.VERTICAL);
                c.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 10));
                Theme.pad(c, ctx, 10, 8, 10, 8);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = Theme.dp(ctx, 6);

                TextView h = new TextView(ctx);
                h.setText(String.format(Locale.US, "• %s (%.1fs)", ps.name, ps.dur));
                h.setTextColor(Theme.GOLD);
                h.setTextSize(13);
                h.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
                c.addView(h);

                if (!ps.show.isEmpty()) {
                    TextView sh = new TextView(ctx);
                    sh.setText(ps.show);
                    sh.setTextColor(Theme.TEXT);
                    sh.setTextSize(11);
                    c.addView(sh);
                }
                if (!ps.voice.isEmpty()) {
                    TextView vo = new TextView(ctx);
                    vo.setText("🎙️ " + ps.voice);
                    vo.setTextColor(Theme.CYAN);
                    vo.setTextSize(11);
                    c.addView(vo);
                }
                planCardsBox.addView(c, lp);
            }
            buildJsonBtn.setVisibility(VISIBLE);
            ProjectStore.save(ctx, project);
            return;
        }

        // Full Motion JSON
        String err = MotionJson.applyToProject(project, raw);
        if (err != null) {
            Toast.makeText(ctx, err, Toast.LENGTH_LONG).show();
            return;
        }
        ProjectStore.save(ctx, project);
        actions.onProjectReady(project);
    }

    public void refreshMediaGrid() {
        mediaGrid.removeAllViews();
        final Context ctx = getContext();
        if (project.media.isEmpty()) {
            TextView hint = new TextView(ctx);
            hint.setText("এখনো কোনো ছবি যোগ করা হয়নি (ঐচ্ছিক)");
            hint.setTextColor(Theme.TEXT_DIM);
            hint.setTextSize(12);
            mediaGrid.addView(hint);
            return;
        }
        for (int i = 0; i < project.media.size(); i++) {
            final int idx = i;
            final Project.MediaItem m = project.media.get(i);
            FrameLayout box = new FrameLayout(ctx);
            box.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Theme.dp(ctx, 78), Theme.dp(ctx, 96));
            lp.rightMargin = Theme.dp(ctx, 8);

            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            try { iv.setImageBitmap(BitmapFactory.decodeFile(m.path)); } catch (Exception ignored) {}
            box.addView(iv, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            TextView badge = new TextView(ctx);
            badge.setText(m.id);
            badge.setTextColor(Theme.TEXT_DARK);
            badge.setTextSize(10);
            badge.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
            badge.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 6));
            Theme.pad(badge, ctx, 5, 2, 5, 2);
            LayoutParams blp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
            blp.setMargins(Theme.dp(ctx, 4), 0, 0, Theme.dp(ctx, 4));
            box.addView(badge, blp);

            TextView rm = new TextView(ctx);
            rm.setText("✕");
            rm.setTextColor(0xFFFFFFFF);
            rm.setTextSize(11);
            rm.setBackgroundColor(0xAA000000);
            Theme.pad(rm, ctx, 5, 1, 5, 1);
            LayoutParams rlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
            rm.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.media.remove(idx);
                    for (int k = 0; k < project.media.size(); k++) project.media.get(k).id = "img" + (k + 1);
                    refreshMediaGrid();
                }
            });
            box.addView(rm, rlp);
            mediaGrid.addView(box, lp);
        }
    }

    private void refreshLookRow() {
        lookRow.removeAllViews();
        Context ctx = getContext();
        List<Tpl> all = Tpls.all();
        for (final Tpl t : all) {
            boolean sel = t.id.equalsIgnoreCase(project.templateId);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(Theme.cardBg(ctx, t.bgTop, sel ? Theme.GOLD : Theme.BORDER, 10));
            Theme.pad(card, ctx, 10, 8, 10, 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Theme.dp(ctx, 8);
            card.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.templateId = t.id;
                    project.accentColor = t.accent;
                    project.bgColor = t.bgTop;
                    refreshLookRow();
                }
            });

            TextView name = new TextView(ctx);
            name.setText(t.name);
            name.setTextColor(t.accent);
            name.setTextSize(12);
            name.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            card.addView(name);

            TextView tag = new TextView(ctx);
            tag.setText(t.tag);
            tag.setTextColor(t.text);
            tag.setTextSize(10);
            card.addView(tag);
            lookRow.addView(card, lp);
        }
    }

    private void refreshSubRow() {
        subRow.removeAllViews();
        Context ctx = getContext();
        final String[] keys = {"wordbox", "popword", "karaoke", "glowkaraoke", "boldviral", "yellowbar", "bubble", "neon", "blackbox", "clean"};
        final String[] names = {"Word Box", "Pop Word", "Karaoke", "Glow Karaoke", "Bold Viral", "Yellow Bar", "Bubble", "Neon", "Black Box", "Clean"};
        for (int i = 0; i < keys.length; i++) {
            final int idx = i;
            boolean sel = keys[i].equalsIgnoreCase(project.subStyle);
            TextView b = new TextView(ctx);
            b.setText(names[i]);
            b.setTextColor(sel ? Theme.TEXT_DARK : Theme.TEXT);
            b.setTextSize(12);
            b.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            b.setBackground(sel ? Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10)
                    : Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 10));
            Theme.pad(b, ctx, 12, 8, 12, 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Theme.dp(ctx, 8);
            b.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.subStyle = keys[idx];
                    refreshSubRow();
                }
            });
            subRow.addView(b, lp);
        }
    }

    private void refreshFontRow() {
        fontRow.removeAllViews();
        Context ctx = getContext();
        for (int i = 0; i < FontManager.FONTS.length; i++) {
            final int idx = i;
            boolean sel = FontManager.FONTS[i].equals(project.fontName);
            TextView b = new TextView(ctx);
            b.setText(FontManager.LABELS[i]);
            b.setTextColor(sel ? Theme.TEXT_DARK : Theme.TEXT);
            b.setTextSize(12);
            b.setTypeface(FontManager.get(ctx, FontManager.FONTS[i]));
            b.setBackground(sel ? Theme.gradBtn(ctx, Theme.CYAN, 0xFF0891B2, 10)
                    : Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 10));
            Theme.pad(b, ctx, 12, 8, 12, 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Theme.dp(ctx, 8);
            b.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    project.fontName = FontManager.FONTS[idx];
                    refreshFontRow();
                }
            });
            fontRow.addView(b, lp);
        }
    }

    private void refreshSelections() {
        Context ctx = getContext();
        String[] aspects = {"9:16", "16:9", "1:1", "4:5"};
        for (int i = 0; i < 4; i++) styleChip(ctx, aspectBtns[i], aspects[i].equals(project.aspect));
        String[] langs = {"বাংলা + English", "শুদ্ধ বাংলা", "English"};
        for (int i = 0; i < 3; i++) styleChip(ctx, langBtns[i], langs[i].equals(project.language));
        String[] durs = {"Auto", "15s", "30s", "45s", "60s"};
        for (int i = 0; i < 5; i++) styleChip(ctx, durBtns[i], durs[i].equals(project.durationPref));
        String[] posKeys = {"bottom", "upper", "center"};
        for (int i = 0; i < 3; i++) styleChip(ctx, posBtns[i], posKeys[i].equals(project.subPos));
    }

    private void styleChip(Context ctx, TextView tv, boolean sel) {
        tv.setTextColor(sel ? Theme.TEXT_DARK : Theme.TEXT);
        tv.setBackground(sel ? Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 10)
                : Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 10));
    }

    private View sectionHeader(Context ctx, String badge, String title) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Theme.pad(row, ctx, 2, 14, 2, 6);

        TextView b = new TextView(ctx);
        b.setText(badge);
        b.setTextColor(Theme.TEXT_DARK);
        b.setTextSize(11);
        b.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        b.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 8));
        Theme.pad(b, ctx, 8, 3, 8, 3);
        row.addView(b);

        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextColor(Theme.TEXT);
        t.setTextSize(15);
        t.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(t, ctx, 10, 0, 0, 0);
        row.addView(t);
        return row;
    }

    private LinearLayout makeCard(Context ctx) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 14));
        Theme.pad(c, ctx, 14, 14, 14, 14);
        return c;
    }

    private TextView subLabel(Context ctx, String txt) {
        TextView t = new TextView(ctx);
        t.setText(txt);
        t.setTextColor(Theme.TEXT_DIM);
        t.setTextSize(12);
        t.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(t, ctx, 2, 10, 2, 5);
        return t;
    }
}
