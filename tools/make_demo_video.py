#!/usr/bin/env python3
"""Generate built-in start-to-finish ChandanMotion Demo Guide video (app/res/raw/demo_guide.mp4)."""
import os
import subprocess

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_MP4 = os.path.join(ROOT, "app", "res", "raw", "demo_guide.mp4")
FONTS_DIR = os.path.join(ROOT, "app", "assets", "fonts")
TMP_ASS = "/data/user/0/ai.antigem/files/usr/tmp/cm_demo.ass"
TMP_BGM = "/data/user/0/ai.antigem/files/usr/tmp/cm_demo_bgm.wav"

STEPS = [
    (0.0, 4.5, "INTRO", "ChandanMotion Studio", "ছবি ও ভয়েস দিয়ে প্রো মোশন ভিডিও", "Developed by Chandan Das", "✦  100% Offline Render  •  Free Claude Workflow"),
    (4.5, 9.5, "ধাপ ১ • ছবি দিন", "নতুন ভিডিও বানান চাপুন", "ছবি ট্যাবে গিয়ে গ্যালারি থেকে ছবি সিলেক্ট করুন", "[img1]   [img2]   [img3]   [img4]   [img5]", "প্রতিটি ছবির অটো আইডি তৈরি হবে"),
    (9.5, 14.5, "ধাপ ২ • সেটআপ ও প্রম্পট", "সাইজ, Look ও ভাষা সিলেক্ট", "9:16 Reels / 16:9 YouTube + ২২টি থিম + বাংলা ফন্ট", "\"আমার ছবিগুলো দিয়ে প্রোমো ভিডিও বানাও...\"", "আগে Scene Plan অপশন টিক রাখুন"),
    (14.5, 19.5, "ধাপ ৩ • সাবটাইটেল ও ভয়েস সুইচ", "সাবটাইটেল ও ভয়েস চালু", "Word Box / Karaoke / Pop Word স্টাইল বেছে নিন", "[ ON ]  পরে নিজের voice দেব", "চালু থাকলে Claude প্রতি সিনের কথা লিখে দেবে"),
    (19.5, 24.5, "ধাপ ৪ • Claude Scene Plan", "Copy করুন → Claude খুলুন", "বাটনে চাপলেই প্রম্পট কপি হয়ে Claude অ্যাপ খুলবে", "{ \"bm\": \"plan\", \"scenes\": [ ... ] }", "Claude আগে ছোট একটা Scene Plan দেবে"),
    (24.5, 29.5, "ধাপ ৫ • অটো ক্লিপবোর্ড ডিটেক্ট", "অ্যাপে ফিরে আসুন", "অ্যাপ নিজে থেকেই কপি করা প্ল্যান ধরে নেবে!", "[ ✓ ঠিক আছে — JSON বানাতে বলুন ]", "বাংলায় প্ল্যান চেক করে JSON বাটন চাপুন"),
    (29.5, 34.5, "ধাপ ৬ • ছবিসহ Full JSON", "Claude-এ + চেপে ছবি Attach করুন", "দ্বিতীয়বার Claude-এ পেস্টের সাথে ছবিগুলো যুক্ত করুন", "{ \"scenes\": [ { \"el\": [...], \"keys\": [...] } ] }", "Full JSON কপি করে অ্যাপে ফিরলেই ভিডিও রেডি!"),
    (34.5, 39.5, "ধাপ ৭ • ভয়েস ও অটো সিঙ্ক", "Cartesia ভয়েস + মিলিয়ে দিন", "Cartesia Copy চেপে play.cartesia.ai থেকে ভয়েস আনুন", "[ Voice দিন ]  →  [ ⚡ মিলিয়ে দিন ]", "অ্যাপ অডিও শুনে প্রতিটি সিন অটো ম্যাচ করবে"),
    (39.5, 44.5, "ধাপ ৮ • লাইভ এডিট ও এক্সপোর্ট", "ট্যাপ করে এডিট ও MP4 এক্সপোর্ট", "Edit চালু করে ছবি, লেখা, কালার ও { } JSON বদলান", "[ Edit চালু ]   •   [ 720p / 1080p Export ]", "সরাসরি ফোনের Movies/ChandanMotion-এ সেভ হবে"),
    (44.5, 48.0, "READY", "ChandanMotion", "প্রফেশনাল ক্রিয়েটর ও কোডার স্টুডিও", "Developed by Chandan Das", "এখনই আপনার প্রথম প্রজেক্ট শুরু করুন!"),
]

