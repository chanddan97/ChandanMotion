package com.chandanmotion.studio.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.chandanmotion.studio.data.ProjectStore;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FontManager;

import java.util.List;
import java.util.Locale;

/**
 * Full Animated Professional Coder & Motion Studio Home Dashboard.
 */
public class HomeDashboardView extends FrameLayout {

    public interface Actions {
        void onNewVideo();
        void onOpenScriptMode();
        void onOpenPythonCartoon();
        void onOpenHyperFrames();
        void onOpenJsonPaste();
        void onOpenSrtVoice();
        void onOpenDemoGuide();
        void onOpenSampleDemo();
        void onOpenBugConsole();
        void onOpenProject(Project p);
        void onDeleteProject(Project p);
    }

    private final Actions actions;
    private final LinearLayout projectsBox;

    public HomeDashboardView(final Context ctx, final Actions actions) {
        super(ctx);
        this.actions = actions;

        // 60fps animated coder studio background
        addView(new AnimatedBgView(ctx), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(root, ctx, 16, 18, 16, 28);

        // 1. Header Bar
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout brandCol = new LinearLayout(ctx);
        brandCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView logo = new TextView(ctx);
        logo.setText("ChandanMotion");
        logo.setTextColor(Theme.TEXT);
        logo.setTextSize(22);
        logo.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        titleRow.addView(logo);

        TextView proTag = new TextView(ctx);
        proTag.setText(" STUDIO ");
        proTag.setTextColor(Theme.TEXT_DARK);
        proTag.setTextSize(10);
        proTag.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        proTag.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 6));
        Theme.pad(proTag, ctx, 6, 2, 6, 2);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Theme.dp(ctx, 8);
        titleRow.addView(proTag, tlp);
        brandCol.addView(titleRow);

        TextView devSub = new TextView(ctx);
        devSub.setText("Developed by Chandan Das  •  v2.2 Pro");
        devSub.setTextColor(Theme.CYAN);
        devSub.setTextSize(11);
        devSub.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        brandCol.addView(devSub);

