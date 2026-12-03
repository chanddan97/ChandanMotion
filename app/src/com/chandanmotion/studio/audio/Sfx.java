package com.chandanmotion.studio.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.chandanmotion.studio.export.VideoExporter.ShortList;
import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.model.Word;

/**
 * Offline procedural sound-effect synthesizer for live preview and MP4 export mixing.
 */
public class Sfx {
    private static final String[] AUTO = {"whoosh", "pop", "tick", "sparkle"};
    private static final String[] BANK = {
            "whoosh", "pop", "click", "tick", "sparkle", "boom", "coin", "laser", "swipe"
    };

    public static String[] bank() { return BANK; }

    public static String auto(int i) {
        return AUTO[Math.max(0, i) % AUTO.length];
    }

    public static String forCue(Cue cue, int i) {
        return cue.sfx != null && !cue.sfx.trim().isEmpty() ? cue.sfx : auto(i);
    }

    private static float noise(long seed, int i) {
        long x = seed + i * 1103515245L + 12345L;
        x = (x ^ (x >> 16)) * 2246822519L;
        x = (x ^ (x >> 13)) * 3266489917L;
        x ^= x >> 16;
        return ((x & 0xFFFF) / 32768f) - 1f;
    }

    public static short[] render(String type, int sr) {
        int n;
        if ("boom".equals(type)) n = (int) (sr * .55f);
        else if ("sparkle".equals(type)) n = (int) (sr * .48f);
        else if ("whoosh".equals(type)) n = (int) (sr * .36f);
        else if ("swipe".equals(type)) n = (int) (sr * .20f);
        else if ("coin".equals(type)) n = (int) (sr * .32f);
        else if ("laser".equals(type)) n = (int) (sr * .28f);
        else n = (int) (sr * .14f);
        if (n < 32) n = 32;

        short[] out = new short[n];
        double phase = 0;
        float lp = 0;
        long seed = type == null ? 1 : type.hashCode();
        for (int i = 0; i < n; i++) {
            float u = i / (float) n;
            float env;
            float v = 0;
            if ("whoosh".equals(type)) {
                env = (float) Math.pow(Math.sin(u * Math.PI), 1.6);
                float hp = noise(seed, i) - noise(seed, i - 1);
                lp += (hp - lp) * .12f;
                v = lp * .75f + noise(seed + 7, i) * .18f;
            } else if ("swipe".equals(type)) {
                env = (float) Math.sin(u * Math.PI);
                float hf = noise(seed, i) - noise(seed, i - 2);
                v = hf * .8f;
            } else if ("sparkle".equals(type)) {
                env = 1f - u;
                for (int k = 0; k < 3; k++) {
                    int st = (int) (sr * (.055 * k));
                    if (i < st) continue;
                    float du = (i - st) / (float) (sr * .20);
                    if (du > 1) continue;
                    float f = 880f * (1 + k * .5f);
                    v += (float) Math.sin(2 * Math.PI * f * (i - st) / sr) *
                            (float) Math.pow(1 - du, 2) * .33f;
                }
            } else if ("boom".equals(type)) {
                env = (float) Math.pow(1 - u, 2.2);
                float f = 120f * (float) Math.pow(0.35, u);
                phase += 2 * Math.PI * f / sr;
                lp += (noise(seed, i) - lp) * .035f;
                v = (float) Math.sin(phase) * .9f + lp * .35f;
            } else if ("coin".equals(type)) {
                env = u < .25f ? 1 : (u < .45f ? .2f : 1 - (u - .45f) / .55f);
                float f = u < .25f ? 988f : 1319f;
                v = Math.signum((float) Math.sin(2 * Math.PI * f * i / sr)) * .4f;
            } else if ("laser".equals(type)) {
                env = (float) Math.pow(1 - u, 1.5);
                float f = 1400f * (float) Math.pow(.09, u);
                phase += 2 * Math.PI * f / sr;
                v = (float) (2 * (phase / (2 * Math.PI) - Math.floor(phase / (2 * Math.PI))) - 1) * .45f;
            } else if ("click".equals(type) || "tick".equals(type)) {
                env = (float) Math.pow(1 - u, 4);
                float f = "tick".equals(type) ? 1950f : 1400f - 500f * u;
                v = Math.signum((float) Math.sin(2 * Math.PI * f * i / sr)) * .35f;
            } else if ("pop".equals(type)) {
                env = (float) Math.pow(1 - u, 2.6);
                float f = 680f * (float) Math.pow(.26, u);
                phase += 2 * Math.PI * f / sr;
                v = (float) Math.sin(phase) * .85f;
            } else {
                env = 1 - u;
                v = (float) Math.sin(2 * Math.PI * 600 * i / sr) * .5f;
            }
            int s = Math.round(v * env * 24000f);
            out[i] = (short) Math.max(-32768, Math.min(32767, s));
        }
        return out;
    }

    public static void mix(ShortList pcm, Project p, int sr, int ch, long durationMs) {
        if (p == null || !p.sfx || pcm == null || sr <= 0) return;
        long limitMs = Math.max(durationMs, 1000);
        for (int i = 0; i < p.cues.size(); i++) {
            Cue c = p.cues.get(i);
            add(pcm, c.start, forCue(c, i), sr, ch, limitMs);
            for (int j = 0; j < c.words.size(); j++) {
                Word w = c.words.get(j);
                String t = j % 3 == 2 ? "tick" : (j % 2 == 0 ? "pop" : "click");
                add(pcm, w.s, t, sr, ch, limitMs);
            }
        }
    }

    private static void add(ShortList pcm, long ms, String type, int sr, int ch, long limitMs) {
        if (ms < 0 || ms > limitMs) return;
        short[] buf = render(type, sr);
        int off = (int) (ms * sr / 1000L);
        for (int i = 0; i < buf.length; i++) {
            int idx = (off + i) * ch;
            if (idx + ch - 1 >= pcm.size()) break;
            for (int c = 0; c < ch; c++) {
                int v = pcm.get(idx + c) + (int) (buf[i] * .45f);
                pcm.set(idx + c, (short) Math.max(-32768, Math.min(32767, v)));
            }
        }
    }

    public static void play(final String type) {
        new Thread(new Runnable() {
            public void run() {
                int sr = 44100;
                final short[] pcm = render(type, sr);
                try {
                    int bufSize = Math.max(pcm.length * 2, AudioTrack.getMinBufferSize(sr,
                            AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT));
                    AudioTrack at = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build())
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(sr)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build())
                            .setBufferSizeInBytes(bufSize)
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .build();
                    at.write(pcm, 0, pcm.length);
                    at.play();
                    Thread.sleep(550);
                    at.stop();
                    at.release();
                } catch (Throwable ignored) {}
            }
        }).start();
    }
}
