package com.chandanmotion.studio;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.chandanmotion.studio.data.MotionJson;
import com.chandanmotion.studio.data.ProjectStore;
import com.chandanmotion.studio.data.Prompts;
import com.chandanmotion.studio.data.SrtParser;
import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Element;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FontManager;
import com.chandanmotion.studio.ui.DemoGuideDialog;
import com.chandanmotion.studio.ui.HomeDashboardView;
import com.chandanmotion.studio.ui.HyperFramesStudioView;
import com.chandanmotion.studio.ui.PythonCartoonStudioView;
import com.chandanmotion.studio.ui.SplashView;
import com.chandanmotion.studio.ui.StudioView;
import com.chandanmotion.studio.ui.Theme;
import com.chandanmotion.studio.ui.WizardView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Main single-activity host orchestrating Splash, Animated Studio Home, Wizard, and Production Studio. */
public class MainActivity extends Activity {

    private static final int REQ_IMAGES = 101;
    private static final int REQ_VOICE = 102;
    private static final int REQ_SRT = 103;
    private static final int REQ_LOGO = 104;

    private FrameLayout root;
    private HomeDashboardView homeView;
    private WizardView wizardView;
    private StudioView studioView;
    private PythonCartoonStudioView pyStudioView;
    private HyperFramesStudioView hfStudioView;
    private Project activeProject;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CrashLog.install(this);

        root = new FrameLayout(this);
        root.setBackgroundColor(Theme.BG);
        setContentView(root);

        requestMediaPermissions();

