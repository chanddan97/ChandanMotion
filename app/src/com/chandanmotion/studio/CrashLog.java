package com.chandanmotion.studio;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Writes uncaught stack traces to app files and Download/ChandanMotion-crash.txt. */
public class CrashLog {
    public static void install(final Context ctx) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    StringWriter sw = new StringWriter();
                    PrintWriter pw = new PrintWriter(sw);
                    pw.println(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
                    pw.println("thread: " + t.getName());
                    e.printStackTrace(pw);
                    pw.flush();
                    String text = sw.toString();
                    Log.e("ChandanMotion", text);
                    File a = new File(ctx.getFilesDir(), "crash.txt");
                    FileOutputStream o = new FileOutputStream(a);
                    o.write(text.getBytes("UTF-8"));
                    o.close();
                    try {
                        File b = new File("/sdcard/Download/ChandanMotion-crash.txt");
                        FileOutputStream o2 = new FileOutputStream(b);
                        o2.write(text.getBytes("UTF-8"));
                        o2.close();
                    } catch (Exception ignored) {}
                } catch (Exception ignored) {}
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }
}
