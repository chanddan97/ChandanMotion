package com.chandanmotion.studio.data;

import com.chandanmotion.studio.model.Project;

import java.util.Locale;

/**
 * Generates Two-Step Claude Master Prompts, Cartesia TTS scripts,
 * and classic SRT->JSON prompts for ChandanMotion.
 */
public class Prompts {

    public static String buildPlanPrompt(Project p) {
        StringBuilder sb = new StringBuilder();
        sb.append("তুমি একজন প্রফেশনাল মোশন-গ্রাফিক্স ভিডিও ডিরেক্টর (ChandanMotion Studio)।\n");
        sb.append("নিচের তথ্য অনুযায়ী ভিডিওর জন্য ধাপ ১-এ একটি সংক্ষিপ্ত Scene Plan JSON বানাও।\n\n");
        sb.append("প্রজেক্টের তথ্য:\n");
        sb.append("- সাইজ (Aspect): ").append(p.aspect).append(" (").append(p.w).append("x").append(p.h).append(")\n");
        sb.append("- থিম / Look: ").append(p.templateId).append("\n");
        sb.append("- ভাষা: ").append(p.language).append("\n");
        sb.append("- দৈর্ঘ্য: ").append(p.durationPref).append("\n");
        sb.append("- সাবটাইটেল স্টাইল: ").append(p.subStyle).append("\n");
        sb.append("- পরে ভয়েস দেওয়া হবে (voiceLater): ").append(p.voiceLater ? "true (প্রতি সিনের জন্য সুন্দর voiceText/show লিখো)" : "false").append("\n");

        if (!p.media.isEmpty()) {
            sb.append("\nইউজারের দেওয়া ছবিসমূহ:\n");
            for (Project.MediaItem m : p.media) {
                sb.append("  • ").append(m.id).append(" (")
                  .append(m.width).append("x").append(m.height).append(", ")
                  .append(m.height >= m.width ? "portrait" : "landscape").append(")\n");
            }
        }

        sb.append("\nইউজারের বিবরণ / স্ক্রিপ্ট:\n");
        sb.append(p.promptText == null || p.promptText.trim().isEmpty()
                ? "একটি আকর্ষণীয় বাংলা মোশন গ্রাফিক্স প্রোমো ভিডিও বানাও।"
                : p.promptText.trim()).append("\n\n");

        sb.append("নিয়ম:\n");
        sb.append("1) এখনই পুরো ভিডিওর JSON দেবে না! শুধু Scene Plan দাও যেন ইউজার অ্যাপে চেক করতে পারে।\n");
        sb.append("2) প্রতিটি সিনের জন্য id, dur (সেকেন্ড), name, show (কী দেখাবে), এবং voice (ন্যারেশন কথা) দাও।\n");
        sb.append("3) শুধু বৈধ JSON ব্লক দাও, এই ফরম্যাটে:\n\n");
        sb.append("{\n");
        sb.append("  \"bm\": \"plan\",\n");
        sb.append("  \"title\": \"ভিডিওর নাম\",\n");
        sb.append("  \"size\": \"").append(p.aspect).append("\",\n");
        sb.append("  \"look\": \"").append(p.templateId.equals("auto") ? "spark-dark" : p.templateId).append("\",\n");
        sb.append("  \"scenes\": [\n");
        sb.append("    {\"id\": \"s1\", \"name\": \"Hook\", \"dur\": 3.5, \"show\": \"মূল আকর্ষণীয় শিরোনাম + ব্যাকগ্রাউন্ড অ্যানিমেশন\", \"voice\": \"প্রথম সিনের ভয়েস লাইন\"},\n");
        sb.append("    {\"id\": \"s2\", \"name\": \"Reveal\", \"dur\": 4.0, \"show\": \"img1 মোবাইল মকআপে ভেসে উঠবে\", \"voice\": \"দ্বিতীয় সিনের ভয়েস লাইন\"}\n");
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    public static String buildFullJsonPrompt(Project p) {
        StringBuilder sb = new StringBuilder();
        sb.append("চমৎকার! Scene Plan অনুমোদিত হয়েছে। এবার ChandanMotion অ্যাপের জন্য পুরো ভিডিওর Full Motion JSON তৈরি করো।\n\n");

        if (!p.media.isEmpty()) {
            sb.append("নিচের ছবির আইডিগুলো ব্যবহার করো (আমি ছবিগুলো + চেপে attach করে দিচ্ছি, প্রতিটি ছবি দেখে সঠিক সিনে বসাও):\n");
            for (Project.MediaItem m : p.media) {
                sb.append("- ").append(m.id).append(" — picture, ")
                  .append(m.width).append("x").append(m.height).append(" (")
                  .append(m.height >= m.width ? "portrait" : "landscape").append(")\n");
            }
            sb.append("প্রতিটি ছবি অন্তত একবার ব্যবহার করো, নতুন কোনো ছবির আইডি বানিও না।\n\n");
        }

        if (p.planJson != null && !p.planJson.trim().isEmpty()) {
            sb.append("অনুমোদিত Scene Plan:\n").append(p.planJson.trim()).append("\n\n");
        }

        sb.append("Strict JSON নিয়মাবলী:\n");
        sb.append("1) শুধু বৈধ JSON দাও (```json ব্লকের ভেতরে বা সরাসরি)। কোনো অতিরিক্ত কথা লিখবে না।\n");
        sb.append("2) প্রতি সিনের সময় dur সেকেন্ডে দাও। x, y, w, h হবে 0.0 থেকে 1.0 (ক্যানভাসের অনুপাত)।\n");
        sb.append("3) এলিমেন্ট type হতে পারে: text, mockup, image, pillgrow, circle, rect, line, cursor, mosque, crescent, star, codeblock\n");
        sb.append("4) প্রতি এলিমেন্টে keys[] দিতে পারো অ্যানিমেশনের জন্য: [{\"t\":0.0,\"alpha\":0,\"y\":0.6},{\"t\":0.4,\"alpha\":1,\"y\":0.5,\"ease\":\"out\"}]\n");
        sb.append("5) প্রতিটি সিনে voiceText অবশ্যই দাও (").append(p.language).append(" ভাষায়)।\n\n");

        sb.append("আউটপুট ফরম্যাট:\n");
        sb.append("{\n");
        sb.append("  \"bm\": \"free\",\n");
        sb.append("  \"spec\": 4,\n");
        sb.append("  \"title\": \"ভিডিও টাইটেল\",\n");
        sb.append("  \"size\": \"").append(p.aspect).append("\",\n");
        sb.append("  \"look\": \"").append(p.templateId).append("\",\n");
        sb.append("  \"fps\": 30,\n");
        sb.append("  \"voiceLater\": ").append(p.voiceLater).append(",\n");
        sb.append("  \"scenes\": [\n");
        sb.append("    {\n");
        sb.append("      \"id\": \"s1\", \"name\": \"Hook\", \"dur\": 3.5,\n");
        sb.append("      \"enter\": \"iris\", \"sfx\": \"whoosh\",\n");
        sb.append("      \"cam\": {\"zoom\": [1.0, 1.06]},\n");
        sb.append("      \"voiceText\": \"এই সিনের ভয়েস কথা এখানে থাকবে\",\n");
        sb.append("      \"el\": [\n");
        sb.append("        {\"id\": \"bg1\", \"type\": \"circle\", \"x\": 0.5, \"y\": 0.45, \"w\": 0.45, \"color\": \"#22F5B731\"},\n");
        sb.append("        {\"id\": \"t1\", \"type\": \"text\", \"text\": \"আকর্ষণীয় শিরোনাম\", \"x\": 0.5, \"y\": 0.35, \"size\": 0.065, \"color\": \"#FFFFFF\", \"keys\": [{\"t\":0,\"alpha\":0,\"y\":0.42},{\"t\":0.4,\"alpha\":1,\"y\":0.35}]},\n");
        sb.append("        {\"id\": \"ph1\", \"type\": \"mockup\", \"src\": \"img1\", \"x\": 0.5, \"y\": 0.65, \"w\": 0.42, \"h\": 0.48, \"keys\": [{\"t\":0.15,\"alpha\":0,\"scale\":0.85},{\"t\":0.6,\"alpha\":1,\"scale\":1.0}]}\n");
        sb.append("      ]\n");
        sb.append("    }\n");
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    public static String buildCartesiaScript(Project p) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < p.cues.size(); i++) {
            com.chandanmotion.studio.model.Cue c = p.cues.get(i);
            String v = (c.voiceText != null && !c.voiceText.trim().isEmpty()) ? c.voiceText.trim() : c.text.trim();
            if (!v.isEmpty()) {
                if (sb.length() > 0) sb.append("\n\n");
                sb.append(v);
            }
        }
        return sb.toString();
    }

