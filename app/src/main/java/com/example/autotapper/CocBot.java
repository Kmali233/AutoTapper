package com.example.autotapper;

import android.util.Log;

import java.util.Random;

public class CocBot {

    private static final String TAG = "CocBot";

    public static final double MATCH = 30.0;
    public static final double WALL_MATCH = 24.0;

    public static class Config {
        public final int battles;
        public final boolean walls;
        public final int maxWalls;
        public final int troopSlots;
        public final int troopTimeSec;
        public final int heroSlots;
        public final int heroSkillDelaySec;
        public final int battleWaitSec;
        public final boolean lootFilter;
        public final int minLoot;
        public final int maxSkips;
        public final boolean usePlaybook;
        public final boolean playbookSweep;

        public Config(int battles, boolean walls, int maxWalls,
                      int troopSlots, int troopTimeSec,
                      int heroSlots, int heroSkillDelaySec,
                      int battleWaitSec,
                      boolean lootFilter, int minLoot, int maxSkips,
                      boolean usePlaybook, boolean playbookSweep) {
            this.battles = Math.max(1, battles);
            this.walls = walls;
            this.maxWalls = Math.max(0, maxWalls);
            this.troopSlots = Math.max(1, troopSlots);
            this.troopTimeSec = Math.max(3, troopTimeSec);
            this.heroSlots = Math.max(0, heroSlots);
            this.heroSkillDelaySec = Math.max(1, heroSkillDelaySec);
            this.battleWaitSec = Math.max(10, battleWaitSec);
            this.lootFilter = lootFilter;
            this.minLoot = Math.max(0, minLoot);
            this.maxSkips = Math.max(0, maxSkips);
            this.usePlaybook = usePlaybook;
            this.playbookSweep = playbookSweep;
        }
    }

    private final AutoService svc;
    private final Config cfg;
    private final Random random = new Random();
    private String stopMessage = null;

    public CocBot(AutoService svc, Config cfg) {
        this.svc = svc;
        this.cfg = cfg;
    }

    public String getStopMessage() {
        return stopMessage;
    }

    public void run() {
        while (svc.isRunning()) {
            for (int r = 1; r <= cfg.battles && svc.isRunning(); r++) {
                if (!doBattle(r)) {
                    return;
                }
            }
            if (cfg.walls && cfg.maxWalls > 0 && svc.isRunning()) {
                if (!doWalls()) {
                    return;
                }
            }
        }
    }