        header.addView(brandCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView bugBtn = new TextView(ctx);
        bugBtn.setText("🐞");
        bugBtn.setTextColor(Theme.ROSE);
        bugBtn.setTextSize(13);
        bugBtn.setBackground(Theme.cardBg(ctx, Theme.CARD_ALT, Theme.BORDER, 18));
        Theme.pad(bugBtn, ctx, 10, 8, 10, 8);
        LinearLayout.LayoutParams bglp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bglp.rightMargin = Theme.dp(ctx, 6);
        AnimHelper.applySpringTouch(bugBtn);
        bugBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onOpenBugConsole(); }
        });
        header.addView(bugBtn, bglp);

        TextView demoBtn = new TextView(ctx);
        demoBtn.setText("▶ গাইড");
        demoBtn.setTextColor(Theme.GOLD);
        demoBtn.setTextSize(12);
        demoBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        demoBtn.setBackground(Theme.cardBg(ctx, Theme.CARD_ALT, Theme.GOLD, 18));
        Theme.pad(demoBtn, ctx, 12, 8, 12, 8);
        AnimHelper.applySpringTouch(demoBtn);
        demoBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onOpenDemoGuide(); }
        });
        header.addView(demoBtn);
        AnimHelper.staggerIn(header, 0);
        root.addView(header);

        // 2. Hero Primary Studio Card ("নতুন ভিডিও বানান")
        LinearLayout hero = new LinearLayout(ctx);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(Theme.gradBtn(ctx, 0xFF1D2742, 0xFF12192C, 18));
        Theme.pad(hero, ctx, 18, 18, 18, 18);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Theme.dp(ctx, 16);

        TextView heroBadge = new TextView(ctx);
        heroBadge.setText("✦ AI + PHOTOS + VOICE ENGINE");
        heroBadge.setTextColor(Theme.GOLD);
        heroBadge.setTextSize(11);
        heroBadge.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        hero.addView(heroBadge);

        TextView heroTitle = new TextView(ctx);
        heroTitle.setText("নতুন মোশন ভিডিও বানান");
        heroTitle.setTextColor(Theme.TEXT);
        heroTitle.setTextSize(21);
        heroTitle.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(heroTitle, ctx, 0, 4, 0, 4);
        hero.addView(heroTitle);

        TextView heroDesc = new TextView(ctx);
        heroDesc.setText("নিজের ছবি দিন → Claude-এ ২ ধাপে JSON → Cartesia ভয়েস অটো সিঙ্ক → Live এডিট ও MP4 এক্সপোর্ট");
        heroDesc.setTextColor(Theme.TEXT_DIM);
        heroDesc.setTextSize(12);
        heroDesc.setTypeface(FontManager.get(ctx, "HindSiliguri-Regular.ttf"));
        hero.addView(heroDesc);

        LinearLayout heroBtns = new LinearLayout(ctx);
        heroBtns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams hblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hblp.topMargin = Theme.dp(ctx, 14);

        TextView startBtn = new TextView(ctx);
        startBtn.setText("⚡ শুরু করুন");
        startBtn.setTextColor(Theme.TEXT_DARK);
        startBtn.setTextSize(14);
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        startBtn.setBackground(Theme.gradBtn(ctx, Theme.GOLD, Theme.GOLD_DARK, 12));
        Theme.pad(startBtn, ctx, 16, 12, 16, 12);
        AnimHelper.applySpringTouch(startBtn);
        AnimHelper.pulseGlow(startBtn);
        startBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onNewVideo(); }
        });
        heroBtns.addView(startBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f));

        TextView jsonBtn = new TextView(ctx);
        jsonBtn.setText("{ } JSON Paste");
        jsonBtn.setTextColor(Theme.CYAN);
        jsonBtn.setTextSize(13);
        jsonBtn.setGravity(Gravity.CENTER);
        jsonBtn.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        jsonBtn.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.CYAN, 12));
        Theme.pad(jsonBtn, ctx, 12, 12, 12, 12);
        LinearLayout.LayoutParams jlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        jlp.leftMargin = Theme.dp(ctx, 10);
        AnimHelper.applySpringTouch(jsonBtn);
        jsonBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { actions.onOpenJsonPaste(); }
        });
        heroBtns.addView(jsonBtn, jlp);

        hero.addView(heroBtns, hblp);
        AnimHelper.staggerIn(hero, 1);
        root.addView(hero, hlp);

        // 3. Studio Quick Mode Cards (2x2 Grid)
        LinearLayout row1 = new LinearLayout(ctx);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r1lp.topMargin = Theme.dp(ctx, 12);

        row1.addView(makeModeCard(ctx, "📜 Script → ভিডিও", "লেখা থেকে Claude\nJSON ও মাল্টি সিন", Theme.GOLD, new OnClickListener() {
            public void onClick(View v) { actions.onOpenScriptMode(); }
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View c2 = makeModeCard(ctx, "🎙️ Voice / SRT", "অডিও বা SRT থেকে\nক্যাপশন মোশন", Theme.CYAN, new OnClickListener() {
            public void onClick(View v) { actions.onOpenSrtVoice(); }
        });
        LinearLayout.LayoutParams c2lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        c2lp.leftMargin = Theme.dp(ctx, 10);
        row1.addView(c2, c2lp);
        AnimHelper.staggerIn(row1, 2);
        root.addView(row1, r1lp);

        LinearLayout row2 = new LinearLayout(ctx);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = Theme.dp(ctx, 10);

        row2.addView(makeModeCard(ctx, "🐍 Python 2D কার্টুন", "কোড + SRT + অডিও\nফ্রেম-বাই-ফ্রেম রেন্ডার", Theme.VIOLET, new OnClickListener() {
            public void onClick(View v) { actions.onOpenPythonCartoon(); }
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View c4 = makeModeCard(ctx, "🌐 HyperFrames", "HTML5 + GSAP স্কিল\nWebView MP4 রেন্ডার", Theme.EMERALD, new OnClickListener() {
            public void onClick(View v) { actions.onOpenHyperFrames(); }
        });
        LinearLayout.LayoutParams c4lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        c4lp.leftMargin = Theme.dp(ctx, 10);
        row2.addView(c4, c4lp);
        AnimHelper.staggerIn(row2, 3);
        root.addView(row2, r2lp);

        LinearLayout row3 = new LinearLayout(ctx);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r3lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r3lp.topMargin = Theme.dp(ctx, 10);

        row3.addView(makeModeCard(ctx, "✨ Sample প্রজেক্ট", "২ডি কার্টুন ও মোশন\n১ ট্যাপে প্রিভিউ", Theme.GOLD, new OnClickListener() {
            public void onClick(View v) { actions.onOpenSampleDemo(); }
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View c6 = makeModeCard(ctx, "🎬 গাইড ভিডিও", "শুরু থেকে শেষ\nঅফলাইন টিউটোরিয়াল", Theme.CYAN, new OnClickListener() {
            public void onClick(View v) { actions.onOpenDemoGuide(); }
        });
        LinearLayout.LayoutParams c6lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        c6lp.leftMargin = Theme.dp(ctx, 10);
        row3.addView(c6, c6lp);
        AnimHelper.staggerIn(row3, 4);
        root.addView(row3, r3lp);

        // 4. Studio Engine Stats Strip
        LinearLayout stats = new LinearLayout(ctx);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 12));
        Theme.pad(stats, ctx, 12, 10, 12, 10);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Theme.dp(ctx, 14);
        String[] st = {"22 Looks", "11 Fonts", "5 BGM", "2D Cartoon", "60fps MP4"};
        for (String s : st) {
            TextView tv = new TextView(ctx);
            tv.setText("• " + s);
            tv.setTextColor(Theme.TEXT_DIM);
            tv.setTextSize(10);
            tv.setGravity(Gravity.CENTER);
            tv.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
            stats.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        AnimHelper.staggerIn(stats, 4);
        root.addView(stats, slp);

        // 5. Saved Projects Section
        TextView secHead = new TextView(ctx);
        secHead.setText("আমার প্রজেক্টসমূহ");
        secHead.setTextColor(Theme.TEXT);
        secHead.setTextSize(16);
        secHead.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        Theme.pad(secHead, ctx, 2, 18, 2, 8);
        AnimHelper.staggerIn(secHead, 5);
        root.addView(secHead);

        projectsBox = new LinearLayout(ctx);
        projectsBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(projectsBox);

        scroll.addView(root);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        refreshProjects();
    }

    private LinearLayout makeModeCard(Context ctx, String title, String desc, int accent, OnClickListener click) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 14));
        Theme.pad(card, ctx, 14, 14, 14, 14);
        AnimHelper.applySpringTouch(card);
        card.setOnClickListener(click);

        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextColor(accent);
        t.setTextSize(14);
        t.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        card.addView(t);

        TextView d = new TextView(ctx);
        d.setText(desc);
        d.setTextColor(Theme.TEXT_DIM);
        d.setTextSize(11);
        d.setTypeface(FontManager.get(ctx, "HindSiliguri-Regular.ttf"));
        Theme.pad(d, ctx, 0, 4, 0, 0);
        card.addView(d);
        return card;
    }

    public void refreshProjects() {
        projectsBox.removeAllViews();
        Context ctx = getContext();
        List<Project> list = ProjectStore.listAll(ctx);
        if (list.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText("এখনো কোনো প্রজেক্ট নেই। উপরে \"শুরু করুন\" চেপে প্রথম ভিডিও বানান!");
            empty.setTextColor(Theme.TEXT_DIM);
            empty.setTextSize(13);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(Theme.cardBg(ctx, Theme.SURFACE, Theme.BORDER, 14));
            Theme.pad(empty, ctx, 16, 22, 16, 22);
            projectsBox.addView(empty);
            return;
        }

        int idx = 0;
        for (final Project p : list) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Theme.cardBg(ctx, Theme.CARD, Theme.BORDER, 14));
            Theme.pad(row, ctx, 14, 12, 12, 12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Theme.dp(ctx, 10);
            AnimHelper.applySpringTouch(row);
            row.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { actions.onOpenProject(p); }
            });

            LinearLayout info = new LinearLayout(ctx);
            info.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(ctx);
            name.setText(p.name == null || p.name.isEmpty() ? "প্রজেক্ট" : p.name);
            name.setTextColor(Theme.TEXT);
            name.setTextSize(15);
            name.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
            info.addView(name);

            String metaStr = String.format(Locale.US, "%s  •  %d সিন  •  %.1fs  •  %s",
                    p.aspect, p.cues.size(), p.endMs() / 1000.0, p.templateId);
            TextView meta = new TextView(ctx);
            meta.setText(metaStr);
            meta.setTextColor(Theme.CYAN);
            meta.setTextSize(11);
            meta.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
            info.addView(meta);
            row.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView del = new TextView(ctx);
            del.setText("🗑");
            del.setTextSize(15);
            del.setTextColor(Theme.ROSE);
            Theme.pad(del, ctx, 10, 6, 10, 6);
            del.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { actions.onDeleteProject(p); }
            });
            row.addView(del);

            AnimHelper.staggerIn(row, 6 + idx++);
            projectsBox.addView(row, lp);
        }
    }
}