    public static String buildScriptPrompt(Project p, String scriptText) {
        return "তুমি একজন প্রফেশনাল বাংলা মোশন-গ্রাফিক্স ডিরেক্টর (ChandanMotion Studio)।\n"
                + "নিচের স্ক্রিপ্ট/গল্প থেকে সরাসরি পূর্ণাঙ্গ Motion JSON তৈরি করো (এক ধাপেই সিনসহ)।\n\n"
                + "সেটিংস:\n"
                + "- সাইজ: " + p.aspect + " (" + p.w + "x" + p.h + ")\n"
                + "- Look/থিম: " + p.templateId + "\n"
                + "- ভাষা: " + p.language + "\n"
                + "- সাবটাইটেল: " + p.subStyle + "\n\n"
                + "নিয়ম:\n"
                + "1) স্ক্রিপ্টকে সুন্দর ছোট ছোট দৃশ্যে (scenes) ভাগ করো (প্রতি সিন ২.৫–৪.৫ সেকেন্ড)।\n"
                + "2) প্রতি সিনে voiceText (ভয়েস লাইন), enter (iris/zoom/slide/blur), sfx (whoosh/pop/sparkle/boom), এবং el[] (text, pillgrow, circle, star, codeblock ইত্যাদি) দাও।\n"
                + "3) শুধু বৈধ JSON দাও, কোনো বাড়তি ব্যাখ্যা নয়।\n\n"
                + "স্ক্রিপ্ট:\n" + (scriptText == null ? "" : scriptText.trim());
    }

