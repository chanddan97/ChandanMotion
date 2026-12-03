package com.chandanmotion.studio.data;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.net.Uri;

import com.chandanmotion.studio.model.Project;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Persists ChandanMotion projects and imported media files locally. */
public class ProjectStore {
    private static File root(Context ctx) {
        File f = new File(ctx.getFilesDir(), "cm_projects");
        if (!f.exists()) f.mkdirs();
        return f;
    }

    public static File projectDir(Context ctx, String id) {
        File f = new File(root(ctx), id);
        if (!f.exists()) f.mkdirs();
        return f;
    }

    public static Project createNew(Context ctx) {
        Project p = new Project();
        p.id = "cm_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 4);
        p.createdMs = System.currentTimeMillis();
        p.updatedMs = p.createdMs;
        return p;
    }

    public static void save(Context ctx, Project p) {
        if (p == null) return;
        if (p.id == null || p.id.isEmpty()) p.id = createNew(ctx).id;
        p.updatedMs = System.currentTimeMillis();
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", p.id);
            obj.put("name", p.name);
            obj.put("createdMs", p.createdMs);
            obj.put("updatedMs", p.updatedMs);
            obj.put("w", p.w);
            obj.put("h", p.h);
            obj.put("fps", p.fps);
            obj.put("aspect", p.aspect);
            obj.put("templateId", p.templateId);
            obj.put("language", p.language);
            obj.put("promptText", p.promptText);
            obj.put("durationPref", p.durationPref);
            obj.put("planFirst", p.planFirst);
            obj.put("subStyle", p.subStyle);
            obj.put("subPos", p.subPos);
            obj.put("subOpacity", p.subOpacity);
            obj.put("fontName", p.fontName);
            obj.put("fontScale", p.fontScale);
            obj.put("accentColor", p.accentColor);
            obj.put("bgColor", p.bgColor);
            obj.put("motion", p.motion);
            obj.put("sfx", p.sfx);
            obj.put("particles", p.particles);
            obj.put("emojis", p.emojis);
            obj.put("voiceLater", p.voiceLater);
            obj.put("voiceMode", p.voiceMode);
            obj.put("showSubtitle", p.showSubtitle);
            obj.put("showLogo", p.showLogo);
            obj.put("logoPath", p.logoPath);
            obj.put("watermark", p.watermark);
            obj.put("audioPath", p.audioPath);
            obj.put("bgmName", p.bgmName);
            obj.put("bgmVolume", p.bgmVolume);
            obj.put("voiceVolume", p.voiceVolume);
            obj.put("audioTrimStartMs", p.audioTrimStartMs);
            obj.put("audioTrimEndMs", p.audioTrimEndMs);
            obj.put("hyperHtml", p.hyperHtml);
            obj.put("pythonCode", p.pythonCode);
            obj.put("fxOverlay", p.fxOverlay);
            obj.put("srtText", p.srtText);
            obj.put("planJson", p.planJson);
            obj.put("motionJson", MotionJson.toJson(p));

            JSONArray med = new JSONArray();
            for (Project.MediaItem m : p.media) {
                JSONObject mo = new JSONObject();
                mo.put("id", m.id);
                mo.put("path", m.path);
                mo.put("width", m.width);
                mo.put("height", m.height);
                med.put(mo);
            }
            obj.put("media", med);

            File f = new File(projectDir(ctx, p.id), "project.json");
            FileOutputStream out = new FileOutputStream(f);
            out.write(obj.toString(2).getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {}
    }

    public static List<Project> listAll(Context ctx) {
        List<Project> out = new ArrayList<>();
        File[] dirs = root(ctx).listFiles();
        if (dirs == null) return out;
        for (File d : dirs) {
            if (!d.isDirectory()) continue;
            File f = new File(d, "project.json");
            if (!f.exists()) continue;
            Project p = loadFile(f);
            if (p != null) out.add(p);
        }
        Collections.sort(out, new Comparator<Project>() {
            public int compare(Project a, Project b) {
                return Long.compare(b.updatedMs, a.updatedMs);
            }
        });
        return out;
    }

    private static Project loadFile(File f) {
        try {
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            JSONObject obj = new JSONObject(bos.toString("UTF-8"));

            Project p = new Project();
            p.id = obj.optString("id", f.getParentFile().getName());
            p.name = obj.optString("name", "প্রজেক্ট");
            p.createdMs = obj.optLong("createdMs", System.currentTimeMillis());
            p.updatedMs = obj.optLong("updatedMs", p.createdMs);
            p.w = obj.optInt("w", 720);
            p.h = obj.optInt("h", 1280);
            p.fps = obj.optInt("fps", 30);
            p.aspect = obj.optString("aspect", "9:16");
            p.templateId = obj.optString("templateId", "auto");
            p.language = obj.optString("language", "বাংলা + English");
            p.promptText = obj.optString("promptText", "");
            p.durationPref = obj.optString("durationPref", "Auto");
            p.planFirst = obj.optBoolean("planFirst", true);
            p.subStyle = obj.optString("subStyle", "wordbox");
            p.subPos = obj.optString("subPos", "bottom");
            p.subOpacity = (float) obj.optDouble("subOpacity", 0.85);
            p.fontName = obj.optString("fontName", "HindSiliguri-Bold.ttf");
            p.fontScale = (float) obj.optDouble("fontScale", 1.0);
            p.accentColor = obj.optInt("accentColor", 0xFFF5B731);
            p.bgColor = obj.optInt("bgColor", 0xFF0B1020);
            p.motion = obj.optBoolean("motion", true);
            p.sfx = obj.optBoolean("sfx", true);
            p.particles = obj.optBoolean("particles", true);
            p.emojis = obj.optBoolean("emojis", true);
            p.voiceLater = obj.optBoolean("voiceLater", true);
            p.voiceMode = obj.optString("voiceMode", "ai");
            p.showSubtitle = obj.optBoolean("showSubtitle", true);
            p.showLogo = obj.optBoolean("showLogo", false);
            p.logoPath = obj.optString("logoPath", "");
            p.watermark = obj.optString("watermark", "ChandanMotion");
            p.audioPath = obj.optString("audioPath", "");
            p.bgmName = obj.optString("bgmName", "none");
            p.bgmVolume = (float) obj.optDouble("bgmVolume", 0.28);
            p.voiceVolume = (float) obj.optDouble("voiceVolume", 1.0);
            p.audioTrimStartMs = obj.optLong("audioTrimStartMs", 0);
            p.audioTrimEndMs = obj.optLong("audioTrimEndMs", 0);
            p.hyperHtml = obj.optString("hyperHtml", "");
            p.pythonCode = obj.optString("pythonCode", "");
            p.fxOverlay = obj.optString("fxOverlay", "none");
            p.srtText = obj.optString("srtText", "");
            p.planJson = obj.optString("planJson", "");

            JSONArray med = obj.optJSONArray("media");
            if (med != null) {
                for (int i = 0; i < med.length(); i++) {
                    JSONObject mo = med.getJSONObject(i);
                    p.media.add(new Project.MediaItem(
                            mo.optString("id"), mo.optString("path"),
                            mo.optInt("width", 1080), mo.optInt("height", 1920)));
                }
            }

            String mj = obj.optString("motionJson", "");
            if (!mj.isEmpty()) MotionJson.applyToProject(p, mj);
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    public static void delete(Context ctx, String id) {
        if (id == null || id.isEmpty()) return;
        deleteRecursive(new File(root(ctx), id));
    }

    private static void deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] ch = f.listFiles();
            if (ch != null) for (File c : ch) deleteRecursive(c);
        }
        f.delete();
    }

    public static Project.MediaItem importImage(Context ctx, Project p, Uri uri, int index) {
        try {
            File mdir = new File(projectDir(ctx, p.id), "media");
            if (!mdir.exists()) mdir.mkdirs();
            String id = "img" + index;
            File out = new File(mdir, id + ".jpg");
            InputStream in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            FileOutputStream fos = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            in.close();
            fos.close();

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(out.getAbsolutePath(), opts);
            int w = opts.outWidth > 0 ? opts.outWidth : 1080;
            int h = opts.outHeight > 0 ? opts.outHeight : 1920;
            return new Project.MediaItem(id, out.getAbsolutePath(), w, h);
        } catch (Exception e) {
            return null;
        }
    }

    public static String importFile(Context ctx, Project p, Uri uri, String targetName) {
        try {
            File dir = projectDir(ctx, p.id);
            File out = new File(dir, targetName);
            InputStream in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) return "";
            FileOutputStream fos = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            in.close();
            fos.close();
            return out.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }
}
