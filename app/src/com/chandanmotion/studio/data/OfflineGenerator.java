package com.chandanmotion.studio.data;

import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Element;
import com.chandanmotion.studio.model.Keyframe;
import com.chandanmotion.studio.model.Project;

/**
 * 100% Offline Auto-Scene Generator (no Claude or internet required).
 * Turns Bangla/English scripts + uploaded photos into multi-scene 2D Cartoon
 * & Motion Graphics videos automatically inside the app.
 */
public class OfflineGenerator {

    private static final String[] TRANSITIONS = {"iris", "zoom", "slide", "blur", "rotate"};
    private static final String[] SFX_LIST = {"whoosh", "pop", "sparkle", "boom", "coin"};
    private static final String[] CARTOONS = {"cartoon_host", "cartoon_coder", "cartoon_teacher", "cartoon_islamic"};
    private static final String[] STICKERS = {"sticker_rocket", "sticker_lightbulb", "sticker_fire", "sticker_trophy", "sticker_heart"};

    public static void generate(Project p, String script, String cartoonStyle) {
        p.cues.clear();
        String clean = (script == null || script.trim().isEmpty())
                ? "স্বাগতম ChandanMotion স্টুডিওতে।\nএখন ফোনেই বানান প্রো ২ডি কার্টুন ও মোশন ভিডিও।\nনিজের ছবি ও ভয়েস দিয়ে অটো সিঙ্ক করুন।\nসবকিছু একদম অফলাইনে ১০৮০পি MP4 এক্সপোর্ট!"
                : script.trim();

        // Split by lines or Bangla Dari (।) / period / question mark
        String[] rawParts = clean.split("[\\n।!?]+");
        long curMs = 0;
        int imgIdx = 0;
        int sceneNum = 0;

        for (String raw : rawParts) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            sceneNum++;
            long durMs = Math.max(2400, Math.min(5500, 1600 + line.length() * 65L));

            Cue c = new Cue();
            c.id = "s" + sceneNum;
            c.name = sceneNum == 1 ? "Hook" : "Scene " + sceneNum;
            c.start = curMs;
            c.end = curMs + durMs;
            curMs = c.end;

            c.text = line;
            c.voiceText = line;
            c.transition = TRANSITIONS[(sceneNum - 1) % TRANSITIONS.length];
            c.sfx = SFX_LIST[(sceneNum - 1) % SFX_LIST.length];
            c.camZoom = (sceneNum % 2 == 1) ? 1.07f : 1.0f;

            // Ambient backdrop circle
            Element bgCircle = new Element("bg_" + c.id, "circle");
            bgCircle.x = 0.5f;
            bgCircle.y = 0.42f;
            bgCircle.w = 0.62f;
            bgCircle.h = 0.36f;
            bgCircle.color = 0x24F5B731;
            c.elements.add(bgCircle);

            // Place uploaded photo mockup or 2D cartoon character
            boolean hasImg = !p.media.isEmpty() && (sceneNum % 2 == 0 || !"none".equals(cartoonStyle) == false);
            if (!p.media.isEmpty() && (sceneNum % 2 == 0 || "none".equals(cartoonStyle))) {
                Project.MediaItem m = p.media.get(imgIdx % p.media.size());
                imgIdx++;
                Element mock = new Element("img_" + c.id, "mockup");
                mock.src = m.id;
                mock.x = 0.5f;
                mock.y = 0.56f;
                mock.w = 0.44f;
                mock.h = 0.46f;
                Keyframe k0 = new Keyframe(); k0.t = 0f; k0.alpha = 0f; k0.scale = 0.82f; k0.y = 0.64f;
                Keyframe k1 = new Keyframe(); k1.t = 0.45f; k1.alpha = 1f; k1.scale = 1.0f; k1.y = 0.56f; k1.ease = "bounce";
                mock.keys.add(k0);
                mock.keys.add(k1);
                c.elements.add(mock);
            } else {
                String charType = (cartoonStyle != null && !cartoonStyle.isEmpty() && !"none".equals(cartoonStyle))
                        ? cartoonStyle
                        : CARTOONS[(sceneNum - 1) % CARTOONS.length];
                Element ch = new Element("char_" + c.id, charType);
                ch.x = 0.5f;
                ch.y = 0.54f;
                ch.w = 0.48f;
                ch.h = 0.32f;
                Keyframe k0 = new Keyframe(); k0.t = 0f; k0.alpha = 0f; k0.scale = 0.7f;
                Keyframe k1 = new Keyframe(); k1.t = 0.35f; k1.alpha = 1f; k1.scale = 1.0f; k1.ease = "bounce";
                ch.keys.add(k0);
                ch.keys.add(k1);
                c.elements.add(ch);

                // Floating sticker accent
                Element st = new Element("st_" + c.id, STICKERS[(sceneNum - 1) % STICKERS.length]);
                st.x = (sceneNum % 2 == 1) ? 0.80f : 0.20f;
                st.y = 0.44f;
                st.w = 0.16f;
                st.h = 0.12f;
                c.elements.add(st);
            }

            // Kinetic headline text
            Element txt = new Element("txt_" + c.id, "text");
            txt.text = line;
            txt.x = 0.5f;
            txt.y = 0.24f;
            txt.size = 0.052f;
            txt.color = 0xFFFFFFFF;
            Keyframe t0 = new Keyframe(); t0.t = 0f; t0.alpha = 0f; t0.y = 0.30f;
            Keyframe t1 = new Keyframe(); t1.t = 0.40f; t1.alpha = 1f; t1.y = 0.24f;
            txt.keys.add(t0);
            txt.keys.add(t1);
            c.elements.add(txt);

            // Studio pill badge on first/last scene
            if (sceneNum == 1) {
                Element pill = new Element("pill_" + c.id, "pillgrow");
                pill.text = p.name == null || p.name.isEmpty() ? "ChandanMotion Studio" : p.name;
                pill.x = 0.5f;
                pill.y = 0.12f;
                pill.w = 0.58f;
                pill.size = 0.025f;
                pill.bgColor = 0xFFF5B731;
                pill.color = 0xFF080B12;
                c.elements.add(pill);
            }

            SrtParser.distributeWords(c);
            p.cues.add(c);
        }

        if (p.bgmName == null || "none".equals(p.bgmName)) {
            p.bgmName = "inspirational_piano.m4a";
        }
        p.rawJson = MotionJson.toJson(p);
    }
}