    public static String buildSrtPrompt(String srt) {
        return "তুমি একজন প্রফেশনাল মোশন-গ্রাফিক্স ক্যাপশন ডিরেক্টর। নিচের SRT থেকে ChandanMotion অ্যাপের জন্য একটি Motion JSON বানাও।\n\n"
                + "নিয়ম:\n"
                + "1) প্রতিটি SRT লাইন = একটি scene। ২-৭ শব্দের ছোট scene-এ ভাঙো।\n"
                + "2) সময় সেকেন্ডে (দশমিক), অডিওর সাথে মিলবে।\n"
                + "3) শুধু বৈধ JSON দাও, কোনো ব্যাখ্যা নয়।\n\n"
                + "ফরম্যাট:\n"
                + "{\"version\":1,\"template\":\"hormozi\",\"scenes\":[{\"start\":0.0,\"end\":2.5,\"text\":\"বাংলা মোশন\",\"transition\":\"zoom\",\"emphasis\":\"bounce\",\"emoji\":\"🔥\",\"sfx\":\"whoosh\",\"words\":[{\"t\":\"বাংলা\",\"s\":0.0,\"e\":1.2},{\"t\":\"মোশন\",\"s\":1.2,\"e\":2.5}]}]}\n\n"
                + "SRT:\n" + (srt == null ? "" : srt);
    }
}
