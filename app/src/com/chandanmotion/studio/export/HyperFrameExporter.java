package com.chandanmotion.studio.export;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.chandanmotion.studio.model.Project;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Deterministic HyperFrames HTML5/GSAP/Canvas Frame-by-Frame MP4 Exporter.
 * Seeks the attached WebView via `window.__hfSeek(tSec)` for every frame,
 * waits for Chromium's compositor (`postVisualStateCallback`), draws onto Bitmap,
 * and encodes H.264 + AAC MP4 on-device via MediaCodec & MediaMuxer.
 */
public class HyperFrameExporter {

    private static int lastVideoTrack = -1;
    private static boolean videoEos = false;

    public static VideoExporter.Result export(
            final Context ctx,
            final Project p,
            final WebView webView,
            final int w,
            final int h,
            final int fps,
            final long durationMs,
            final File audioFile,
            final VideoExporter.Progress cb) {

        VideoExporter.Result res = new VideoExporter.Result();
        File cache = new File(ctx.getCacheDir(), "cm_hf_export");
        if (!cache.exists()) cache.mkdirs();
        File videoOnly = new File(cache, "hf_video.mp4");
        File audioOnly = new File(cache, "hf_audio.m4a");
        File finalFile = new File(cache, "hf_final.mp4");
        videoOnly.delete();
        audioOnly.delete();
        finalFile.delete();

        final int ew = (w % 2 == 1) ? w - 1 : w;
        final int eh = (h % 2 == 1) ? h - 1 : h;

        try {
            if (cb != null) cb.onProgress(0.01f, "HyperFrames ফ্রেম ক্যাপচার হচ্ছে…");
            encodeWebFrames(p, webView, ew, eh, fps, durationMs, videoOnly, cb);
            if (cb != null && cb.isCancelled()) { res.cancelled = true; return res; }

            if (cb != null) cb.onProgress(0.76f, "অডিও ও BGM মিক্স হচ্ছে…");
            boolean hasVoice = audioFile != null && audioFile.exists();
            boolean hasBgm = p.bgmName != null && !p.bgmName.isEmpty() && !"none".equalsIgnoreCase(p.bgmName);
            boolean hasAudio = false;
            if (hasVoice || hasBgm || p.sfx) {
                try {
                    VideoExporter.encodeAudio(ctx, p, hasVoice ? audioFile : null, hasBgm, audioOnly, durationMs, cb);
                    hasAudio = true;
                } catch (Exception e) {
                    audioOnly.delete();
                    hasAudio = false;
                }
            }
            if (cb != null && cb.isCancelled()) { res.cancelled = true; return res; }

            if (cb != null) cb.onProgress(0.88f, "MP4 তৈরি হচ্ছে…");
            if (hasAudio) VideoExporter.remux(videoOnly, audioOnly, finalFile);
            else VideoExporter.copyFile(videoOnly, finalFile);

            if (cb != null) cb.onProgress(0.96f, "গ্যালারিতে সেভ হচ্ছে…");
            String safe = (p.name == null || p.name.trim().isEmpty())
                    ? "ChandanMotion_HF"
                    : p.name.replaceAll("[\\\\/:*?\"<>|]", "_");
            Uri uri = VideoExporter.saveToGallery(ctx, finalFile, safe);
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

    private static void encodeWebFrames(Project p, final WebView webView, final int w, final int h,
                                        int fps, long durationMs, File out, VideoExporter.Progress cb) throws Exception {
        MediaFormat fmt = MediaFormat.createVideoFormat("video/avc", w, h);
        fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        int bitrate = (int) Math.min(20_000_000, Math.max(4_000_000, (long) (w * h * fps * 0.16)));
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
        lastVideoTrack = -1;
        videoEos = false;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

        final Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(bmp);
        int[] px = new int[w * h];
        int totalFrames = (int) Math.ceil(durationMs / 1000.0 * fps);
        long frameUs = 1_000_000L / fps;
        int colorFmt = 0;
        try {
            MediaFormat inf = codec.getInputFormat();
            if (inf != null && inf.containsKey(MediaFormat.KEY_COLOR_FORMAT))
                colorFmt = inf.getInteger(MediaFormat.KEY_COLOR_FORMAT);
        } catch (Exception ignored) {}

        final Handler main = new Handler(Looper.getMainLooper());

        try {
            for (int f = 0; f < totalFrames; f++) {
                if (cb != null && cb.isCancelled()) throw new RuntimeException("cancelled");
                final double tSec = f / (double) fps;
                final long frameId = f;

                final CountDownLatch latch = new CountDownLatch(1);
                main.post(new Runnable() {
                    public void run() {
                        String js = String.format(Locale.US, "if(window.__hfSeek) window.__hfSeek(%.4f);", tSec);
                        webView.evaluateJavascript(js, new android.webkit.ValueCallback<String>() {
                            public void onReceiveValue(String value) {
                                webView.postVisualStateCallback(frameId, new WebView.VisualStateCallback() {
                                    public void onComplete(long requestId) {
                                        bmp.eraseColor(0xFF000000);
                                        float sx = w / (float) Math.max(1, webView.getWidth());
                                        float sy = h / (float) Math.max(1, webView.getHeight());
                                        canvas.save();
                                        canvas.scale(sx, sy);
                                        webView.draw(canvas);
                                        canvas.restore();
                                        latch.countDown();
                                    }
                                });
                            }
                        });
                    }
                });
                latch.await(150, TimeUnit.MILLISECONDS);

                int in = codec.dequeueInputBuffer(20000);
                if (in >= 0) {
                    android.media.Image img = codec.getInputImage(in);
                    if (img != null) {
                        bmp.getPixels(px, 0, w, 0, 0, w, h);
                        VideoExporter.fillImage(img, px, w, h);
                        codec.queueInputBuffer(in, 0, w * h * 3 / 2, f * frameUs, 0);
                    } else {
                        ByteBuffer buf = codec.getInputBuffer(in);
                        bmp.getPixels(px, 0, w, 0, 0, w, h);
                        if (buf != null) {
                            VideoExporter.fillBuffer(buf, px, w, h, colorFmt);
                            codec.queueInputBuffer(in, 0, w * h * 3 / 2, f * frameUs, 0);
                        } else {
                            codec.queueInputBuffer(in, 0, 0, f * frameUs, 0);
                        }
                    }
                }
                muxStarted = drainVideo(codec, mux, info, muxStarted, cb, f, totalFrames);
            }

            int in = codec.dequeueInputBuffer(20000);
            if (in >= 0) codec.queueInputBuffer(in, 0, 0, totalFrames * frameUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            for (int i = 0; i < 200 && !videoEos; i++) {
                muxStarted = drainVideo(codec, mux, info, muxStarted, cb, totalFrames, totalFrames);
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
                                      boolean started, VideoExporter.Progress cb, int f, int total) throws Exception {
        while (true) {
            int out = codec.dequeueOutputBuffer(info, 0);
            if (out == MediaCodec.INFO_TRY_AGAIN_LATER) break;
            if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!started) {
                    lastVideoTrack = mux.addTrack(codec.getOutputFormat());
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
            cb.onProgress(Math.min(0.74f, 0.74f * f / total), "HyperFrames রেন্ডার হচ্ছে… " + (100 * f / total) + "%");
        }
        return started;
    }
}