def fmt_t(s):
    h = int(s // 3600)
    m = int((s % 3600) // 60)
    sec = s % 60
    return f"{h}:{m:02d}:{sec:05.2f}"

def build_ass():
    lines = [
        "[Script Info]",
        "Title: ChandanMotion Guide",
        "ScriptType: v4.00+",
        "PlayResX: 720",
        "PlayResY: 1280",
        "",
        "[V4+ Styles]",
        "Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding",
        "Style: Badge,Hind Siliguri,28,&H00121622,&H000000FF,&H0031B7F5,&H0031B7F5,-1,0,0,0,100,100,0,0,3,10,0,8,40,40,120,1",
        "Style: Head,Hind Siliguri,46,&H00FFFFFF,&H000000FF,&H00101420,&H80000000,-1,0,0,0,100,100,0,0,1,2,0,8,40,40,210,1",
        "Style: Sub,Hind Siliguri,30,&H00EEE0B8,&H000000FF,&H00101420,&H80000000,0,0,0,0,100,100,0,0,1,1,0,8,40,40,285,1",
        "Style: Card,Hind Siliguri,30,&H00EED322,&H000000FF,&H00121828,&H80000000,-1,0,0,0,100,100,0,0,1,2,0,5,55,55,0,1",
        "Style: Foot,Hind Siliguri,26,&H0098A6C0,&H000000FF,&H00080B12,&H80000000,0,0,0,0,100,100,0,0,1,1,0,2,40,40,150,1",
        "Style: Brand,Hind Siliguri,24,&H0031B7F5,&H000000FF,&H00080B12,&H80000000,-1,0,0,0,100,100,0,0,1,1,0,2,40,40,70,1",
        "Style: Vec,Arial,20,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1",
        "",
        "[Events]",
        "Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text",
    ]

    total = STEPS[-1][1]
    # Ambient coder grid & studio card frame
    grid_cmds = []
    for x in range(0, 721, 72):
        grid_cmds.append(f"m {x} 0 l {x} 1280")
    for y in range(0, 1281, 72):
        grid_cmds.append(f"m 0 {y} l 720 {y}")
    lines.append(f"Dialogue: 0,0:00:00.00,{fmt_t(total)},Vec,,0,0,0,,{{\\p1\\an7\\pos(0,0)\\1c&H20283A&\\1a&HD8&\\bord0\\shad0}}" + " ".join(grid_cmds) + "{\\p0}")

    # Studio preview frame box in the center
    lines.append(f"Dialogue: 1,0:00:00.00,{fmt_t(total)},Vec,,0,0,0,,{{\\p1\\an7\\pos(60,410)\\1c&H1D1510&\\3c&H31B7F5&\\bord2\\shad0}}m 24 0 l 576 0 b 590 0 600 10 600 24 l 600 476 b 600 490 590 500 576 500 l 24 500 b 10 500 0 490 0 476 l 0 24 b 0 10 10 0 24 0{{\\p0}}")
    # Studio header dots inside mockup box
    lines.append(f"Dialogue: 2,0:00:00.00,{fmt_t(total)},Vec,,0,0,0,,{{\\p1\\an7\\pos(92,438)\\1c&H5555FF&\\bord0}}m 0 8 b 0 3 3 0 8 0 b 13 0 16 3 16 8 b 16 13 13 16 8 16 b 3 16 0 13 0 8{{\\p0}}")
    lines.append(f"Dialogue: 2,0:00:00.00,{fmt_t(total)},Vec,,0,0,0,,{{\\p1\\an7\\pos(120,438)\\1c&H31B7F5&\\bord0}}m 0 8 b 0 3 3 0 8 0 b 13 0 16 3 16 8 b 16 13 13 16 8 16 b 3 16 0 13 0 8{{\\p0}}")
    lines.append(f"Dialogue: 2,0:00:00.00,{fmt_t(total)},Vec,,0,0,0,,{{\\p1\\an7\\pos(148,438)\\1c&H81B910&\\bord0}}m 0 8 b 0 3 3 0 8 0 b 13 0 16 3 16 8 b 16 13 13 16 8 16 b 3 16 0 13 0 8{{\\p0}}")

    # Persistent footer brand
    lines.append(f"Dialogue: 3,0:00:00.00,{fmt_t(total)},Brand,,0,0,0,,ChandanMotion Studio  •  Developed by Chandan Das")

    for idx, (st, en, badge, head, sub, card, foot) in enumerate(STEPS):
        s_t = fmt_t(st)
        e_t = fmt_t(en)
        # Progress bar width across top
        pct = int((idx + 1) / len(STEPS) * 600)
        lines.append(f"Dialogue: 2,{s_t},{e_t},Vec,,0,0,0,,{{\\p1\\an7\\pos(60,64)\\1c&H2A2018&\\bord0}}m 0 0 l 600 0 l 600 8 l 0 8{{\\p0}}")
        lines.append(f"Dialogue: 3,{s_t},{e_t},Vec,,0,0,0,,{{\\p1\\an7\\pos(60,64)\\1c&H31B7F5&\\bord0}}m 0 0 l {pct} 0 l {pct} 8 l 0 8{{\\p0}}")

        lines.append(f"Dialogue: 4,{s_t},{e_t},Badge,,0,0,0,,{{\\fad(250,200)}}  {badge}  ")
        lines.append(f"Dialogue: 4,{s_t},{e_t},Head,,0,0,0,,{{\\fad(280,200)\\move(360,235,360,210,0,350)}}{head}")
        lines.append(f"Dialogue: 4,{s_t},{e_t},Sub,,0,0,0,,{{\\fad(320,200)}}{sub}")
        lines.append(f"Dialogue: 4,{s_t},{e_t},Card,,0,0,0,,{{\\fad(300,200)\\pos(360,670)}}{card}")
        lines.append(f"Dialogue: 4,{s_t},{e_t},Foot,,0,0,0,,{{\\fad(280,200)}}{foot}")

    with open(TMP_ASS, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))

def main():
    os.makedirs(os.path.dirname(OUT_MP4), exist_ok=True)
    build_ass()
    dur = STEPS[-1][1]
    # Gentle ambient chord pad via ffmpeg aevalsrc
    bgm_expr = (
        "0.07*sin(2*PI*220*t)+0.05*sin(2*PI*277.18*t)+0.05*sin(2*PI*329.63*t)"
        "+0.04*sin(2*PI*440*t)*(0.5+0.5*sin(2*PI*0.35*t))"
    )
    subprocess.run([
        "ffmpeg", "-y", "-f", "lavfi", "-i", f"aevalsrc={bgm_expr}:s=44100:d={dur}",
        "-af", f"afade=t=in:st=0:d=1.2,afade=t=out:st={dur-1.5}:d=1.5",
        TMP_BGM
    ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)

    subprocess.run([
        "ffmpeg", "-y",
        "-f", "lavfi", "-i", f"color=c=#080B12:s=720x1280:r=30:d={dur}",
        "-i", TMP_BGM,
        "-vf", f"ass={TMP_ASS}:fontsdir={FONTS_DIR}",
        "-c:v", "libx264", "-preset", "veryfast", "-crf", "24", "-pix_fmt", "yuv420p",
        "-c:a", "aac", "-b:a", "96k", "-shortest",
        OUT_MP4
    ], check=True)
    print("Demo guide video ready:", OUT_MP4, os.path.getsize(OUT_MP4))

if __name__ == "__main__":
    main()
