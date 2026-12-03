package com.chandanmotion.studio.audio;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import com.chandanmotion.studio.data.SrtParser;
import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Project;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Offline Voice-to-Scene Auto-Sync ("মিলিয়ে দিন") without any paid API key.
 * Decodes the imported voice file, detects speech segments & natural pauses,
 * and aligns every scene's timing + word subtitles to match the spoken audio.
 */
public class VoiceSync {

    public static class SyncResult {
        public boolean ok;
        public long audioDurationMs;
        public int speechSegments;
        public String message = "";
    }

    public static SyncResult sync(Project p, File audioFile) {
        SyncResult res = new SyncResult();
        if (p == null || p.cues.isEmpty()) {
            res.message = "কোনো সিন পাওয়া যায়নি";
            return res;
        }
        if (audioFile == null || !audioFile.exists()) {
            res.message = "অডিও ফাইল পাওয়া যায়নি";
            return res;
        }

        try {
            // Decode audio into 20ms RMS energy windows
            MediaExtractor ex = new MediaExtractor();
            ex.setDataSource(audioFile.getAbsolutePath());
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
            if (aTrack < 0) {
                ex.release();
                res.message = "অডিও ট্র্যাক পাওয়া যায়নি";
                return res;
            }
            ex.selectTrack(aTrack);

            int sr = inFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? inFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int ch = inFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? Math.min(2, Math.max(1, inFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT))) : 1;

            MediaCodec dec = MediaCodec.createDecoderByType(inFmt.getString(MediaFormat.KEY_MIME));
            dec.configure(inFmt, null, null, 0);
            dec.start();

            List<Float> rmsWindows = new ArrayList<>();
            int samplesPerWin = Math.max(1, (sr * ch) / 50); // 20ms window
            double accSq = 0;
            int accCount = 0;
            long totalSamples = 0;

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean eos = false;
            while (!eos) {
                int inIdx = dec.dequeueInputBuffer(10000);
                if (inIdx >= 0) {
                    ByteBuffer ib = dec.getInputBuffer(inIdx);
                    int sz = ex.readSampleData(ib, 0);
                    if (sz < 0) {
                        dec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        eos = true;
                    } else {
                        dec.queueInputBuffer(inIdx, 0, sz, ex.getSampleTime(), 0);
                        ex.advance();
                    }
                }
                while (true) {
                    int outIdx = dec.dequeueOutputBuffer(info, 0);
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break;
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        MediaFormat of = dec.getOutputFormat();
                        if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                        if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = Math.min(2, Math.max(1, of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)));
                        samplesPerWin = Math.max(1, (sr * ch) / 50);
                        continue;
                    }
                    if (outIdx >= 0) {
                        ByteBuffer ob = dec.getOutputBuffer(outIdx);
                        if (ob != null && info.size > 0) {
                            ob.position(info.offset);
                            ob.limit(info.offset + info.size);
                            ShortBuffer sb = ob.asShortBuffer();
                            while (sb.hasRemaining()) {
                                float v = sb.get() / 32768f;
                                accSq += v * v;
                                accCount++;
                                totalSamples++;
                                if (accCount >= samplesPerWin) {
                                    rmsWindows.add((float) Math.sqrt(accSq / accCount));
                                    accSq = 0;
                                    accCount = 0;
                                }
                            }
                        }
                        dec.releaseOutputBuffer(outIdx, false);
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) eos = true;
                    }
                    if (eos) break;
                }
            }
            dec.stop();
            dec.release();
            ex.release();

            long totalMs = Math.max(1200, (totalSamples / ch) * 1000L / Math.max(8000, sr));
            res.audioDurationMs = totalMs;

            // Find silence pause centers (local energy minima below threshold)
            float maxRms = 0.01f;
            for (float r : rmsWindows) if (r > maxRms) maxRms = r;
            float thresh = maxRms * 0.14f;

            List<Long> pauses = new ArrayList<>();
            int silentRun = 0;
            for (int i = 0; i < rmsWindows.size(); i++) {
                if (rmsWindows.get(i) < thresh) {
                    silentRun++;
                } else {
                    if (silentRun >= 5) { // >=100ms pause
                        int mid = i - silentRun / 2;
                        pauses.add(mid * 20L);
                    }
                    silentRun = 0;
                }
            }
            res.speechSegments = Math.max(1, pauses.size() + 1);

            // Compute proportional weights per scene from voiceText / text
            int n = p.cues.size();
            double[] weights = new double[n];
            double totalWeight = 0;
            for (int i = 0; i < n; i++) {
                Cue c = p.cues.get(i);
                String t = (c.voiceText != null && !c.voiceText.trim().isEmpty())
                        ? c.voiceText.trim() : (c.text != null ? c.text.trim() : "");
                double w = Math.max(6, t.replaceAll("\\s+", "").length());
                weights[i] = w;
                totalWeight += w;
            }

            long curStart = 0;
            double cumWeight = 0;
            for (int i = 0; i < n; i++) {
                Cue c = p.cues.get(i);
                cumWeight += weights[i];
                long idealEnd = (i == n - 1) ? totalMs : Math.round(totalMs * (cumWeight / totalWeight));

                // Snap boundary to nearest detected speech pause within +/- 650ms
                if (i < n - 1 && !pauses.isEmpty()) {
                    long bestPause = idealEnd;
                    long bestDist = 650;
                    for (long pm : pauses) {
                        long d = Math.abs(pm - idealEnd);
                        if (d < bestDist && pm > curStart + 450 && pm < totalMs - 450) {
                            bestDist = d;
                            bestPause = pm;
                        }
                    }
                    idealEnd = bestPause;
                }

                c.start = curStart;
                c.end = Math.max(curStart + 400, idealEnd);
                if (i == n - 1) c.end = totalMs;
                curStart = c.end;

                if (c.text == null || c.text.trim().isEmpty()) c.text = c.voiceText;
                SrtParser.distributeWords(c);
            }

            res.ok = true;
            res.message = n + "টি সিন " + String.format(java.util.Locale.US, "%.1f", totalMs / 1000.0) + "s ভয়েসের সাথে মিলেছে";
        } catch (Throwable e) {
            res.message = "সিঙ্ক এরর: " + e.getMessage();
        }
        return res;
    }
}
