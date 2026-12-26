package com.example.autotapper;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class BackupManager {

    private static final String ENTRY_CFG = "cfg.properties";
    private static final String ENTRY_CALIB = "calib.properties";
    private static final String ENTRY_PLAYBOOK = "playbook.properties";
    private static final String CALIB_PREFS = "calib";

    public static int exportToUri(Context ctx, Uri uri) throws IOException {
        OutputStream rawOut = ctx.getContentResolver().openOutputStream(uri);
        if (rawOut == null) {
            throw new IOException("无法打开目标文件进行写入");
        }
        int patchCount = 0;
        try (ZipOutputStream zos = new ZipOutputStream(rawOut)) {
            writePrefsEntry(zos, ENTRY_CFG, ctx.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE));
            writePrefsEntry(zos, ENTRY_CALIB, ctx.getSharedPreferences(CALIB_PREFS, Context.MODE_PRIVATE));
            writePrefsEntry(zos, ENTRY_PLAYBOOK, ctx.getSharedPreferences(Playbook.PREFS_NAME, Context.MODE_PRIVATE));

            File filesDir = ctx.getFilesDir();
            File[] files = filesDir.listFiles();
            if (files != null) {
                byte[] buf = new byte[8192];
                for (File f : files) {
                    String name = f.getName();
                    if (f.isFile() && name.startsWith("tpl_") && name.endsWith(".png")) {
                        zos.putNextEntry(new ZipEntry(name));
                        try (FileInputStream fis = new FileInputStream(f)) {
                            int n;
                            while ((n = fis.read(buf)) > 0) {
                                zos.write(buf, 0, n);
                            }
                        }
                        zos.closeEntry();
                        patchCount++;
                    }
                }
            }
            zos.finish();
        }
        return patchCount;
    }

    public static int importFromUri(Context ctx, Uri uri) throws IOException {
        InputStream rawIn = ctx.getContentResolver().openInputStream(uri);
        if (rawIn == null) {
            throw new IOException("无法打开所选备份文件");
        }

        boolean foundAnyPrefs = false;
        int patchCount = 0;

        // 先删除旧模板，避免残留脏数据
        File filesDir = ctx.getFilesDir();
        File[] existing = filesDir.listFiles();

        byte[] cfgBytes = null;
        byte[] calibBytes = null;
        byte[] playbookBytes = null;

        // 第一遍校验并读取到内存（或直接写临时），确保无效文件不会破坏现有配置
        java.util.LinkedHashMap<String, byte[]> patches = new java.util.LinkedHashMap<>();
        try (ZipInputStream zis = new ZipInputStream(rawIn)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    zis.closeEntry();
                    continue;
                }
                String name = entry.getName();
                if (ENTRY_CFG.equals(name)) {
                    cfgBytes = readAllBytes(zis);
                    foundAnyPrefs = true;
                } else if (ENTRY_CALIB.equals(name)) {
                    calibBytes = readAllBytes(zis);
                    foundAnyPrefs = true;
                } else if (ENTRY_PLAYBOOK.equals(name)) {
                    playbookBytes = readAllBytes(zis);
                } else if (isSafeTemplateName(name)) {
                    patches.put(name, readAllBytes(zis));
                }
                zis.closeEntry();
            }
        }

        if (!foundAnyPrefs) {
            throw new IOException("不是有效的自动助手备份文件（缺少配置数据）");
        }

        if (cfgBytes != null) {
            restorePrefs(ctx.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE), cfgBytes);
        }
        if (calibBytes != null) {
            restorePrefs(ctx.getSharedPreferences(CALIB_PREFS, Context.MODE_PRIVATE), calibBytes);
        }
        if (playbookBytes != null) {
            restorePrefs(ctx.getSharedPreferences(Playbook.PREFS_NAME, Context.MODE_PRIVATE), playbookBytes);
        }

        if (existing != null) {
            for (File f : existing) {
                if (f.isFile() && isSafeTemplateName(f.getName())) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        }

        for (Map.Entry<String, byte[]> e : patches.entrySet()) {
            File out = new File(filesDir, e.getKey());
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(e.getValue());
            }
            patchCount++;
        }

        Calib.clearCache();
        return patchCount;
    }

    private static boolean isSafeTemplateName(String name) {
        return name != null
                && !name.contains("/")
                && !name.contains("\\")
                && !name.contains("..")
                && name.startsWith("tpl_")
                && name.endsWith(".png");
    }

    private static void writePrefsEntry(ZipOutputStream zos, String entryName, SharedPreferences prefs) throws IOException {
        Properties props = new Properties();
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (v instanceof String) {
                props.setProperty(k, "S:" + v);
            } else if (v instanceof Integer) {
                props.setProperty(k, "I:" + v);
            } else if (v instanceof Boolean) {
                props.setProperty(k, "B:" + v);
            } else if (v instanceof Float) {
                props.setProperty(k, "F:" + v);
            } else if (v instanceof Long) {
                props.setProperty(k, "L:" + v);
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (OutputStreamWriter writer = new OutputStreamWriter(baos, StandardCharsets.UTF_8)) {
            props.store(writer, "AutoTapper Backup");
        }

        zos.putNextEntry(new ZipEntry(entryName));
        zos.write(baos.toByteArray());
        zos.closeEntry();
    }

    private static void restorePrefs(SharedPreferences prefs, byte[] data) throws IOException {
        Properties props = new Properties();
        String text = new String(data, StandardCharsets.UTF_8);
        try (StringReader reader = new StringReader(text)) {
            props.load(reader);
        }

        SharedPreferences.Editor editor = prefs.edit().clear();
        for (String key : props.stringPropertyNames()) {
            String val = props.getProperty(key);
            if (val == null || val.length() < 2 || val.charAt(1) != ':') {
                continue;
            }
            char type = val.charAt(0);
            String payload = val.substring(2);
            try {
                switch (type) {
                    case 'S':
                        editor.putString(key, payload);
                        break;
                    case 'I':
                        editor.putInt(key, Integer.parseInt(payload));
                        break;
                    case 'B':
                        editor.putBoolean(key, Boolean.parseBoolean(payload));
                        break;
                    case 'F':
                        editor.putFloat(key, Float.parseFloat(payload));
                        break;
                    case 'L':
                        editor.putLong(key, Long.parseLong(payload));
                        break;
                    default:
                        break;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        editor.commit();
    }

    private static byte[] readAllBytes(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) {
            baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }
}
