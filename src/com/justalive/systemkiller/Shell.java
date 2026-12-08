package com.justalive.systemkiller;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

public final class Shell {

    public static final int ERR_NOT_RUNNING = -2;
    public static final int ERR_NO_PERMISSION = -3;

    public static final class Result {
        public final int exitCode;
        public final String output;

        public Result(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output == null ? "" : output;
        }
    }

    private Shell() {
    }

    public static boolean isShizukuAvailable() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasShizukuPermission() {
        try {
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static Result exec(Context context, String command) {
        if (Prefs.MODE_ROOT.equals(Prefs.getMode(context))) {
            return execRoot(command);
        }
        return execShizuku(command);
    }

    private static Result execRoot(String command) {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", command + " 2>&1"});
            String output = readAll(process.getInputStream());
            int code = process.waitFor();
            return new Result(code, output);
        } catch (Throwable t) {
            return new Result(-1, t.toString());
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static Result execShizuku(String command) {
        if (!isShizukuAvailable()) {
            return new Result(ERR_NOT_RUNNING, "");
        }
        if (!hasShizukuPermission()) {
            return new Result(ERR_NO_PERMISSION, "");
        }
        try {
            IShizukuService service = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            IRemoteProcess process = service.newProcess(
                    new String[]{"sh", "-c", command + " 2>&1"}, null, null);
            ParcelFileDescriptor descriptor = process.getInputStream();
            InputStream input = new FileInputStream(descriptor.getFileDescriptor());
            String output = readAll(input);
            input.close();
            descriptor.close();
            int code = process.waitFor();
            return new Result(code, output);
        } catch (Throwable t) {
            return new Result(-1, t.toString());
        }
    }

    public static boolean checkRoot() {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            String output = readAll(process.getInputStream());
            int code = process.waitFor();
            return code == 0 && output.contains("uid=0");
        } catch (Throwable t) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static String readAll(InputStream input) throws java.io.IOException {
        if (input == null) {
            return "";
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int count;
        while ((count = input.read(chunk)) != -1) {
            buffer.write(chunk, 0, count);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
}
