package com.bench.ramamodz;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;

public class RootHelper {
    static { System.loadLibrary("rama_inject"); }
    private static Process su;
    private static DataOutputStream out;
    private static BufferedReader in;
    public static native String injectNative(int pid, String libPath);
    public static native String listModules(int pid);
    public static native String dumpPid(int pid, String path);
    public static native String dumpAC(int pid);
    public static native String readMem(int pid, long addr, int len);

    // Root type detection: KernelSU Next and Magisk only. No new cheat,
    // aimbot, ESP or anti-cheat bypass code is added here.
    public static final String ROOT_TYPE_KSU_NEXT = "ksu-next";
    public static final String ROOT_TYPE_MAGISK = "magisk";
    public static final String ROOT_TYPE_UNKNOWN = "unknown";
    public static final String ROOT_TYPE_NONE = "none";

    public static boolean isKsuNext() {
        if (new File("/data/adb/ksu").exists()) return true;
        return readProcVersion().contains("ksu");
    }

    public static boolean isMagisk() {
        return new File("/data/adb/magisk").exists();
    }

    private static String readProcVersion() {
        try {
            BufferedReader reader = new BufferedReader(new FileReader("/proc/version"));
            try {
                String line = reader.readLine();
                return line == null ? "" : line.toLowerCase();
            } finally {
                reader.close();
            }
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean hasRoot() {
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = reader.readLine();
            process.waitFor();
            return line != null && line.contains("uid=0");
        } catch (Exception e) {
            return false;
        }
    }

    public static String getRootType() {
        if (!hasRoot()) return ROOT_TYPE_NONE;
        if (isKsuNext()) return ROOT_TYPE_KSU_NEXT;
        if (isMagisk()) return ROOT_TYPE_MAGISK;
        return ROOT_TYPE_UNKNOWN;
    }

    public static boolean init() {
        try {
            // Root check uses `su -c id` so KernelSU Next and Magisk are
            // detected the same way; accept uid=0 as root.
            if (!hasRoot()) return false;
            su = Runtime.getRuntime().exec("su");
            out = new DataOutputStream(su.getOutputStream());
            in = new BufferedReader(new InputStreamReader(su.getInputStream()));
            return true;
        } catch (Exception e) { return false; }
    }

    public static String exec(String cmd) {
        try {
            out.writeBytes(cmd + "\n"); out.flush();
            Thread.sleep(50);
            StringBuilder sb = new StringBuilder();
            while (in.ready()) sb.append(in.readLine()).append('\n');
            return sb.toString().trim();
        } catch (Exception e) { return ""; }
    }

    public static int findPidRoot(String pkg) {
        String out = exec("pidof " + pkg);
        java.util.StringTokenizer st = new java.util.StringTokenizer(out == null ? "" : out);
        while (st.hasMoreTokens()) { try { return Integer.parseInt(st.nextToken()); } catch (Exception e) {} }
        return -1;
    }

    public static void launch(String pkg) { exec("monkey -p " + pkg + " -c android.intent.category.LAUNCHER 1"); }

    public static boolean mapsHas(int pid, String name) {
        String out = exec("cat /proc/" + pid + "/maps | grep -c " + name);
        try { return Integer.parseInt(out.trim()) > 0; } catch (Exception e) { return false; }
    }

    // Status helper expected by OverlayService. Implemented with the
    // existing pid/maps helpers (not a JNI call): OK when the game
    // process is running and libil2cpp.so is mapped, otherwise FAIL.
    public static String nativeAttachStatus(String pkg) {
        int pid = findPidRoot(pkg);
        if (pid <= 0) return "FAIL no pid: " + pkg;
        if (mapsHas(pid, "libil2cpp.so")) return "OK attached pid=" + pid;
        return "FAIL libil2cpp not loaded pid=" + pid;
    }

    public static String injectSo(android.content.Context ctx, String pkg) {
        try {
            int pid = findPidRoot(pkg);
            if (pid <= 0) return "game belum jalan (pid tidak ada): " + pkg;
            String libDir = ctx.getApplicationInfo().nativeLibraryDir;
            String payload = libDir + "/libRAMA_MODZ.so";
            String inj = libDir + "/librama_inject.so";
            String tmp = "/data/local/tmp/libRAMA_MODZ.so";
            String log = "/data/local/tmp/rama_inject.log";
            exec("rm -f " + log);
            exec("cp " + payload + " " + tmp);
            exec("chmod 755 " + tmp);
            exec("chcon u:object_r:apk_data_file:s0 " + tmp);
            exec("( " + inj + " " + pid + " " + tmp + " > " + log + " 2>&1; echo DONE_$? >> " + log + " ) &");
            for (int i = 0; i < 60; i++) {
                Thread.sleep(500);
                String o = exec("cat " + log);
                if (o.contains("DONE_")) return o;
            }
            return "timeout inject; log:\n" + exec("cat " + log);
        } catch (Exception e) { return "inject error: " + e; }
    }

    public static String autoInject(android.content.Context ctx, String pkg) {
        if (findPidRoot(pkg) <= 0) launch(pkg);
        String last = "";
        for (int i = 0; i < 60; i++) {
            int pid = findPidRoot(pkg);
            if (pid > 0 && mapsHas(pid, "libil2cpp.so")) {
                last = injectSo(ctx, pkg);
                if (last.contains("INJECT_OK") || last.contains("ALREADY_LOADED")) { launch(pkg); return last; }
            }
            try { Thread.sleep(2000); } catch (InterruptedException e) { break; }
        }
        launch(pkg);
        return last.isEmpty() ? "game tidak siap (lobby?)" : last;
    }

    public static String dumpAC(android.content.Context ctx, int pid) {
        String inj = ctx.getApplicationInfo().nativeLibraryDir + "/librama_inject.so";
        exec("mkdir -p /data/local/tmp/rama_dump");
        exec("( " + inj + " dump " + pid + " /data/local/tmp/rama_dump > /data/local/tmp/rama_dump.log 2>&1; echo DONE_$? >> /data/local/tmp/rama_dump.log ) &");
        for (int i = 0; i < 40; i++) {
            try { Thread.sleep(500); } catch (InterruptedException e) { break; }
            String o = exec("cat /data/local/tmp/rama_dump.log");
            if (o.contains("DONE_")) return o;
        }
        return "timeout dump";
    }
}
