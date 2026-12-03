package com.chandanmotion.studio.export;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.chandanmotion.studio.audio.Sfx;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.render.FilmRenderer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;

/**
 * Renders the project to a real MP4 (H.264 video + AAC audio) using on-device Android codecs.
 * Supports 720p/1080p, 30/60 FPS, High Bitrate Pro, Audio Trim, Voice + BGM + SFX Mixer.
 */
public class VideoExporter {

    public static class ExportConfig {
        public boolean hd1080 = false;
        public boolean fps60 = false;
        public boolean proBitrate = false;
    }

    public interface Progress {
        void onProgress(float fraction, String stage);
        boolean isCancelled();
    }

    public static class Result {
        public String path;
        public Uri uri;
        public String error;
        public boolean cancelled;
    }

    public static Result export(Context ctx, Project p, File audioFile, Bitmap logo, ExportConfig cfg, Progress cb) {
        Result res = new Result();
        if (cfg == null) cfg = new ExportConfig();
        File cache = new File(ctx.getCacheDir(), "cm_export");
        if (!cache.exists()) cache.mkdirs();
        File videoOnly = new File(cache, "video.mp4");
        File audioOnly = new File(cache, "audio.m4a");
        File finalFile = new File(cache, "final.mp4");
        videoOnly.delete();
        audioOnly.delete();
        finalFile.delete();

        try {
            int w = p.w, h = p.h;
            if (cfg.hd1080) {
                float scale = 1080f / Math.min(w, h);
                w = Math.round(w * scale);
                h = Math.round(h * scale);
            }
            if (w % 2 == 1) w--;
            if (h % 2 == 1) h--;
            int exportFps = cfg.fps60 ? 60 : Math.max(24, p.fps);

            long duration = Math.max(1500, p.endMs());
            FilmRenderer renderer = new FilmRenderer(ctx, p);
            renderer.setLogo(logo);
            renderer.showSafeZone = false;
            renderer.selectedElementId = "";

            if (cb != null) cb.onProgress(0f, "ভিডিও রেন্ডার হচ্ছে (" + (cfg.hd1080 ? "1080p " : "720p ") + exportFps + "fps)…");
            encodeVideo(p, renderer, w, h, exportFps, cfg.proBitrate, duration, videoOnly, cb);
            renderer.clearCache();
            if (cb != null && cb.isCancelled()) { res.cancelled = true; return res; }

            if (cb != null) cb.onProgress(0.76f, "অডিও, BGM ও SFX মিক্স হচ্ছে…");
            boolean hasVoice = audioFile != null && audioFile.exists();
            boolean hasBgm = p.bgmName != null && !p.bgmName.isEmpty() && !"none".equalsIgnoreCase(p.bgmName);
            boolean hasAudio = false;
            if (hasVoice || hasBgm || p.sfx) {
                try {
                    encodeAudio(ctx, p, hasVoice ? audioFile : null, hasBgm, audioOnly, duration, cb);
                    hasAudio = true;
                } catch (Exception e) {
                    audioOnly.delete();
                    hasAudio = false;
                }
            }
            if (cb != null && cb.isCancelled()) { res.cancelled = true; return res; }

            if (cb != null) cb.onProgress(0.88f, "MP4 তৈরি হচ্ছে…");
            if (hasAudio) remux(videoOnly, audioOnly, finalFile);
            else copyFile(videoOnly, finalFile);

            if (cb != null) cb.onProgress(0.96f, "গ্যালারিতে সেভ হচ্ছে…");
            String safe = p.name == null ? "ChandanMotion" : p.name.replaceAll("[\\\\/:*?\"<>|]", "_");
            if (safe.trim().isEmpty()) safe = "ChandanMotion";
            Uri uri = saveToGallery(ctx, finalFile, safe);
            res.uri = uri;
            res.path = uri != null ? uri.toString() : finalFile.getAbsolutePath();
            if (cb != null) cb.onProgress(1f, "সম্পন্ন");
        } catch (Throwable e) {
            res.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        } finally {
            videoOnly.delete();
            audioOnly.delete();
            finalFile.delete();
        }
        return res;
    }