    private boolean doBattle(int round) {
        String prefix = "战斗 " + round + "/" + cfg.battles + "：";

        svc.setStatus(prefix + "确认大厅");
        if (!ensureLobby()) {
            return false;
        }
        humanSleep(300, 800);
        if (!svc.isRunning()) return false;

        svc.setStatus(prefix + "点击战斗");
        tapItem(Calib.Item.LOBBY_BATTLE);

        if (!waitFor(Calib.Item.SEARCH, 5500, 800)) {
            // 若刚完成 5 星胜利奖励，点左下角宝箱可能先弹领奖或需再点一次进入战斗面板
            if (!svc.isRunning()) return false;
            svc.setStatus(prefix + "补点战斗按钮");
            tapItem(Calib.Item.LOBBY_BATTLE);
            if (!waitFor(Calib.Item.SEARCH, 7000, 800)) {
                fail("未识别到搜索对手按钮，已停止");
                return false;
            }
        }
        humanSleep(300, 800);
        if (!svc.isRunning()) return false;

        svc.setStatus(prefix + "搜索对手");
        tapItem(Calib.Item.SEARCH);

        svc.setStatus(prefix + "等待军队页");
        if (!waitFor(Calib.Item.ATTACK, 8000, 800)) {
            fail("未识别到军队页「进攻」按钮，已停止");
            return false;
        }
        humanSleep(300, 800);
        if (!svc.isRunning()) return false;

        svc.setStatus(prefix + "点击进攻");
        tapItem(Calib.Item.ATTACK);

        if (!waitFor(Calib.Item.BATTLE_NEXT, 60000, 1500)) {
            fail("未进入战斗（弹窗/部队未就绪？）");
            return false;
        }

        // 搜大鱼战利品筛选：金币或圣水任一项达标才进攻，否则点「下一个」继续搜
        if (cfg.lootFilter && cfg.minLoot > 0) {
            int skips = 0;
            int prevGold = -2;
            int prevElixir = -2;
            int sameCount = 0;

            while (svc.isRunning()) {
                svc.sleepMs(650);
                if (!svc.isRunning()) return false;

                AutoService.Shot lootShot = svc.captureSync();
                if (lootShot == null) {
                    break;
                }
                int[] loot = LootReader.readLoot(lootShot.px, lootShot.w, lootShot.h);
                if (loot[0] < 0 && loot[1] < 0) {
                    svc.sleepMs(500);
                    if (!svc.isRunning()) return false;
                    lootShot = svc.captureSync();
                    if (lootShot != null) {
                        loot = LootReader.readLoot(lootShot.px, lootShot.w, lootShot.h);
                    }
                }

                int gold = loot[0];
                int elixir = loot[1];
                Log.i(TAG, "Scout #" + (skips + 1) + " gold=" + gold + " elixir=" + elixir + " min=" + cfg.minLoot);

                if (gold < 0 && elixir < 0) {
                    svc.setStatus(prefix + "未读到战利品，直接进攻");
                    break;
                }

                String lootDesc = "金" + (Math.max(0, gold) / 10000) + "万 水" + (Math.max(0, elixir) / 10000) + "万";
                if (gold >= cfg.minLoot || elixir >= cfg.minLoot) {
                    svc.setStatus(prefix + "大鱼！" + lootDesc);
                    break;
                }

                if (gold == prevGold && elixir == prevElixir) {
                    sameCount++;
                    if (sameCount >= 3) {
                        svc.setStatus(prefix + "搜索未切换，直接进攻");
                        break;
                    }
                } else {
                    sameCount = 0;
                    prevGold = gold;
                    prevElixir = elixir;
                }

                if (skips >= cfg.maxSkips) {
                    svc.setStatus(prefix + "连跳达上限，" + lootDesc + "开打");
                    break;
                }

                skips++;
                svc.setStatus(prefix + "跳" + skips + "：" + lootDesc);
                tapItem(Calib.Item.BATTLE_NEXT);
                svc.sleepMs(1800);
                if (!svc.isRunning()) return false;
                if (!waitFor(Calib.Item.BATTLE_NEXT, 45000, 1000)) {
                    fail("点「下一个」后未搜到对手，已停止");
                    return false;
                }
            }
        }

        humanSleep(800, 1400);
        if (!svc.isRunning()) return false;

        // 先双指捏合缩小两次，把地图视野拉到最大，避免放兵时超出可放区域
        svc.setStatus(prefix + "双指缩小视野");
        svc.pinchZoomOut();
        svc.sleepMs(350);
        if (!svc.isRunning()) return false;
        svc.pinchZoomOut();
        svc.sleepMs(500);
        if (!svc.isRunning()) return false;

        int[] scr = svc.getScreenSize();
        int[] troopFirst = Calib.point(svc, Calib.Item.TROOP_FIRST, scr[0], scr[1]);
        int[] troopLast = Calib.point(svc, Calib.Item.TROOP_LAST, scr[0], scr[1]);
        int[][] deploys = new int[][]{
                Calib.point(svc, Calib.Item.DEPLOY_1, scr[0], scr[1]),
                Calib.point(svc, Calib.Item.DEPLOY_2, scr[0], scr[1]),
                Calib.point(svc, Calib.Item.DEPLOY_3, scr[0], scr[1]),
                Calib.point(svc, Calib.Item.DEPLOY_4, scr[0], scr[1])
        };

        int k = cfg.troopSlots;
        int slotSide = Math.max(16, Math.round(0.08f * Math.min(scr[0], scr[1])));
        boolean battleAlreadyEnded = false;

        java.util.List<Playbook.Action> customPlan = cfg.usePlaybook ? Playbook.load(svc) : null;
        if (customPlan != null && !customPlan.isEmpty()) {
            // 按用户自定义战术板编排回放
            battleAlreadyEnded = runPlaybook(customPlan, scr, prefix);
            if (!svc.isRunning()) return false;

            // 可选：回放完后扫一遍普通兵格，若有落点踩红区导致的余兵自动补放
            if (!battleAlreadyEnded && cfg.playbookSweep) {
                long sweepDeadline = System.currentTimeMillis() + 15000L;
                svc.setStatus(prefix + "战术补漏检测");
                AutoService.Shot checkShot = svc.captureSync();
                if (checkShot != null) {
                    if (isReturnShot(checkShot)) {
                        battleAlreadyEnded = true;
                    } else {
                        for (int i = 0; i < k && svc.isRunning(); i++) {
                            if (System.currentTimeMillis() >= sweepDeadline - 350L) break;
                            int[] slot = lerpPoint(troopFirst, troopLast, i, k);
                            int sx = Math.round((float) slot[0] * checkShot.w / Math.max(1, scr[0]));
                            int sy = Math.round((float) slot[1] * checkShot.h / Math.max(1, scr[1]));
                            int[] card = ImageMatcher.crop(checkShot.px, checkShot.w, checkShot.h, sx, sy, slotSide);
                            if (ImageMatcher.avgSaturation(card) >= 18.0) {
                                svc.setStatus(prefix + "补放余兵 " + (i + 1) + "/" + k);
                                if (deployTroopSlot(i, slot, deploys, scr, slotSide, sweepDeadline, 4)) {
                                    battleAlreadyEnded = true;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // 默认自动放兵：普通兵多指连放 + 余兵补放 + 独立英雄栏两次点击
            svc.setStatus(prefix + "多指投放兵种");
            long troopDeadline = System.currentTimeMillis() + cfg.troopTimeSec * 1000L;

            for (int i = 0; i < k && svc.isRunning(); i++) {
                if (System.currentTimeMillis() >= troopDeadline - 350L) {
                    break;
                }
                int[] slot = lerpPoint(troopFirst, troopLast, i, k);
                svc.setStatus(prefix + "连放兵 " + (i + 1) + "/" + k);
                if (deployTroopSlot(i, slot, deploys, scr, slotSide, troopDeadline, 5)) {
                    battleAlreadyEnded = true;
                    break;
                }
            }
            if (!svc.isRunning()) return false;

            if (!battleAlreadyEnded && System.currentTimeMillis() < troopDeadline - 450L) {
                svc.setStatus(prefix + "检测余兵补放");
                AutoService.Shot checkShot = svc.captureSync();
                if (checkShot != null) {
                    if (isReturnShot(checkShot)) {
                        battleAlreadyEnded = true;
                    } else {
                        for (int i = 0; i < k && svc.isRunning(); i++) {
                            if (System.currentTimeMillis() >= troopDeadline - 350L) {
                                break;
                            }
                            int[] slot = lerpPoint(troopFirst, troopLast, i, k);
                            int sx = Math.round((float) slot[0] * checkShot.w / Math.max(1, scr[0]));
                            int sy = Math.round((float) slot[1] * checkShot.h / Math.max(1, scr[1]));
                            int[] card = ImageMatcher.crop(checkShot.px, checkShot.w, checkShot.h, sx, sy, slotSide);
                            if (ImageMatcher.avgSaturation(card) >= 18.0) {
                                svc.setStatus(prefix + "补放余兵 " + (i + 1) + "/" + k);
                                if (deployTroopSlot(i, slot, deploys, scr, slotSide, troopDeadline, 4)) {
                                    battleAlreadyEnded = true;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
            if (!svc.isRunning()) return false;

            // 英雄栏（每个英雄只操作两次：第 1 次点选放下，等几秒后第 2 次点头像开技能）
            if (!battleAlreadyEnded && cfg.heroSlots > 0) {
                int[] heroFirst = Calib.point(svc, Calib.Item.HERO_FIRST, scr[0], scr[1]);
                int[] heroLast = Calib.point(svc, Calib.Item.HERO_LAST, scr[0], scr[1]);
                int hCount = cfg.heroSlots;

                svc.setStatus(prefix + "放下英雄");
                for (int h = 0; h < hCount && svc.isRunning(); h++) {
                    int[] heroSlot = lerpPoint(heroFirst, heroLast, h, hCount);
                    svc.tap(heroSlot[0], heroSlot[1]);
                    svc.sleepMs(180);
                    if (!svc.isRunning()) return false;

                    int[] dp = deploys[h % deploys.length];
                    int dx = clamp(dp[0] + random.nextInt(21) - 10, 0, scr[0] - 1);
                    int dy = clamp(dp[1] + random.nextInt(21) - 10, 0, scr[1] - 1);
                    svc.tap(dx, dy);
                    svc.sleepMs(180);
                }
                if (!svc.isRunning()) return false;

                svc.setStatus(prefix + "等待开技能");
                svc.sleepMs(cfg.heroSkillDelaySec * 1000L);
                if (!svc.isRunning()) return false;

                AutoService.Shot preSkillShot = svc.captureSync();
                if (preSkillShot != null && isReturnShot(preSkillShot)) {
                    battleAlreadyEnded = true;
                } else {
                    svc.setStatus(prefix + "释放英雄技能");
                    for (int h = 0; h < hCount && svc.isRunning(); h++) {
                        int[] heroSlot = lerpPoint(heroFirst, heroLast, h, hCount);
                        svc.tap(heroSlot[0], heroSlot[1]);
                        svc.sleepMs(220);
                    }
                }
            }
        }
        if (!svc.isRunning()) return false;

        // 等待结算界面（「回营」或「领取奖励」绿色按钮）
        svc.setStatus(prefix + "等待结束");
        if (!battleAlreadyEnded && !waitForReturn(cfg.battleWaitSec * 1000L, 2000)) {
            fail("等待战斗结束超时，已停止");
            return false;
        }
        humanSleep(1000, 1800);
        if (!svc.isRunning()) return false;

        svc.setStatus(prefix + "点击回营/领奖");
        tapItem(Calib.Item.RETURN);

        if (!returnToLobbyAfterEnd(prefix)) {
            fail("回营/领奖后未识别到大厅，已停止");
            return false;
        }
        return true;
    }

    private boolean doWalls() {
        svc.setStatus("升级城墙：确认大厅");
        if (!ensureLobby()) {
            return false;
        }
        humanSleep(300, 800);
        if (!svc.isRunning()) return false;

        svc.setStatus("升级城墙：打开建造菜单");
        tapItem(Calib.Item.BUILD);
        svc.sleepMs(2000);
        if (!svc.isRunning()) return false;

        svc.setStatus("升级城墙：寻找城墙");
        int[] entry = findEntry();
        if (entry == null) {
            if (svc.isRunning()) {
                svc.setStatus("未找到城墙条目（可能该等级已升完，请重新校准）");
                tapItem(Calib.Item.MENU_CLOSE);
                svc.sleepMs(1000);
                return ensureLobby();
            }
            return false;
        }

        int count = 0;
        boolean goldExhausted = false;
        boolean elixirExhausted = false;

        while (count < cfg.maxWalls && svc.isRunning() && !(goldExhausted && elixirExhausted)) {
            svc.setStatus("升级城墙 第" + (count + 1) + "面");
            svc.tap(entry[0], entry[1]);
            svc.sleepMs(1500);
            if (!svc.isRunning()) return false;

            AutoService.Shot shot = svc.captureSync();
            if (shot == null) {
                fail("截图失败，已停止");
                return false;
            }

            // 确认当前确实已选中城墙并弹出底部升级栏（放宽至 42 以兼容价格变红后的按钮）
            double goldScore = matchScore(shot, Calib.Item.UPGRADE_GOLD);
            double elixirScore = Calib.hasPatch(svc, Calib.Item.UPGRADE_ELIXIR)
                    ? matchScore(shot, Calib.Item.UPGRADE_ELIXIR) : 255.0;
            if (goldScore > 42.0 && elixirScore > 42.0) {
                Log.i(TAG, "Wall action bar not recognized: goldScore=" + goldScore + " elixirScore=" + elixirScore);
                svc.setStatus("未识别到城墙升级栏");
                break;
            }

            int upgSide = Calib.patchSide(Calib.Item.UPGRADE_GOLD, shot.w, shot.h);
            int[] goldBtnPt = Calib.point(svc, Calib.Item.UPGRADE_GOLD, shot.w, shot.h);
            int[] elixirBtnPt = Calib.elixirUpgradePoint(svc, shot.w, shot.h);

            // 优先试金币；金币价格变红或已用完时改试圣水
            if (!goldExhausted) {
                double goldRed = maxButtonRedRatio(shot, goldBtnPt, upgSide);
                if (goldRed >= 0.025) {
                    Log.i(TAG, "Gold insufficient (red=" + goldRed + "), switching to elixir");
                    goldExhausted = true;
                }
            }
            if (goldExhausted && !elixirExhausted) {
                double elixirRed = maxButtonRedRatio(shot, elixirBtnPt, upgSide);
                if (elixirRed >= 0.025) {
                    Log.i(TAG, "Elixir also insufficient (red=" + elixirRed + ")");
                    elixirExhausted = true;
                }
            }

            if (goldExhausted && elixirExhausted) {
                svc.setStatus("金币和圣水均不足");
                break;
            }

            boolean useGold = !goldExhausted;
            String resName = useGold ? "金币" : "圣水";
            int[] targetBtnPt = useGold ? goldBtnPt : elixirBtnPt;
            svc.setStatus("升墙 第" + (count + 1) + "面(" + resName + ")");

            svc.tap(targetBtnPt[0], targetBtnPt[1]);
            svc.sleepMs(1200);
            if (!svc.isRunning()) return false;

            AutoService.Shot dlgShot = svc.captureSync();
            if (dlgShot == null) {
                fail("截图失败，已停止");
                return false;
            }

            // 严禁盲点确定：必须同时识别到「确定」和「取消」
            if (!matchesNow(dlgShot, Calib.Item.CONFIRM) || !matchesNow(dlgShot, Calib.Item.CANCEL)) {
                Log.w(TAG, "Confirm dialog not verified for " + resName + "! Pressing back.");
                svc.back();
                svc.sleepMs(800);
                if (useGold) {
                    goldExhausted = true;
                    svc.setStatus("金币升级无确认框，改试圣水");
                    continue;
                } else {
                    elixirExhausted = true;
                    svc.setStatus("圣水升级无确认框，已取消");
                    break;
                }
            }

            int[] resBarPt = useGold
                    ? Calib.point(svc, Calib.Item.GOLD_BAR, dlgShot.w, dlgShot.h)
                    : Calib.elixirBarPoint(svc, dlgShot.w, dlgShot.h);
            int barSide = Calib.patchSide(Calib.Item.GOLD_BAR, dlgShot.w, dlgShot.h);
            int[] resBefore = ImageMatcher.crop(dlgShot.px, dlgShot.w, dlgShot.h, resBarPt[0], resBarPt[1], barSide);

            int[] confirmPt = Calib.point(svc, Calib.Item.CONFIRM, dlgShot.w, dlgShot.h);
            svc.tap(confirmPt[0], confirmPt[1]);
            svc.sleepMs(1500);
            if (!svc.isRunning()) return false;

            AutoService.Shot afterShot = svc.captureSync();
            if (afterShot == null) {
                fail("截图失败，已停止");
                return false;
            }
            int[] resAfter = ImageMatcher.crop(afterShot.px, afterShot.w, afterShot.h, resBarPt[0], resBarPt[1], barSide);
            double resDiff = ImageMatcher.regionDiff(resBefore, resAfter);
            Log.i(TAG, "Wall #" + (count + 1) + " (" + resName + ") resDiff=" + resDiff);
            if (resDiff < 6.0) {
                if (useGold) {
                    goldExhausted = true;
                    svc.setStatus("金币未扣除，改试圣水");
                } else {
                    elixirExhausted = true;
                    svc.setStatus("圣水未扣除，停止升级");
                    break;
                }
            } else {
                count++;
            }

            int[] nextEntry = findEntryInShot(afterShot);
            if (nextEntry == null) {
                nextEntry = findEntry();
            }
            if (nextEntry == null) {
                break;
            }
            entry = nextEntry;
        }

        if (!svc.isRunning()) return false;
        humanSleep(300, 600);
        tapItem(Calib.Item.MENU_CLOSE);
        svc.sleepMs(1000);
        return ensureLobby();
    }

    private boolean ensureLobby() {
        if (waitForLobby(15000, 1000)) {
            return true;
        }
        if (!svc.isRunning()) {
            return false;
        }
        AutoService.Shot shot = svc.captureSync();
        if (shot != null && isReturnShot(shot)) {
            svc.setStatus("检测到结算页，点击回营/领奖");
            tapItem(Calib.Item.RETURN);
            if (returnToLobbyAfterEnd("")) {
                return true;
            }
        }
        fail("未识别到大厅，已停止");
        return false;
    }

    private boolean isReturnShot(AutoService.Shot shot) {
        if (shot == null) {
            return false;
        }
        if (matchesNow(shot, Calib.Item.RETURN)) {
            return true;
        }
        // 兼容结算页底部按钮变成「📦 领取奖励」：底部居中亮草绿色按钮占比显著（0.66~0.77 vs 其他界面 <= 0.14）
        int[] pt = Calib.point(svc, Calib.Item.RETURN, shot.w, shot.h);
        int rw = Math.max(30, Math.round(0.14f * shot.w));
        int rh = Math.max(20, Math.round(0.09f * shot.h));
        double gr = ImageMatcher.limeGreenRatio(shot.px, shot.w, shot.h, pt[0], pt[1], rw, rh);
        Log.d(TAG, "isReturnShot limeGreen fallback gr=" + gr);
        return gr >= 0.35;
    }

    private boolean waitForReturn(long timeoutMs, long pollMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (svc.isRunning()) {
            AutoService.Shot shot = svc.captureSync();
            if (isReturnShot(shot)) {
                return true;
            }
            if (System.currentTimeMillis() >= deadline) {
                break;
            }
            svc.sleepMs(pollMs);
        }
        return false;
    }

    /**
     * 点击「回营」或「领取奖励」后等待返回大厅；若触发宝箱开箱动画则自动轻点屏幕中央领奖并继续回营。
     */
    private boolean returnToLobbyAfterEnd(String prefix) {
        if (waitForLobby(8000, 1000)) {
            return true;
        }
        int[] scr = svc.getScreenSize();
        for (int tries = 0; tries < 8 && svc.isRunning(); tries++) {
            AutoService.Shot shot = svc.captureSync();
            if (isLobbyShot(shot)) {
                return true;
            }
            if (isReturnShot(shot)) {
                svc.setStatus(prefix + "再次点击回营");
                tapItem(Calib.Item.RETURN);
            } else {
                svc.setStatus(prefix + "领取宝箱奖励(" + (tries + 1) + ")");
                svc.tap(Math.round(0.50f * scr[0]), Math.round(0.55f * scr[1]));
            }
            svc.sleepMs(1500);
        }
        return waitForLobby(10000, 1000);
    }

    private boolean isLobbyShot(AutoService.Shot shot) {
        if (shot == null) {
            return false;
        }
        if (matchesNow(shot, Calib.Item.LOBBY_BATTLE)) {
            return true;
        }
        // 兼容 5 星胜利之星奖励宝箱/活动图标变化：大厅左右下角「战斗」「建造」均为亮金黄色按钮
        int side = Math.max(24, Math.round(0.12f * Math.min(shot.w, shot.h)));
        int[] battlePt = Calib.point(svc, Calib.Item.LOBBY_BATTLE, shot.w, shot.h);
        int[] buildPt = Calib.point(svc, Calib.Item.BUILD, shot.w, shot.h);
        double ly = ImageMatcher.yellowRatio(shot.px, shot.w, shot.h, battlePt[0], battlePt[1], side);
        double ry = ImageMatcher.yellowRatio(shot.px, shot.w, shot.h, buildPt[0], buildPt[1], side);
        Log.d(TAG, "isLobbyShot yellow fallback ly=" + ly + " ry=" + ry);
        return ly >= 0.18 && ry >= 0.20;
    }

    private boolean waitForLobby(long timeoutMs, long pollMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (svc.isRunning()) {
            AutoService.Shot shot = svc.captureSync();
            if (isLobbyShot(shot)) {
                return true;
            }
            if (System.currentTimeMillis() >= deadline) {
                break;
            }
            svc.sleepMs(pollMs);
        }
        return false;
    }

    private boolean runPlaybook(java.util.List<Playbook.Action> actions, int[] scr, String prefix) {
        int total = actions.size();
        for (int i = 0; i < total && svc.isRunning(); i++) {
            Playbook.Action a = actions.get(i);
            svc.setStatus(prefix + "战术 " + (i + 1) + "/" + total);
            switch (a.kind) {
                case TAP: {
                    int x = clamp(Math.round(a.fx1 * scr[0]), 0, scr[0] - 1);
                    int y = clamp(Math.round(a.fy1 * scr[1]), 0, scr[1] - 1);
                    svc.tap(x, y);
                    svc.sleepMs(200);
                    break;
                }
                case PRESS: {
                    int x = clamp(Math.round(a.fx1 * scr[0]) + random.nextInt(13) - 6, 0, scr[0] - 1);
                    int y = clamp(Math.round(a.fy1 * scr[1]) + random.nextInt(13) - 6, 0, scr[1] - 1);
                    svc.press(x, y, a.durMs);
                    svc.sleepMs(200);
                    break;
                }
                case LINE: {
                    // 部落冲突战场里单指滑动会触发拖动视角而不是下兵，
                    // 因此将划线自动拆解为沿线均匀分布的快速连点，既沿线一字铺兵又绝不拖偏视角。
                    int x1 = clamp(Math.round(a.fx1 * scr[0]), 0, scr[0] - 1);
                    int y1 = clamp(Math.round(a.fy1 * scr[1]), 0, scr[1] - 1);
                    int x2 = clamp(Math.round(a.fx2 * scr[0]), 0, scr[0] - 1);
                    int y2 = clamp(Math.round(a.fy2 * scr[1]), 0, scr[1] - 1);
                    int count = clamp(Math.round(a.durMs / 85.0f), 6, 28);
                    for (int s = 0; s < count && svc.isRunning(); s++) {
                        float t = (count == 1) ? 0f : (float) s / (count - 1);
                        int px = clamp(Math.round(x1 + t * (x2 - x1)), 0, scr[0] - 1);
                        int py = clamp(Math.round(y1 + t * (y2 - y1)), 0, scr[1] - 1);
                        svc.tap(px, py);
                        svc.sleepMs(35);
                    }
                    svc.sleepMs(140);
                    break;
                }
                case WAIT: {
                    svc.sleepMs(a.durMs);
                    if (!svc.isRunning()) return false;
                    AutoService.Shot shot = svc.captureSync();
                    if (shot != null && isReturnShot(shot)) {
                        return true;
                    }
                    break;
                }
            }
        }
        return false;
    }

    private boolean deployTroopSlot(int slotIdx, int[] slot, int[][] deploys, int[] scr,
                                    int slotSide, long deadline, int maxRounds) {
        svc.tap(slot[0], slot[1]);
        svc.sleepMs(140);
        if (!svc.isRunning()) return false;

        int[] prevCard = null;
        AutoService.Shot initShot = svc.captureSync();
        if (initShot != null) {
            if (isReturnShot(initShot)) {
                return true;
            }
            int sx = Math.round((float) slot[0] * initShot.w / Math.max(1, scr[0]));
            int sy = Math.round((float) slot[1] * initShot.h / Math.max(1, scr[1]));
            prevCard = ImageMatcher.crop(initShot.px, initShot.w, initShot.h, sx, sy, slotSide);
            if (ImageMatcher.avgSaturation(prevCard) < 18.0) {
                return false;
            }
        }

        int noChange = 0;
        for (int c = 0; c < maxRounds && svc.isRunning(); c++) {
            long rem = deadline - System.currentTimeMillis();
            if (rem < 300L) {
                break;
            }
            long pressDur = Math.min(950L, rem);
            int[][] multiPts = new int[3][2];
            for (int f = 0; f < 3; f++) {
                int[] dp = deploys[(slotIdx + c + f) % deploys.length];
                multiPts[f][0] = clamp(dp[0] + random.nextInt(21) - 10, 0, scr[0] - 1);
                multiPts[f][1] = clamp(dp[1] + random.nextInt(21) - 10, 0, scr[1] - 1);
            }
            svc.multiPress(multiPts, pressDur);
            svc.sleepMs(140);
            if (!svc.isRunning()) return false;

            AutoService.Shot curShot = svc.captureSync();
            if (curShot == null) {
                continue;
            }
            if (isReturnShot(curShot)) {
                return true;
            }
            int sx = Math.round((float) slot[0] * curShot.w / Math.max(1, scr[0]));
            int sy = Math.round((float) slot[1] * curShot.h / Math.max(1, scr[1]));
            int[] curCard = ImageMatcher.crop(curShot.px, curShot.w, curShot.h, sx, sy, slotSide);

            if (ImageMatcher.avgSaturation(curCard) < 18.0) {
                // 卡片变灰，全部放完
                break;
            }
            if (prevCard != null) {
                if (ImageMatcher.regionDiff(prevCard, curCard) < 3.0) {
                    noChange++;
                    if (noChange >= 2) {
                        break;
                    }
                } else {
                    noChange = 0;
                }
            }
            prevCard = curCard;
        }
        return false;
    }

    private int[] findEntryInShot(AutoService.Shot shot, double[] outScore) {
        Calib.Patch patch = Calib.loadPatch(svc, Calib.Item.WALL_ENTRY);
        if (patch == null || shot == null) {
            return null;
        }
        int rx = Math.round(0.66f * shot.w);
        int ry = Math.round(0.09f * shot.h);
        int rh = Math.round(0.84f * shot.h) - ry;
        int[] best = ImageMatcher.findBest(
                shot.px, shot.w, shot.h,
                patch.px, patch.w, patch.h,
                rx, ry, shot.w - rx, rh);
        double score = best[2] / 100.0;
        if (outScore != null && outScore.length > 0) {
            outScore[0] = score;
        }
        Log.d(TAG, "findEntryInShot best=(" + best[0] + "," + best[1] + ") score=" + score);
        if (best[0] >= 0 && score <= WALL_MATCH) {
            return new int[]{best[0], best[1]};
        }
        return null;
    }

    private int[] findEntryInShot(AutoService.Shot shot) {
        return findEntryInShot(shot, null);
    }

    private int[] findEntry() {
        int[] prevListSample = null;
        int stuckCount = 0;
        double[] scoreOut = new double[]{99.0};

        for (int tries = 0; tries < 12 && svc.isRunning(); tries++) {
            AutoService.Shot shot = svc.captureSync();
            if (shot == null) {
                return null;
            }
            int[] hit = findEntryInShot(shot, scoreOut);
            if (hit != null) {
                return hit;
            }

            // 检测右侧列表区域是否滑到底部不再变化
            int listSide = Math.max(32, Math.round(0.20f * Math.min(shot.w, shot.h)));
            int[] curListSample = ImageMatcher.crop(
                    shot.px, shot.w, shot.h,
                    Math.round(0.83f * shot.w), Math.round(0.50f * shot.h), listSide);
            if (prevListSample != null) {
                if (ImageMatcher.regionDiff(prevListSample, curListSample) < 2.0) {
                    stuckCount++;
                    if (stuckCount >= 2) {
                        Log.i(TAG, "Build list reached bottom, stop scrolling");
                        return null;
                    }
                } else {
                    stuckCount = 0;
                }
            }
            prevListSample = curListSample;

            if (tries < 11) {
                svc.setStatus("找城墙 滑" + (tries + 1) + " 分" + Math.round(scoreOut[0]));
                int sx = Math.round(0.83f * shot.w);
                int y1 = Math.round(0.78f * shot.h);
                int y2 = Math.round(0.36f * shot.h);
                svc.swipe(sx, y1, sx, y2, 750);
                svc.sleepMs(750);
            }
        }
        return null;
    }

    private boolean waitFor(Calib.Item item, long timeoutMs, long pollMs) {
        Calib.Patch patch = Calib.loadPatch(svc, item);
        if (patch == null) {
            return false;
        }
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (svc.isRunning()) {
            AutoService.Shot shot = svc.captureSync();
            if (shot != null) {
                int[] pt = Calib.point(svc, item, shot.w, shot.h);
                double score = ImageMatcher.matchNear(
                        shot.px, shot.w, shot.h,
                        patch.px, patch.w, patch.h,
                        pt[0], pt[1], 8);
                Log.d(TAG, "waitFor " + item.name() + " score=" + score);
                if (score <= MATCH) {
                    return true;
                }
            }
            if (System.currentTimeMillis() >= deadline) {
                break;
            }
            svc.sleepMs(pollMs);
        }
        return false;
    }

    private double maxButtonRedRatio(AutoService.Shot shot, int[] pt, int side) {
        double redCenter = ImageMatcher.redRatio(shot.px, shot.w, shot.h, pt[0], pt[1], side);
        double redUpper = ImageMatcher.redRatio(shot.px, shot.w, shot.h, pt[0], Math.max(0, pt[1] - side / 3), side);
        return Math.max(redCenter, redUpper);
    }

    private double matchScore(AutoService.Shot shot, Calib.Item item) {
        Calib.Patch patch = Calib.loadPatch(svc, item);
        if (patch == null || shot == null) {
            return 255.0;
        }
        int[] pt = Calib.point(svc, item, shot.w, shot.h);
        return ImageMatcher.matchNear(
                shot.px, shot.w, shot.h,
                patch.px, patch.w, patch.h,
                pt[0], pt[1], 8);
    }

    private boolean matchesNow(AutoService.Shot shot, Calib.Item item) {
        return matchScore(shot, item) <= MATCH;
    }

    private void tapItem(Calib.Item item) {
        int[] scr = svc.getScreenSize();
        int[] pt = Calib.point(svc, item, scr[0], scr[1]);
        svc.tap(pt[0], pt[1]);
    }

    private void humanSleep(int minMs, int maxMs) {
        int dur = minMs + random.nextInt(Math.max(1, maxMs - minMs + 1));
        svc.sleepMs(dur);
    }

    private void fail(String msg) {
        stopMessage = msg;
        svc.setStatus(msg);
    }

    private static int[] lerpPoint(int[] a, int[] b, int idx, int count) {
        if (count <= 1) {
            return new int[]{a[0], a[1]};
        }
        float t = (float) idx / (count - 1);
        return new int[]{
                Math.round(a[0] + t * (b[0] - a[0])),
                Math.round(a[1] + t * (b[1] - a[1]))
        };
    }

    private static int clamp(int v, int min, int max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }
}
