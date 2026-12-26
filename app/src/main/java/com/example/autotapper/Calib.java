package com.example.autotapper;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class Calib {

    private static final String PREFS_NAME = "calib";
    private static final String KEY_SCR_W = "scr_w";
    private static final String KEY_SCR_H = "scr_h";

    public enum Item {
        LOBBY_BATTLE("大厅·战斗按钮", true, 0.0898f, 0.8386f,
                "在村庄大厅界面，点击左下角「战斗」按钮"),
        SEARCH("搜索对手按钮", true, 0.1641f, 0.7325f,
                "打开「战斗」面板后，点击左侧常规战的「搜索对手」按钮"),
        ATTACK("军队页·进攻按钮", true, 0.8223f, 0.9023f,
                "点「搜索对手」后弹出的军队页面中，点右下角绿色「进攻！」按钮"),
        BATTLE_NEXT("战斗·下一个按钮", true, 0.8789f, 0.7006f,
                "侦察阶段点击右下角「下一个」（用于识别进入战场及搜大鱼时跳过对手）"),
        TROOP_FIRST("普通兵·第一格", false, 0.1416f, 0.8917f,
                "战斗界面中，点击底部普通兵种最左侧第 1 个图标"),
        TROOP_LAST("普通兵·最后一格(英雄前)", false, 0.4004f, 0.8917f,
                "战斗界面中，点击英雄左侧最后一个普通兵/攻城机器图标"),
        HERO_FIRST("英雄栏·第一格", false, 0.4658f, 0.8917f,
                "战斗界面中，点击底部第一个英雄图标（如野蛮人之王）"),
        HERO_LAST("英雄栏·最后一格", false, 0.6602f, 0.8917f,
                "战斗界面中，点击底部最后一个英雄图标（如飞盾战神）"),
        DEPLOY_1("投放点1", false, 0.1025f, 0.541f,
                "战斗界面中，点地图边缘空白草地作为投放点 1（避开结束战斗/下一个）"),
        DEPLOY_2("投放点2", false, 0.127f, 0.456f,
                "战斗界面中，点地图边缘空白草地作为投放点 2"),
        DEPLOY_3("投放点3", false, 0.894f, 0.531f,
                "战斗界面中，点地图边缘空白草地作为投放点 3"),
        DEPLOY_4("投放点4", false, 0.86f, 0.47f,
                "战斗界面中，点地图边缘空白草地作为投放点 4"),
        RETURN("回营按钮", true, 0.493f, 0.86f,
                "战斗结束结算界面，点击底部绿色「回营」按钮"),
        BUILD("建造按钮", false, 0.9082f, 0.8705f,
                "在村庄大厅界面，点击右下角「建造」按钮"),
        WALL_ENTRY("城墙图标模板(自动翻找用)", true, 0.7207f, 0.6157f,
                "打开建造菜单并滑到城墙，点最下面那行城墙左侧的方块图标（只记录图标样式，运行时会自动往下翻找，不怕位置变化）"),
        UPGRADE_GOLD("城墙·金币升级按钮", true, 0.252f, 0.855f,
                "选中一块城墙后，点下方金币「升级」按钮（不是升级更多/圣水/戒指）"),
        UPGRADE_ELIXIR("城墙·圣水升级按钮(可选)", true, 0.3438f, 0.8599f,
                "选中一块城墙后，点中间紫色圣水「升级」按钮（不要点蓝色戒指；不校准也会按金币按钮自动偏移定位）"),
        CONFIRM("确认框·确定", true, 0.6035f, 0.6433f,
                "手动点一次城墙「升级」弹出确认框后，点「确定」"),
        CANCEL("确认框·取消(仅识别)", true, 0.4102f, 0.6433f,
                "在「升级城墙」确认框界面点「取消」（仅识别，校准后请手动点取消关闭）"),
        GOLD_BAR("金币数字(建造菜单打开时)", false, 0.71f, 0.042f,
                "打开建造菜单后，点右上角第一行金币数字区域"),
        ELIXIR_BAR("圣水数字(建造菜单打开时,可选)", false, 0.71f, 0.112f,
                "打开建造菜单后，点右上角第二行紫色圣水数字区域（不校准会自动取金币数字下方位置）"),
        MENU_CLOSE("建造菜单·关闭X", false, 0.968f, 0.038f,
                "打开建造菜单后，点右上角红色关闭「X」按钮");

        public final String label;
        public final boolean hasPatch;
        public final float defX;
        public final float defY;
        public final String hint;

        Item(String label, boolean hasPatch, float defX, float defY, String hint) {
            this.label = label;
            this.hasPatch = hasPatch;
            this.defX = defX;
            this.defY = defY;
            this.hint = hint;
        }
    }

    public static class Patch {
        public final int[] px;
        public final int w;
        public final int h;

        public Patch(int[] px, int w, int h) {
            this.px = px;
            this.w = w;
            this.h = h;
        }
    }

    private static final Map<Item, Patch> CACHE = new EnumMap<>(Item.class);

    public static int patchSide(Item item, int scrW, int scrH) {
        int minDim = Math.min(scrW, scrH);
        double ratio = (item == Item.WALL_ENTRY) ? 0.10 : 0.08;
        return Math.max(16, (int) Math.round(ratio * minDim));
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static File patchFile(Context ctx, Item item) {
        return new File(ctx.getFilesDir(), "tpl_" + item.name() + ".png");
    }

    public static int[] point(Context ctx, Item item, int w, int h) {
        SharedPreferences p = prefs(ctx);
        float fx = p.getFloat(item.name() + "_x", item.defX);
        float fy = p.getFloat(item.name() + "_y", item.defY);
        int x = Math.max(0, Math.min(w - 1, Math.round(fx * w)));
        int y = Math.max(0, Math.min(h - 1, Math.round(fy * h)));
        return new int[]{x, y};
    }

    public static int[] elixirUpgradePoint(Context ctx, int w, int h) {
        if (hasPoint(ctx, Item.UPGRADE_ELIXIR)) {
            return point(ctx, Item.UPGRADE_ELIXIR, w, h);
        }
        int[] gold = point(ctx, Item.UPGRADE_GOLD, w, h);
        int ex = Math.max(0, Math.min(w - 1, gold[0] + Math.round(0.0918f * w)));
        return new int[]{ex, gold[1]};
    }

    public static int[] elixirBarPoint(Context ctx, int w, int h) {
        if (hasPoint(ctx, Item.ELIXIR_BAR)) {
            return point(ctx, Item.ELIXIR_BAR, w, h);
        }
        int[] gold = point(ctx, Item.GOLD_BAR, w, h);
        int ey = Math.max(0, Math.min(h - 1, gold[1] + Math.round(0.070f * h)));
        return new int[]{gold[0], ey};
    }

    public static boolean hasPoint(Context ctx, Item item) {
        return prefs(ctx).contains(item.name() + "_x");
    }

    public static boolean hasPatch(Context ctx, Item item) {
        return patchFile(ctx, item).exists();
    }

    public static boolean isCalibrated(Context ctx, Item item) {
        if (item.hasPatch) {
            return hasPoint(ctx, item) && hasPatch(ctx, item);
        }
        return hasPoint(ctx, item);
    }

    public static void savePoint(Context ctx, Item item, float fx, float fy, int scrW, int scrH) {
        prefs(ctx).edit()
                .putFloat(item.name() + "_x", fx)
                .putFloat(item.name() + "_y", fy)
                .putInt(KEY_SCR_W, scrW)
                .putInt(KEY_SCR_H, scrH)
                .apply();
    }

    public static int[] getSavedScreenSize(Context ctx) {
        SharedPreferences p = prefs(ctx);
        return new int[]{p.getInt(KEY_SCR_W, 0), p.getInt(KEY_SCR_H, 0)};
    }

    public static boolean savePatch(Context ctx, Item item, Bitmap bmp) {
        if (bmp == null) {
            return false;
        }
        File f = patchFile(ctx, item);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            boolean ok = bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.flush();
            if (ok) {
                int w = bmp.getWidth();
                int h = bmp.getHeight();
                int[] px = new int[w * h];
                bmp.getPixels(px, 0, w, 0, 0, w, h);
                synchronized (CACHE) {
                    CACHE.put(item, new Patch(px, w, h));
                }
            }
            return ok;
        } catch (IOException e) {
            return false;
        }
    }

    public static Patch loadPatch(Context ctx, Item item) {
        synchronized (CACHE) {
            Patch cached = CACHE.get(item);
            if (cached != null) {
                return cached;
            }
        }
        File f = patchFile(ctx, item);
        if (!f.exists()) {
            return null;
        }
        Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (bmp == null) {
            return null;
        }
        try {
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, 0, 0, w, h);
            Patch patch = new Patch(px, w, h);
            synchronized (CACHE) {
                CACHE.put(item, patch);
            }
            return patch;
        } finally {
            bmp.recycle();
        }
    }

    public static void clearCache() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    public static void clearAll(Context ctx) {
        prefs(ctx).edit().clear().apply();
        synchronized (CACHE) {
            CACHE.clear();
        }
        for (Item item : Item.values()) {
            File f = patchFile(ctx, item);
            if (f.exists()) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }

    public static List<Item> missingRequired(Context ctx, boolean includeWalls) {
        List<Item> missing = new ArrayList<>();
        Item[] battleReq = new Item[]{
                Item.LOBBY_BATTLE,
                Item.SEARCH,
                Item.ATTACK,
                Item.BATTLE_NEXT,
                Item.RETURN
        };
        for (Item item : battleReq) {
            if (!hasPatch(ctx, item)) {
                missing.add(item);
            }
        }
        if (includeWalls) {
            Item[] wallReq = new Item[]{
                    Item.WALL_ENTRY,
                    Item.UPGRADE_GOLD,
                    Item.CONFIRM,
                    Item.CANCEL
            };
            for (Item item : wallReq) {
                if (!hasPatch(ctx, item)) {
                    missing.add(item);
                }
            }
        }
        return missing;
    }
}