    private static int lastVideoTrack = -1;
    private static boolean videoEos = false;

    private static void encodeVideo(Project p, FilmRenderer renderer, int w, int h, int fps, boolean proBitrate,
                                    long durationMs, File out, Progress cb) throws Exception {
        MediaFormat fmt = MediaFormat.createVideoFormat("video/avc", w, h);
        fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        double mult = proBitrate ? 0.22 : 0.14;
        int bitrate = (int) Math.min(24_000_000, Math.max(4_000_000, (long) (w * h * fps * mult)));
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
        fmt.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
        fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2);

        MediaCodec codec = MediaCodec.createEncoderByType("video/avc");
        try {
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
        } catch (Exception e) {
            codec.release();
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar);
            codec = MediaCodec.createEncoderByType("video/avc");
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
        }

        MediaMuxer mux = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        boolean muxStarted = false;
        int track = -1;
        lastVideoTrack = -1;
        videoEos = false;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        int[] px = new int[w * h];
        int totalFrames = (int) Math.ceil(durationMs / 1000.0 * fps);
        long frameUs = 1_000_000L / fps;
        int colorFmt = 0;
        try {
            MediaFormat inf = codec.getInputFormat();
            if (inf != null && inf.containsKey(MediaFormat.KEY_COLOR_FORMAT))
                colorFmt = inf.getInteger(MediaFormat.KEY_COLOR_FORMAT);
        } catch (Exception ignored) {}

        try {
            for (int f = 0; f < totalFrames; f++) {
                if (cb != null && cb.isCancelled()) throw new RuntimeException("cancelled");
                long t = (long) (f * 1000L / fps);
                bmp.eraseColor(0xFF000000);
                renderer.draw(canvas, t);

                int in = codec.dequeueInputBuffer(20000);
                if (in >= 0) {
                    android.media.Image img = codec.getInputImage(in);
                    if (img != null) {
                        bmp.getPixels(px, 0, w, 0, 0, w, h);
                        fillImage(img, px, w, h);
                        codec.queueInputBuffer(in, 0, w * h * 3 / 2, f * frameUs, 0);
                    } else {
                        ByteBuffer buf = codec.getInputBuffer(in);
                        bmp.getPixels(px, 0, w, 0, 0, w, h);
                        if (buf != null) {
                            fillBuffer(buf, px, w, h, colorFmt);
                            codec.queueInputBuffer(in, 0, w * h * 3 / 2, f * frameUs, 0);
                        } else {
                            codec.queueInputBuffer(in, 0, 0, f * frameUs, 0);
                        }
                    }
                }
                muxStarted = drainVideo(codec, mux, info, muxStarted, track, cb, f, totalFrames);
                track = lastVideoTrack;
            }
            int in = codec.dequeueInputBuffer(20000);
            if (in >= 0) codec.queueInputBuffer(in, 0, 0, totalFrames * frameUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            for (int i = 0; i < 200 && !videoEos; i++) {
                muxStarted = drainVideo(codec, mux, info, muxStarted, track, cb, totalFrames, totalFrames);
                track = lastVideoTrack;
                if (!videoEos) Thread.sleep(5);
            }
        } finally {
            try { codec.stop(); } catch (Exception ignored) {}
            codec.release();
            bmp.recycle();
            if (muxStarted) try { mux.stop(); } catch (Exception ignored) {}
            try { mux.release(); } catch (Exception ignored) {}
        }
    }

    private static boolean drainVideo(MediaCodec codec, MediaMuxer mux, MediaCodec.BufferInfo info,
                                      boolean started, int track, Progress cb, int f, int total) throws Exception {
        while (true) {
            int out = codec.dequeueOutputBuffer(info, 0);
            if (out == MediaCodec.INFO_TRY_AGAIN_LATER) break;
            if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!started) {
                    track = mux.addTrack(codec.getOutputFormat());
                    lastVideoTrack = track;
                    mux.start();
                    started = true;
                }
            } else if (out >= 0) {
                ByteBuffer buf = codec.getOutputBuffer(out);
                if (buf != null && info.size > 0 && started
                        && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    buf.position(info.offset);
                    buf.limit(info.offset + info.size);
                    mux.writeSampleData(lastVideoTrack, buf, info);
                }
                codec.releaseOutputBuffer(out, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    videoEos = true;
                    break;
                }
            }
        }
        if (cb != null && total > 0) {
            cb.onProgress(Math.min(0.74f, 0.74f * f / total), "ভিডিও রেন্ডার হচ্ছে… " + (100 * f / total) + "%");
        }
        return started;
    }

    private static void fillImage(android.media.Image img, int[] px, int w, int h) {
        android.media.Image.Plane[] planes = img.getPlanes();
        ByteBuffer yb = planes[0].getBuffer();
        int yRow = planes[0].getRowStride();
        int yPix = planes[0].getPixelStride();
        byte[] row = new byte[Math.max(1, (w - 1) * yPix + 1)];
        int pos = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = px[pos++];
                int rr = (c >> 16) & 0xFF, gg = (c >> 8) & 0xFF, bb = c & 0xFF;
                int yy = ((66 * rr + 129 * gg + 25 * bb + 128) >> 8) + 16;
                row[x * yPix] = (byte) yy;
            }
            yb.position(y * yRow);
            yb.put(row, 0, (w - 1) * yPix + 1);
        }
        fillChroma(planes[1], px, w, h, true);
        fillChroma(planes[2], px, w, h, false);
    }

    private static void fillChroma(android.media.Image.Plane plane, int[] px, int w, int h, boolean u) {
        ByteBuffer b = plane.getBuffer();
        int rs = plane.getRowStride();
        int ps = plane.getPixelStride();
        int cw = (w + 1) / 2, ch = (h + 1) / 2;
        for (int y = 0; y < ch; y++) {
            int row = y * rs;
            for (int x = 0; x < cw; x++) {
                int c1 = px[(2 * y) * w + Math.min(w - 1, 2 * x)];
                int c2 = px[(2 * y) * w + Math.min(w - 1, 2 * x + 1)];
                int c3 = px[Math.min(h - 1, 2 * y + 1) * w + Math.min(w - 1, 2 * x)];
                int c4 = px[Math.min(h - 1, 2 * y + 1) * w + Math.min(w - 1, 2 * x + 1)];
                int rr = (((c1 >> 16) & 0xFF) + ((c2 >> 16) & 0xFF) + ((c3 >> 16) & 0xFF) + ((c4 >> 16) & 0xFF)) >> 2;
                int gg = (((c1 >> 8) & 0xFF) + ((c2 >> 8) & 0xFF) + ((c3 >> 8) & 0xFF) + ((c4 >> 8) & 0xFF)) >> 2;
                int bb = ((c1 & 0xFF) + (c2 & 0xFF) + (c3 & 0xFF) + (c4 & 0xFF)) >> 2;
                int val = u ? (((-38 * rr - 74 * gg + 112 * bb + 128) >> 8) + 128)
                        : (((112 * rr - 94 * gg - 18 * bb + 128) >> 8) + 128);
                b.put(row + x * ps, (byte) val);
            }
        }
    }

    private static void fillBuffer(ByteBuffer buf, int[] px, int w, int h, int colorFmt) {
        int frame = w * h;
        for (int i = 0; i < frame; i++) {
            int c = px[i];
            int rr = (c >> 16) & 0xFF, gg = (c >> 8) & 0xFF, bb = c & 0xFF;
            int yy = ((66 * rr + 129 * gg + 25 * bb + 128) >> 8) + 16;
            buf.put(i, (byte) yy);
        }
        int cw = w / 2, ch = h / 2;
        if (colorFmt == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar) {
            for (int y = 0; y < ch; y++) {
                for (int x = 0; x < cw; x++) {
                    int c1 = px[(2 * y) * w + 2 * x];
                    int rr = (c1 >> 16) & 0xFF, gg = (c1 >> 8) & 0xFF, bb = c1 & 0xFF;
                    int uvPos = frame + y * w + 2 * x;
                    buf.put(uvPos, (byte) (((-38 * rr - 74 * gg + 112 * bb + 128) >> 8) + 128));
                    buf.put(uvPos + 1, (byte) (((112 * rr - 94 * gg - 18 * bb + 128) >> 8) + 128));
                }
            }
        } else {
            int uBase = frame, vBase = frame + frame / 4;
            for (int y = 0; y < ch; y++) {
                for (int x = 0; x < cw; x++) {
                    int c1 = px[(2 * y) * w + 2 * x];
                    int rr = (c1 >> 16) & 0xFF, gg = (c1 >> 8) & 0xFF, bb = c1 & 0xFF;
                    int idx = y * cw + x;
                    buf.put(uBase + idx, (byte) (((-38 * rr - 74 * gg + 112 * bb + 128) >> 8) + 128));
                    buf.put(vBase + idx, (byte) (((112 * rr - 94 * gg - 18 * bb + 128) >> 8) + 128));
                }
            }
        }
    }

    private static int[] decodeToPcm(MediaExtractor ex, ShortList dst) throws Exception {
        int aTrack = -1;
        MediaFormat inFmt = null;
        for (int i = 0; i < ex.getTrackCount(); i++) {
            MediaFormat f = ex.getTrackFormat(i);
            String mime = f.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith("audio/")) {
                aTrack = i;
                inFmt = f;
                break;
            }
        }
        if (aTrack < 0) return new int[]{44100, 2};
        ex.selectTrack(aTrack);
        int sr = inFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? inFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
        int ch = inFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? Math.min(2, Math.max(1, inFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT))) : 1;

        MediaCodec dec = MediaCodec.createDecoderByType(inFmt.getString(MediaFormat.KEY_MIME));
        dec.configure(inFmt, null, null, 0);
        dec.start();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean eos = false;
        while (!eos) {
            int in = dec.dequeueInputBuffer(10000);
            if (in >= 0) {
                ByteBuffer buf = dec.getInputBuffer(in);
                int sz = ex.readSampleData(buf, 0);
                if (sz < 0) {
                    dec.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    eos = true;
                } else {
                    dec.queueInputBuffer(in, 0, sz, ex.getSampleTime(), 0);
                    ex.advance();
                }
            }
            while (true) {
                int o = dec.dequeueOutputBuffer(info, 0);
                if (o == MediaCodec.INFO_TRY_AGAIN_LATER) break;
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = dec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = Math.min(2, Math.max(1, of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)));
                    continue;
                }
                if (o >= 0) {
                    ByteBuffer ob = dec.getOutputBuffer(o);
                    if (ob != null && info.size > 0) {
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        ShortBuffer sb = ob.asShortBuffer();
                        while (sb.hasRemaining()) dst.add(sb.get());
                    }
                    dec.releaseOutputBuffer(o, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) eos = true;
                }
                if (eos) break;
            }
        }
        dec.stop();
        dec.release();
        return new int[]{sr, ch};
    }

    private static void encodeAudio(Context ctx, Project project, File src, boolean hasBgm,
                                    File out, long durationMs, Progress cb) throws Exception {
        int sampleRate = 44100;
        int channels = 2;
        ShortList pcm = new ShortList();

        if (src != null) {
            ShortList rawVoice = new ShortList();
            MediaExtractor ex = new MediaExtractor();
            ex.setDataSource(src.getAbsolutePath());
            int[] meta = decodeToPcm(ex, rawVoice);
            ex.release();
            sampleRate = meta[0];
            channels = meta[1];

            // Apply audio trim and voiceVolume
            int trimStart = (int) ((project.audioTrimStartMs * sampleRate / 1000L) * channels);
            int trimEnd = project.audioTrimEndMs > project.audioTrimStartMs
                    ? (int) ((project.audioTrimEndMs * sampleRate / 1000L) * channels)
                    : rawVoice.size();
            trimStart = Math.max(0, Math.min(rawVoice.size(), trimStart));
            trimEnd = Math.max(trimStart, Math.min(rawVoice.size(), trimEnd));

            for (int i = trimStart; i < trimEnd; i++) {
                int v = Math.round(rawVoice.get(i) * project.voiceVolume);
                pcm.add((short) Math.max(-32768, Math.min(32767, v)));
            }
        }

        int neededSamples = (int) ((durationMs * sampleRate / 1000L) * channels);
        while (pcm.size() < neededSamples) pcm.add((short) 0);

        // Mix built-in Background Music from assets/bgm/<bgmName>
        if (hasBgm) {
            try {
                AssetFileDescriptor afd = ctx.getAssets().openFd("bgm/" + project.bgmName);
                MediaExtractor bx = new MediaExtractor();
                bx.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                ShortList bgmRaw = new ShortList();
                int[] bMeta = decodeToPcm(bx, bgmRaw);
                bx.release();
                afd.close();

                if (bgmRaw.size() > 0) {
                    int bSr = bMeta[0], bCh = bMeta[1];
                    float vol = src != null ? (project.bgmVolume * 0.65f) : project.bgmVolume;
                    int frames = neededSamples / channels;
                    int bFrames = bgmRaw.size() / bCh;
                    for (int f = 0; f < frames; f++) {
                        int bf = (int) (((long) f * bSr / sampleRate) % Math.max(1, bFrames));
                        for (int c = 0; c < channels; c++) {
                            int bc = Math.min(c, bCh - 1);
                            short bs = bgmRaw.get(bf * bCh + bc);
                            int mixed = pcm.get(f * channels + c) + Math.round(bs * vol);
                            pcm.set(f * channels + c, (short) Math.max(-32768, Math.min(32767, mixed)));
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }

        if (cb != null) cb.onProgress(0.81f, "সাউন্ড ইফেক্ট মেশানো হচ্ছে…");
        Sfx.mix(pcm, project, sampleRate, channels, durationMs);

        MediaFormat af = MediaFormat.createAudioFormat("audio/mp4a-latm", sampleRate, channels);
        af.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        af.setInteger(MediaFormat.KEY_BIT_RATE, channels == 2 ? 192000 : 96000);
        af.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        MediaCodec enc = MediaCodec.createEncoderByType("audio/mp4a-latm");
        enc.configure(af, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        enc.start();

        MediaMuxer mux = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        boolean started = false;
        int track = -1;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        int frameSamples = 1024 * channels;
        long totalShorts = Math.min(pcm.size(), neededSamples);
        for (long off = 0; off < totalShorts; off += frameSamples) {
            if (cb != null && cb.isCancelled()) throw new RuntimeException("cancelled");
            int len = (int) Math.min(frameSamples, totalShorts - off);
            int in = enc.dequeueInputBuffer(20000);
            if (in >= 0) {
                ByteBuffer ib = enc.getInputBuffer(in);
                ib.clear();
                for (int i = 0; i < len; i++) ib.putShort(pcm.get((int) off + i));
                ib.limit(len * 2);
                long ptsUs = (off / channels) * 1_000_000L / sampleRate;
                enc.queueInputBuffer(in, 0, len * 2, ptsUs, 0);
            }
            while (true) {
                int o = enc.dequeueOutputBuffer(info, 0);
                if (o == MediaCodec.INFO_TRY_AGAIN_LATER) break;
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = mux.addTrack(enc.getOutputFormat());
                    mux.start();
                    started = true;
                    continue;
                }
                if (o >= 0) {
                    ByteBuffer ob = enc.getOutputBuffer(o);
                    if (ob != null && info.size > 0 && started && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        mux.writeSampleData(track, ob, info);
                    }
                    enc.releaseOutputBuffer(o, false);
                }
            }
        }
        long endUs = (totalShorts / channels) * 1_000_000L / sampleRate;
        int in = enc.dequeueInputBuffer(20000);
        if (in >= 0) enc.queueInputBuffer(in, 0, 0, endUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
        for (int i = 0; i < 100; i++) {
            int o = enc.dequeueOutputBuffer(info, 20);
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && !started) {
                track = mux.addTrack(enc.getOutputFormat());
                mux.start();
                started = true;
            } else if (o >= 0) {
                ByteBuffer ob = enc.getOutputBuffer(o);
                if (ob != null && info.size > 0 && started && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    ob.position(info.offset);
                    ob.limit(info.offset + info.size);
                    mux.writeSampleData(track, ob, info);
                }
                enc.releaseOutputBuffer(o, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
        }
        enc.stop();
        enc.release();
        if (started) mux.stop();
        mux.release();
    }

    public static class ShortList {
        private short[] data = new short[1 << 16];
        private int size;

        void add(short v) {
            if (size == data.length) {
                short[] n = new short[data.length * 2];
                System.arraycopy(data, 0, n, 0, size);
                data = n;
            }
            data[size++] = v;
        }

        public int size() { return size; }
        public short get(int i) { return data[i]; }
        public void set(int i, short v) { if (i >= 0 && i < size) data[i] = v; }
    }

    private static void remux(File vf, File af, File out) throws Exception {
        MediaExtractor ve = new MediaExtractor();
        ve.setDataSource(vf.getAbsolutePath());
        MediaExtractor ae = new MediaExtractor();
        ae.setDataSource(af.getAbsolutePath());

        int vi = -1, ai = -1;
        for (int i = 0; i < ve.getTrackCount(); i++) {
            String m = ve.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
            if (m != null && m.startsWith("video/")) { vi = i; break; }
        }
        for (int i = 0; i < ae.getTrackCount(); i++) {
            String m = ae.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
            if (m != null && m.startsWith("audio/")) { ai = i; break; }
        }
        if (vi < 0 || ai < 0) throw new Exception("tracks missing");
        ve.selectTrack(vi);
        ae.selectTrack(ai);

        MediaMuxer mux = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        int vt = mux.addTrack(ve.getTrackFormat(vi));
        int at = mux.addTrack(ae.getTrackFormat(ai));
        mux.start();

        ByteBuffer buf = ByteBuffer.allocateDirect(1 << 20);
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean vDone = false, aDone = false;
        while (!vDone || !aDone) {
            long vT = vDone ? Long.MAX_VALUE : ve.getSampleTime();
            long aT = aDone ? Long.MAX_VALUE : ae.getSampleTime();
            if (vT == Long.MAX_VALUE && aT == Long.MAX_VALUE) break;
            MediaExtractor src = vT <= aT ? ve : ae;
            int track = vT <= aT ? vt : at;
            if (src.getSampleTime() < 0) {
                if (src == ve) vDone = true; else aDone = true;
                continue;
            }
            buf.clear();
            int sz = src.readSampleData(buf, 0);
            if (sz < 0) {
                if (src == ve) vDone = true; else aDone = true;
                continue;
            }
            info.offset = 0;
            info.size = sz;
            info.presentationTimeUs = src.getSampleTime();
            info.flags = src.getSampleFlags();
            mux.writeSampleData(track, buf, info);
            src.advance();
        }
        mux.stop();
        mux.release();
        ve.release();
        ae.release();
    }

    private static void copyFile(File a, File b) throws Exception {
        InputStream in = new FileInputStream(a);
        OutputStream out = new FileOutputStream(b);
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    private static Uri saveToGallery(Context ctx, File file, String name) throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentResolver cr = ctx.getContentResolver();
            ContentValues v = new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME, name + ".mp4");
            v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ChandanMotion");
            v.put(MediaStore.Video.Media.IS_PENDING, 1);
            Uri uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new Exception("MediaStore refused");
            OutputStream o = cr.openOutputStream(uri);
            InputStream i = new FileInputStream(file);
            byte[] b = new byte[1 << 16];
            int n;
            while ((n = i.read(b)) > 0) o.write(b, 0, n);
            i.close();
            o.close();
            v.clear();
            v.put(MediaStore.Video.Media.IS_PENDING, 0);
            cr.update(uri, v, null, null);
            return uri;
        }
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "ChandanMotion");
        if (!dir.exists()) dir.mkdirs();
        File dest = new File(dir, name + ".mp4");
        copyFile(file, dest);
        return Uri.fromFile(dest);
    }
}
