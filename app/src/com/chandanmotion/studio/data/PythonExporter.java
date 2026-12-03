package com.chandanmotion.studio.data;

import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Element;
import com.chandanmotion.studio.model.Project;

import java.util.Locale;

/**
 * Generates deterministic frame-by-frame code representations of the Project:
 * 1) HyperFrames-style HTML5/CSS/JS Composition (seekable via window.__seekTo(t))
 * 2) Python PIL + FFmpeg Frame-by-Frame 2D Cartoon & Motion Render Script
 */
public class PythonExporter {

    public static String toHyperFramesHtml(Project p) {
        StringBuilder sb = new StringBuilder();
        double totalSec = p.endMs() / 1000.0;
        sb.append("<!doctype html>\n<html lang=\"bn\">\n<head>\n<meta charset=\"utf-8\">\n");
        sb.append("<style>\n");
        sb.append("  * { box-sizing: border-box; margin: 0; padding: 0; }\n");
        sb.append("  body { background: #080B12; color: #F8FAFC; font-family: sans-serif; overflow: hidden; width: 100vw; height: 100vh; }\n");
        sb.append("  .scene { position: absolute; inset: 0; display: none; align-items: center; justify-content: center; flex-direction: column; }\n");
        sb.append("  .el { position: absolute; transform: translate(-50%, -50%); text-align: center; transition: none; }\n");
        sb.append("  .pill { padding: 12px 26px; border-radius: 999px; font-weight: bold; }\n");
        sb.append("</style>\n</head>\n<body>\n");
        sb.append(String.format(Locale.US,
                "<div id=\"main\" data-composition-id=\"%s\" data-start=\"0\" data-duration=\"%.2f\" data-width=\"%d\" data-height=\"%d\">\n",
                esc(p.id), totalSec, p.w, p.h));

        for (Cue c : p.cues) {
            sb.append(String.format(Locale.US,
                    "  <section class=\"scene\" id=\"%s\" data-start=\"%.3f\" data-end=\"%.3f\">\n",
                    esc(c.id), c.start / 1000.0, c.end / 1000.0));
            for (Element el : c.elements) {
                if ("text".equalsIgnoreCase(el.type) || "pillgrow".equalsIgnoreCase(el.type)) {
                    String cls = "pillgrow".equalsIgnoreCase(el.type) ? "el pill" : "el";
                    sb.append(String.format(Locale.US,
                            "    <div class=\"%s\" style=\"left:%.1f%%;top:%.1f%%;color:#%06X;font-size:%.1fvh;\">%s</div>\n",
                            cls, el.x * 100f, el.y * 100f, el.color & 0xFFFFFF, el.size * 100f, esc(el.text)));
                } else {
                    sb.append(String.format(Locale.US,
                            "    <div class=\"el\" data-type=\"%s\" style=\"left:%.1f%%;top:%.1f%%;\">[%s]</div>\n",
                            esc(el.type), el.x * 100f, el.y * 100f, esc(el.type)));
                }
            }
            sb.append("  </section>\n");
        }

        sb.append("</div>\n<script>\n");
        sb.append("window.__seekTo = function(tSec) {\n");
        sb.append("  document.querySelectorAll('.scene').forEach(function(sc) {\n");
        sb.append("    var s = parseFloat(sc.dataset.start), e = parseFloat(sc.dataset.end);\n");
        sb.append("    var active = (tSec >= s && tSec <= e);\n");
        sb.append("    sc.style.display = active ? 'flex' : 'none';\n");
        sb.append("    if (active) {\n");
        sb.append("      var u = Math.min(1, (tSec - s) / 0.45);\n");
        sb.append("      sc.style.opacity = u;\n");
        sb.append("      sc.style.transform = 'scale(' + (0.94 + 0.06 * u) + ')';\n");
        sb.append("    }\n");
        sb.append("  });\n");
        sb.append("};\n");
        sb.append("window.__seekTo(0);\n");
        sb.append("</script>\n</body>\n</html>\n");
        return sb.toString();
    }

    public static String toPythonScript(Project p) {
        StringBuilder sb = new StringBuilder();
        sb.append("#!/usr/bin/env python3\n");
        sb.append("# ChandanMotion Frame-by-Frame 2D Render Script (PIL + FFmpeg)\n");
        sb.append("import math, subprocess\n");
        sb.append("from PIL import Image, ImageDraw\n\n");
        sb.append(String.format(Locale.US, "W, H, FPS = %d, %d, %d\n", p.w, p.h, p.fps));
        sb.append(String.format(Locale.US, "DURATION = %.2f\n", p.endMs() / 1000.0));
        sb.append("SCENES = [\n");
        for (Cue c : p.cues) {
            sb.append(String.format(Locale.US,
                    "    {'id': '%s', 'start': %.2f, 'end': %.2f, 'text': %s},\n",
                    esc(c.id), c.start / 1000.0, c.end / 1000.0, pyStr(c.text)));
        }
        sb.append("]\n\n");
        sb.append("def render_frame(t_sec):\n");
        sb.append("    img = Image.new('RGB', (W, H), (11, 16, 32))\n");
        sb.append("    draw = ImageDraw.Draw(img)\n");
        sb.append("    # 2D animated cartoon / motion circle\n");
        sb.append("    bob = int(math.sin(t_sec * 3.5) * 14)\n");
        sb.append("    draw.ellipse([W//2-110, H//2-110+bob, W//2+110, H//2+110+bob], fill=(245, 183, 49))\n");
        sb.append("    return img\n\n");
        sb.append("proc = subprocess.Popen([\n");
        sb.append("    'ffmpeg', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24',\n");
        sb.append("    '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-',\n");
        sb.append("    '-c:v', 'libx264', '-pix_fmt', 'yuv420p', 'output.mp4'\n");
        sb.append("], stdin=subprocess.PIPE)\n");
        sb.append("for f in range(int(DURATION * FPS)):\n");
        sb.append("    proc.stdin.write(render_frame(f / FPS).tobytes())\n");
        sb.append("proc.stdin.close()\n");
        sb.append("proc.wait()\n");
        return sb.toString();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("<", "&lt;").replace(">", "&gt;").replace("\"", "'");
    }

    private static String pyStr(String s) {
        if (s == null) return "''";
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n") + "'";
    }
}