        SplashView splash = new SplashView(this, new SplashView.OnDone() {
            public void onFinished() {
                showHome();
            }
        });
        root.addView(splash, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void requestMediaPermissions() {
        List<String> perms = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED)
                perms.add(Manifest.permission.READ_MEDIA_IMAGES);
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED)
                perms.add(Manifest.permission.READ_MEDIA_AUDIO);
        } else if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        if (!perms.isEmpty()) {
            requestPermissions(perms.toArray(new String[0]), 200);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Auto-detect Claude Plan / Full JSON / Python Cartoon / HyperFrames HTML when returning to ChandanMotion
        String clip = readClipboard();
        if (wizardView != null && wizardView.getParent() != null) {
            if (clip != null && clip.contains("\"scenes\"")) {
                wizardView.onClipboardDetected(clip);
            }
        } else if (pyStudioView != null && pyStudioView.getParent() != null) {
            if (clip != null && (clip.contains("def scene_") || clip.contains("draw_cartoon") || clip.contains("draw_sky"))) {
                pyStudioView.onClipboardDetected(clip);
            }
        } else if (hfStudioView != null && hfStudioView.getParent() != null) {
            if (clip != null && (clip.contains("data-composition-id") || clip.contains("window.__timelines"))) {
                hfStudioView.onClipboardDetected(clip);
            }
        }
    }

    private void setScreen(View v) {
        if (studioView != null && studioView != v) studioView.stopPlayback();
        if (pyStudioView != null && pyStudioView != v) pyStudioView.stop();
        if (hfStudioView != null && hfStudioView != v) hfStudioView.stop();
        root.removeAllViews();
        root.addView(v, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void showHome() {
        homeView = new HomeDashboardView(this, new HomeDashboardView.Actions() {
            public void onNewVideo() {
                Project p = ProjectStore.createNew(MainActivity.this);
                showWizard(p, false);
            }
            public void onOpenScriptMode() {
                Project p = ProjectStore.createNew(MainActivity.this);
                showWizard(p, true);
            }
            public void onOpenPythonCartoon() {
                Project p = ProjectStore.createNew(MainActivity.this);
                showPythonCartoonStudio(p);
            }
            public void onOpenHyperFrames() {
                Project p = ProjectStore.createNew(MainActivity.this);
                showHyperFramesStudio(p);
            }
            public void onOpenBugConsole() {
                openBugConsoleDialog();
            }
            public void onOpenJsonPaste() {
                openDirectJsonDialog();
            }
            public void onOpenSrtVoice() {
                Project p = ProjectStore.createNew(MainActivity.this);
                activeProject = p;
                pickFile(REQ_SRT, "*/*");
            }
            public void onOpenDemoGuide() {
                DemoGuideDialog.show(MainActivity.this);
            }
            public void onOpenSampleDemo() {
                Project p = ProjectStore.createNew(MainActivity.this);
                MotionJson.applyToProject(p, MotionJson.SAMPLE_DEMO_JSON);
                ProjectStore.save(MainActivity.this, p);
                showStudio(p);
            }
            public void onOpenProject(Project p) {
                showStudio(p);
            }
            public void onDeleteProject(final Project p) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("প্রজেক্ট ডিলিট করবেন?")
                        .setMessage(p.name)
                        .setPositiveButton("ডিলিট", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                ProjectStore.delete(MainActivity.this, p.id);
                                homeView.refreshProjects();
                            }
                        })
                        .setNegativeButton("না", null)
                        .show();
            }
        });
        setScreen(homeView);
    }

    private void showPythonCartoonStudio(Project p) {
        this.activeProject = p;
        pyStudioView = new PythonCartoonStudioView(this, p, new PythonCartoonStudioView.Actions() {
            public void onBack() { showHome(); }
            public void onPickAudio() { pickFile(REQ_VOICE, "audio/*"); }
            public void onPickSrt() { pickFile(REQ_SRT, "*/*"); }
            public void onCopyAndOpenClaude(String prompt, String toast) {
                copyText(prompt);
                Toast.makeText(MainActivity.this, toast, Toast.LENGTH_LONG).show();
                openClaude();
            }
            public void onOpenInStudio(Project ready) {
                showStudio(ready);
            }
        });
        setScreen(pyStudioView);
    }

    private void showHyperFramesStudio(Project p) {
        this.activeProject = p;
        hfStudioView = new HyperFramesStudioView(this, p, new HyperFramesStudioView.Actions() {
            public void onBack() { showHome(); }
            public void onCopyAndOpenClaude(String prompt, String toast) {
                copyText(prompt);
                Toast.makeText(MainActivity.this, toast, Toast.LENGTH_LONG).show();
                openClaude();
            }
        });
        setScreen(hfStudioView);
    }

    private void openBugConsoleDialog() {
        StringBuilder sb = new StringBuilder();
        sb.append("ChandanMotion v2.2 Pro Diagnostics\n");
        sb.append("Device SDK: ").append(Build.VERSION.SDK_INT).append("\n\n");
        java.io.File cf = new java.io.File(getFilesDir(), "crash.txt");
        if (cf.exists()) {
            sb.append("--- সর্বশেষ Crash Log ---\n");
            sb.append(readUriText(Uri.fromFile(cf)));
        } else {
            sb.append("✓ কোনো Crash লগ নেই — অ্যাপ একদম সুস্থভাবে চলছে!\n");
        }
        final String report = sb.toString();
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        android.widget.TextView tv = new android.widget.TextView(this);
        tv.setText(report);
        tv.setTextColor(Theme.TEXT);
        tv.setTextSize(11);
        tv.setTypeface(FontManager.get(this, "JetBrainsMono-Regular.ttf"));
        Theme.pad(tv, this, 14, 12, 14, 12);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("🐞 Bug / Crash Console")
                .setView(sv)
                .setPositiveButton("Copy Log", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        copyText(report);
                        Toast.makeText(MainActivity.this, "লগ কপি হয়েছে", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("বন্ধ", null)
                .show();
    }

    private void showWizard(Project p, boolean scriptMode) {
        this.activeProject = p;
        wizardView = new WizardView(this, p, new WizardView.Actions() {
            public void onBack() {
                showHome();
            }
            public void onPickImages() {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                startActivityForResult(i, REQ_IMAGES);
            }
            public void onPickSrt() {
                pickFile(REQ_SRT, "*/*");
            }
            public void onCopyAndOpenClaude(String promptText, String toastMsg) {
                copyText(promptText);
                Toast.makeText(MainActivity.this, toastMsg, Toast.LENGTH_LONG).show();
                openClaude();
            }
            public void onProjectReady(Project ready) {
                showStudio(ready);
            }
        });
        wizardView.setScriptMode(scriptMode);
        setScreen(wizardView);
    }

    private void showStudio(Project p) {
        this.activeProject = p;
        studioView = new StudioView(this, p, new StudioView.Actions() {
            public void onBack() {
                ProjectStore.save(MainActivity.this, activeProject);
                showHome();
            }
            public void onPickVoice() {
                pickFile(REQ_VOICE, "audio/*");
            }
            public void onPickLogo() {
                pickFile(REQ_LOGO, "image/*");
            }
            public void onCopyAndOpenCartesia(String script) {
                if (script == null || script.trim().isEmpty()) {
                    Toast.makeText(MainActivity.this, "কোনো ভয়েস স্ক্রিপ্ট পাওয়া যায়নি", Toast.LENGTH_SHORT).show();
                    return;
                }
                copyText(script);
                Toast.makeText(MainActivity.this, "ভয়েস স্ক্রিপ্ট কপি হয়েছে! Cartesia-তে Paste করুন", Toast.LENGTH_LONG).show();
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.cartesia.ai/text-to-speech")));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "ব্রাউজারে play.cartesia.ai খুলুন", Toast.LENGTH_SHORT).show();
                }
            }
            public void onCopyText(String text, String toast) {
                copyText(text);
                Toast.makeText(MainActivity.this, toast, Toast.LENGTH_SHORT).show();
            }
        });
        setScreen(studioView);
    }

    private void openDirectJsonDialog() {
        final EditText ed = new EditText(this);
        ed.setHint("Claude থেকে কপি করা Motion JSON এখানে Paste করুন...");
        ed.setHintTextColor(Theme.TEXT_DIM);
        ed.setTextColor(Theme.CYAN);
        ed.setBackgroundColor(0xFF0A0E17);
        ed.setTextSize(11);
        ed.setMinLines(8);
        ed.setTypeface(FontManager.get(this, "JetBrainsMono-Regular.ttf"));
        Theme.pad(ed, this, 12, 12, 12, 12);

        String clip = readClipboard();
        if (clip != null && clip.contains("\"scenes\"")) {
            ed.setText(MotionJson.extractJsonObject(clip));
        }

        new AlertDialog.Builder(this)
                .setTitle("{ } JSON / Code Studio")
                .setView(ed)
                .setPositiveButton("ভিডিও তৈরি করুন", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Project p = ProjectStore.createNew(MainActivity.this);
                        String err = MotionJson.applyToProject(p, ed.getText().toString());
                        if (err != null) {
                            Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show();
                        } else {
                            ProjectStore.save(MainActivity.this, p);
                            showStudio(p);
                        }
                    }
                })
                .setNeutralButton("📋 Paste", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String c = readClipboard();
                        if (c == null || c.trim().isEmpty()) {
                            Toast.makeText(MainActivity.this, "ক্লিপবোর্ড খালি", Toast.LENGTH_SHORT).show();
                        } else {
                            Project p = ProjectStore.createNew(MainActivity.this);
                            String err = MotionJson.applyToProject(p, c);
                            if (err != null) Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show();
                            else { ProjectStore.save(MainActivity.this, p); showStudio(p); }
                        }
                    }
                })
                .setNegativeButton("বাতিল", null)
                .show();
    }

    private void pickFile(int req, String mime) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        startActivityForResult(i, req);
    }

    private void openClaude() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage("com.anthropic.claude");
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
                return;
            }
        } catch (Exception ignored) {}
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://claude.ai/new")));
        } catch (Exception e) {
            Toast.makeText(this, "Claude অ্যাপ বা claude.ai খুলুন", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyText(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("ChandanMotion", s));
    }

    private String readClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                return cs == null ? "" : cs.toString();
            }
        } catch (Exception ignored) {}
        return "";
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || activeProject == null) return;

        if (req == REQ_IMAGES) {
            ClipData cd = data.getClipData();
            if (cd != null) {
                for (int i = 0; i < cd.getItemCount(); i++) {
                    importOneImage(cd.getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                importOneImage(data.getData());
            }
            if (wizardView != null) wizardView.refreshMediaGrid();
        } else if (req == REQ_VOICE && data.getData() != null) {
            String path = ProjectStore.importFile(this, activeProject, data.getData(), "voice_audio");
            if (!path.isEmpty()) {
                if (pyStudioView != null && pyStudioView.getParent() != null) pyStudioView.onAudioPicked(path);
                else if (studioView != null) studioView.onVoicePicked(path);
            }
        } else if (req == REQ_LOGO && data.getData() != null) {
            String path = ProjectStore.importFile(this, activeProject, data.getData(), "logo.png");
            if (!path.isEmpty() && studioView != null) studioView.onLogoPicked(path);
        } else if (req == REQ_SRT && data.getData() != null) {
            String srt = readUriText(data.getData());
            if (pyStudioView != null && pyStudioView.getParent() != null) {
                pyStudioView.onSrtLoaded(srt);
                return;
            }
            List<Cue> parsed = SrtParser.parse(srt);
            if (parsed.isEmpty()) {
                Toast.makeText(this, "SRT ফাইলে কোনো সাবটাইটেল পাওয়া যায়নি", Toast.LENGTH_SHORT).show();
                return;
            }
            activeProject.srtText = srt;
            activeProject.cues.clear();
            for (Cue c : parsed) {
                Element te = new Element("t_" + c.id, "text");
                te.text = c.text;
                te.x = 0.5f; te.y = 0.45f; te.size = 0.058f;
                c.elements.add(te);
                activeProject.cues.add(c);
            }
            activeProject.name = "SRT Motion";
            ProjectStore.save(this, activeProject);
            showStudio(activeProject);
        }
    }

    private void importOneImage(Uri uri) {
        if (uri == null) return;
        int nextIdx = activeProject.media.size() + 1;
        Project.MediaItem item = ProjectStore.importImage(this, activeProject, uri, nextIdx);
        if (item != null) activeProject.media.add(item);
    }

    private String readUriText(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return "";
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

    @Override
    public void onBackPressed() {
        if (studioView != null && studioView.getParent() != null) {
            ProjectStore.save(this, activeProject);
            showHome();
        } else if (pyStudioView != null && pyStudioView.getParent() != null) {
            pyStudioView.stop();
            showHome();
        } else if (hfStudioView != null && hfStudioView.getParent() != null) {
            hfStudioView.stop();
            showHome();
        } else if (wizardView != null && wizardView.getParent() != null) {
            showHome();
        } else {
            super.onBackPressed();
        }
    }
}
