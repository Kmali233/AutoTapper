package com.example.autotapper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {

    public static final String PREFS_NAME = "cfg";
    public static final String KEY_MODE = "mode";
    public static final String MODE_SCRIPT = "script";
    public static final String MODE_COC = "coc";

    public static final String KEY_SCRIPT = "script";
    public static final String KEY_LOOPS = "loops";
    public static final String KEY_JITTER = "jitter";

    public static final String KEY_COC_BATTLES = "coc_battles";
    public static final String KEY_COC_WALLS = "coc_walls";
    public static final String KEY_COC_MAX_WALLS = "coc_max_walls";
    public static final String KEY_COC_TROOP_SLOTS = "coc_troop_slots";
    public static final String KEY_COC_TROOP_TIME_V2 = "coc_troop_time_v2";
    public static final String KEY_COC_HERO_SLOTS = "coc_hero_slots";
    public static final String KEY_COC_HERO_SKILL_DELAY = "coc_hero_skill_delay";
    public static final String KEY_COC_BATTLE_WAIT = "coc_battle_wait";
    public static final String KEY_COC_LOOT_FILTER = "coc_loot_filter";
    public static final String KEY_COC_LOOT_MIN_WAN = "coc_loot_min_wan";
    public static final String KEY_COC_MAX_SKIPS = "coc_max_skips";
    public static final String KEY_COC_USE_PLAYBOOK = "coc_use_playbook";
    public static final String KEY_COC_PLAYBOOK_SWEEP = "coc_playbook_sweep";

    public static final String DEFAULT_SCRIPT =
            "# 示例：请用悬浮窗「取点」获取坐标后修改\n"
            + "# 1. 拖动士兵卡片到地图\n"
            + "drag 200 2000 600 900 600\n"
            + "wait 1000\n"
            + "# 2. 点击开始\n"
            + "tap 540 1800\n"
            + "# 3. 等待战斗结束（毫秒）\n"
            + "wait 60000\n"
            + "# 4. 点击返回大厅\n"
            + "tap 540 2000\n"
            + "wait 5000";

    private static final int REQ_EXPORT_BACKUP = 1001;
    private static final int REQ_IMPORT_BACKUP = 1002;

    private TextView statusView;
    private RadioButton radioScript;
    private RadioButton radioCoc;

    private EditText cocBattlesEdit;
    private CheckBox cocWallsCheck;
    private EditText cocMaxWallsEdit;
    private EditText cocTroopSlotsEdit;
    private EditText cocTroopTimeEdit;
    private EditText cocHeroSlotsEdit;
    private EditText cocHeroSkillDelayEdit;
    private EditText cocBattleWaitEdit;
    private CheckBox cocLootFilterCheck;
    private EditText cocLootMinWanEdit;
    private EditText cocMaxSkipsEdit;
    private CheckBox cocUsePlaybookCheck;
    private CheckBox cocPlaybookSweepCheck;
    private TextView playbookStatusView;
    private TextView calibStatusView;

    private EditText scriptEdit;
    private EditText loopsEdit;
    private CheckBox jitterCheck;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        scrollView.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // 无障碍状态行
        statusView = new TextView(this);
        statusView.setTextSize(16);
        statusView.setTypeface(Typeface.DEFAULT_BOLD);
        statusView.setPadding(0, 0, 0, dp(8));
        root.addView(statusView);

        // 打开无障碍设置按钮
        Button openAccBtn = new Button(this);
        openAccBtn.setText("打开无障碍设置");
        openAccBtn.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this, "无法打开无障碍设置，请手动在系统设置中查找", Toast.LENGTH_LONG).show();
            }
        });
        root.addView(openAccBtn);

        // 备份与恢复按钮行
        LinearLayout backupRow = new LinearLayout(this);
        backupRow.setOrientation(LinearLayout.HORIZONTAL);
        backupRow.setPadding(0, dp(6), 0, 0);

        Button exportBtn = new Button(this);
        exportBtn.setText("导出配置备份");
        exportBtn.setOnClickListener(v -> startExportBackup());
        LinearLayout.LayoutParams expLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        expLp.rightMargin = dp(6);
        backupRow.addView(exportBtn, expLp);

        Button importBtn = new Button(this);
        importBtn.setText("导入配置恢复");
        importBtn.setOnClickListener(v -> startImportBackup());
        LinearLayout.LayoutParams impLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        backupRow.addView(importBtn, impLp);
        root.addView(backupRow);

        // 运行模式选择
        TextView modeLabel = new TextView(this);
        modeLabel.setText("运行模式");
        modeLabel.setTextSize(15);
        modeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        modeLabel.setPadding(0, dp(14), 0, dp(4));
        root.addView(modeLabel);

        RadioGroup modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.HORIZONTAL);
        radioScript = new RadioButton(this);
        radioScript.setText("通用脚本");
        radioCoc = new RadioButton(this);
        radioCoc.setText("部落冲突自动");
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.rightMargin = dp(20);
        modeGroup.addView(radioScript, rLp);
        modeGroup.addView(radioCoc);
        root.addView(modeGroup);

        // ---- 部落冲突自动设置区块 ----
        LinearLayout cocBox = createCard();
        TextView cocTitle = new TextView(this);
        cocTitle.setText("部落冲突自动设置（Android 11+）");
        cocTitle.setTextSize(14);
        cocTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cocTitle.setPadding(0, 0, 0, dp(6));
        cocBox.addView(cocTitle);

        cocBattlesEdit = addNumberRow(cocBox, "每轮战斗次数：");
        cocWallsCheck = new CheckBox(this);
        cocWallsCheck.setText("启用自动升级城墙");
        cocBox.addView(cocWallsCheck);
        cocMaxWallsEdit = addNumberRow(cocBox, "每次最多升级城墙数：");
        cocTroopSlotsEdit = addNumberRow(cocBox, "普通兵种格数：");
        cocTroopTimeEdit = addNumberRow(cocBox, "全兵投放最长限时(秒，放完提前结束)：");
        cocHeroSlotsEdit = addNumberRow(cocBox, "英雄数量(0=不放英雄)：");
        cocHeroSkillDelayEdit = addNumberRow(cocBox, "英雄放下后几秒开技能：");
        cocBattleWaitEdit = addNumberRow(cocBox, "战斗最长等待(秒)：");

        cocLootFilterCheck = new CheckBox(this);
        cocLootFilterCheck.setText("启用搜大鱼筛选（金币或圣水任一达标才打）");
        cocBox.addView(cocLootFilterCheck);
        cocLootMinWanEdit = addNumberRow(cocBox, "战利品最低达标(万)：");
        cocMaxSkipsEdit = addNumberRow(cocBox, "最多连续点「下一个」次数：");

        cocUsePlaybookCheck = new CheckBox(this);
        cocUsePlaybookCheck.setText("使用自定义战术板放兵（游戏内点悬浮条「战术」编排）");
        cocBox.addView(cocUsePlaybookCheck);

        cocPlaybookSweepCheck = new CheckBox(this);
        cocPlaybookSweepCheck.setText("战术放完后自动补放剩余未变灰兵种");
        cocBox.addView(cocPlaybookSweepCheck);

        playbookStatusView = new TextView(this);
        playbookStatusView.setTextSize(12);
        playbookStatusView.setTextColor(Color.parseColor("#5B21B6"));
        playbookStatusView.setPadding(0, dp(4), 0, dp(4));
        cocBox.addView(playbookStatusView);

        TextView calibTitle = new TextView(this);
        calibTitle.setText("校准状态（进入游戏后点悬浮窗「校准」完成）");
        calibTitle.setTextSize(13);
        calibTitle.setTypeface(Typeface.DEFAULT_BOLD);
        calibTitle.setPadding(0, dp(10), 0, dp(4));
        cocBox.addView(calibTitle);

        calibStatusView = new TextView(this);
        calibStatusView.setTextSize(12);
        calibStatusView.setTypeface(Typeface.MONOSPACE);
        calibStatusView.setTextColor(Color.parseColor("#333333"));
        cocBox.addView(calibStatusView);

        Button clearCalibBtn = new Button(this);
        clearCalibBtn.setText("清除全部校准");
        LinearLayout.LayoutParams clrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clrLp.topMargin = dp(6);
        clearCalibBtn.setOnClickListener(v -> confirmClearCalib());
        cocBox.addView(clearCalibBtn, clrLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(10);
        root.addView(cocBox, cardLp);

        // ---- 通用脚本设置区块 ----
        TextView scriptLabel = new TextView(this);
        scriptLabel.setText("通用脚本编辑（每行一条指令，# 开头为注释）");
        scriptLabel.setTextSize(14);
        scriptLabel.setTypeface(Typeface.DEFAULT_BOLD);
        scriptLabel.setPadding(0, dp(16), 0, dp(6));
        root.addView(scriptLabel);

        scriptEdit = new EditText(this);
        scriptEdit.setTypeface(Typeface.MONOSPACE);
        scriptEdit.setTextSize(13);
        scriptEdit.setGravity(Gravity.TOP | Gravity.START);
        scriptEdit.setMinLines(8);
        scriptEdit.setSingleLine(false);
        scriptEdit.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        GradientDrawable editBg = new GradientDrawable();
        editBg.setColor(Color.parseColor("#F5F5F5"));
        editBg.setStroke(dp(1), Color.parseColor("#CCCCCC"));
        editBg.setCornerRadius(dp(6));
        scriptEdit.setBackground(editBg);
        int editPad = dp(10);
        scriptEdit.setPadding(editPad, editPad, editPad, editPad);
        root.addView(scriptEdit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        loopsEdit = addNumberRow(root, "脚本循环次数（0 = 无限）：");

        jitterCheck = new CheckBox(this);
        jitterCheck.setText("随机偏移（防检测，坐标 ±8px、等待 ±10%）");
        root.addView(jitterCheck);

        // 保存按钮
        Button saveBtn = new Button(this);
        saveBtn.setText("保存");
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        saveLp.topMargin = dp(10);
        saveBtn.setOnClickListener(v -> saveConfig());
        root.addView(saveBtn, saveLp);

        // 使用说明
        TextView helpView = new TextView(this);
        helpView.setTextSize(12);
        helpView.setTextColor(Color.parseColor("#444444"));
        helpView.setPadding(0, dp(16), 0, dp(16));
        helpView.setLineSpacing(dp(3), 1.0f);
        helpView.setText(
                "【部落冲突自动模式 · 一次性校准顺序】\n"
                + "请先选择「部落冲突自动」并点保存，进入游戏横屏后，点击悬浮窗「校准」按界面依次点选：\n"
                + "1. 大厅界面：校准「大厅·战斗按钮」「建造按钮」\n"
                + "2. 点开战斗面板：校准左侧常规战「搜索对手按钮」；点搜索对手后弹出军队页：校准右下角「军队页·进攻按钮」\n"
                + "3. 侦察阶段：校准「战斗·下一个按钮(仅识别)」「普通兵·第一格」「普通兵·最后一格(英雄前)」「英雄栏·第一格」「英雄栏·最后一格」「投放点1~4」（选地图边缘空白草地，避开结束战斗/下一个按钮）\n"
                + "4. 结算界面：校准底部绿色「回营按钮」\n"
                + "5. 回到大厅打开建造菜单并滑到城墙：校准「城墙条目图标(最下面那个)」「金币数字」「建造菜单·关闭X」\n"
                + "6. 点一下该城墙条目：校准下方「城墙·金币升级按钮」（「城墙·圣水升级按钮」和「圣水数字」为可选，不校准也会自动按金币位置偏移定位；先用金币升，金币不够自动改用圣水）\n"
                + "7. 手动点一次「升级」弹出确认框：依次校准「确认框·确定」「确认框·取消(仅识别)」，校准完请手动点取消关闭\n"
                + "• 校准后可在任意界面点「识别测试」检查各图标匹配分数（≤30 ✓ 即正常）。\n\n"
                + "【防误花宝石安全机制】\n"
                + "• 升级前检测价格是否变红，变红即停止。\n"
                + "• 弹出确认框时必须同时识别到「确定」和「取消」才会点击确定，否则按返回取消。\n"
                + "• 点击确定后对比金币区域像素变化，未扣金币立即停止。\n"
                + "• 任意步骤无法识别目标画面时立即安全停止，不会盲点。\n\n"
                + "【通用脚本指令语法】\n"
                + "• tap/点击 x y | press/长按 x y 毫秒 | drag/拖动 x1 y1 x2 y2 [毫秒] | wait/等待 毫秒\n"
                + "• 按住悬浮窗左侧「≡」可拖动位置，请拖到不挡按钮的边缘。\n\n"
                + "【Android 13+ 与后台保活】\n"
                + "• Android 13+ 需在 设置→应用管理→自动助手→右上角⋮→允许受限制的设置，再开启无障碍。\n"
                + "• 国产手机建议开启自启动、电池无限制并在最近任务界面锁定应用。"
        );
        root.addView(helpView);

        setContentView(scrollView);
        loadConfig();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshServiceStatus();
        refreshCalibStatus();
    }

    private void startExportBackup() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, "AutoTapper-backup.zip");
        try {
            startActivityForResult(intent, REQ_EXPORT_BACKUP);
        } catch (Exception e) {
            showError("无法打开文件保存界面：" + e.getMessage());
        }
    }

    private void startImportBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT_BACKUP);
        } catch (Exception e) {
            showError("无法打开文件选择界面：" + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT_BACKUP) {
            try {
                int patches = BackupManager.exportToUri(this, uri);
                new AlertDialog.Builder(this)
                        .setTitle("导出成功")
                        .setMessage("已将全部参数、脚本、校准坐标和 " + patches + " 个识别模板保存为备份文件。\n以后重装新版后，点「导入配置恢复」选该文件即可一键还原。")
                        .setPositiveButton("知道了", null)
                        .show();
            } catch (Exception e) {
                showError("导出备份失败：" + e.getMessage());
            }
        } else if (requestCode == REQ_IMPORT_BACKUP) {
            try {
                int patches = BackupManager.importFromUri(this, uri);
                loadConfig();
                refreshCalibStatus();
                new AlertDialog.Builder(this)
                        .setTitle("恢复成功")
                        .setMessage("已还原全部参数、脚本、校准坐标和 " + patches + " 个识别模板！")
                        .setPositiveButton("好的", null)
                        .show();
            } catch (Exception e) {
                showError("导入备份失败：" + e.getMessage());
            }
        }
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = dp(12);
        card.setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#FAFAFA"));
        bg.setStroke(dp(1), Color.parseColor("#DDDDDD"));
        bg.setCornerRadius(dp(8));
        card.setBackground(bg);
        return card;
    }

    private EditText addNumberRow(LinearLayout parent, String labelText) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView label = new TextView(this);
        label.setText(labelText);
        label.setTextSize(13);
        row.addView(label);

        EditText edit = new EditText(this);
        edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        edit.setSingleLine(true);
        edit.setMinWidth(dp(72));
        row.addView(edit);

        parent.addView(row);
        return edit;
    }

    private void loadConfig() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString(KEY_MODE, MODE_SCRIPT);
        if (MODE_COC.equals(mode)) {
            radioCoc.setChecked(true);
        } else {
            radioScript.setChecked(true);
        }

        cocBattlesEdit.setText(String.valueOf(prefs.getInt(KEY_COC_BATTLES, 4)));
        cocWallsCheck.setChecked(prefs.getBoolean(KEY_COC_WALLS, true));
        cocMaxWallsEdit.setText(String.valueOf(prefs.getInt(KEY_COC_MAX_WALLS, 30)));
        cocTroopSlotsEdit.setText(String.valueOf(prefs.getInt(KEY_COC_TROOP_SLOTS, 5)));
        cocTroopTimeEdit.setText(String.valueOf(prefs.getInt(KEY_COC_TROOP_TIME_V2, 25)));
        cocHeroSlotsEdit.setText(String.valueOf(prefs.getInt(KEY_COC_HERO_SLOTS, 4)));
        cocHeroSkillDelayEdit.setText(String.valueOf(prefs.getInt(KEY_COC_HERO_SKILL_DELAY, 3)));
        cocBattleWaitEdit.setText(String.valueOf(prefs.getInt(KEY_COC_BATTLE_WAIT, 240)));
        cocLootFilterCheck.setChecked(prefs.getBoolean(KEY_COC_LOOT_FILTER, true));
        cocLootMinWanEdit.setText(String.valueOf(prefs.getInt(KEY_COC_LOOT_MIN_WAN, 100)));
        cocMaxSkipsEdit.setText(String.valueOf(prefs.getInt(KEY_COC_MAX_SKIPS, 50)));
        cocUsePlaybookCheck.setChecked(prefs.getBoolean(KEY_COC_USE_PLAYBOOK, false));
        cocPlaybookSweepCheck.setChecked(prefs.getBoolean(KEY_COC_PLAYBOOK_SWEEP, true));

        scriptEdit.setText(prefs.getString(KEY_SCRIPT, DEFAULT_SCRIPT));
        loopsEdit.setText(String.valueOf(prefs.getInt(KEY_LOOPS, 0)));
        jitterCheck.setChecked(prefs.getBoolean(KEY_JITTER, true));
    }

    private void saveConfig() {
        String mode = radioCoc.isChecked() ? MODE_COC : MODE_SCRIPT;

        Integer battles = parseIntField(cocBattlesEdit, "每轮战斗次数", 1);
        Integer maxWalls = parseIntField(cocMaxWallsEdit, "每次最多升级城墙数", 0);
        Integer troopSlots = parseIntField(cocTroopSlotsEdit, "普通兵种格数", 1);
        Integer troopTime = parseIntField(cocTroopTimeEdit, "全兵投放限时", 3);
        Integer heroSlots = parseIntField(cocHeroSlotsEdit, "英雄数量", 0);
        Integer heroSkillDelay = parseIntField(cocHeroSkillDelayEdit, "英雄开技能延迟", 1);
        Integer battleWait = parseIntField(cocBattleWaitEdit, "战斗最长等待", 1);
        Integer lootMinWan = parseIntField(cocLootMinWanEdit, "战利品最低达标(万)", 1);
        Integer maxSkips = parseIntField(cocMaxSkipsEdit, "最多连续跳过次数", 0);
        if (battles == null || maxWalls == null || troopSlots == null || troopTime == null
                || heroSlots == null || heroSkillDelay == null || battleWait == null
                || lootMinWan == null || maxSkips == null) {
            return;
        }

        String script = scriptEdit.getText().toString();
        if (MODE_SCRIPT.equals(mode)) {
            try {
                List<ScriptParser.Step> steps = ScriptParser.parse(script);
                if (steps.isEmpty()) {
                    showError("脚本为空，请至少填写一条有效指令。");
                    return;
                }
            } catch (ScriptParser.ParseException e) {
                showError(e.getMessage());
                return;
            }
        }

        Integer loops = parseIntField(loopsEdit, "脚本循环次数", 0);
        if (loops == null) {
            return;
        }

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit()
                .putString(KEY_MODE, mode)
                .putInt(KEY_COC_BATTLES, battles)
                .putBoolean(KEY_COC_WALLS, cocWallsCheck.isChecked())
                .putInt(KEY_COC_MAX_WALLS, maxWalls)
                .putInt(KEY_COC_TROOP_SLOTS, troopSlots)
                .putInt(KEY_COC_TROOP_TIME_V2, troopTime)
                .putInt(KEY_COC_HERO_SLOTS, heroSlots)
                .putInt(KEY_COC_HERO_SKILL_DELAY, heroSkillDelay)
                .putInt(KEY_COC_BATTLE_WAIT, battleWait)
                .putBoolean(KEY_COC_LOOT_FILTER, cocLootFilterCheck.isChecked())
                .putInt(KEY_COC_LOOT_MIN_WAN, lootMinWan)
                .putInt(KEY_COC_MAX_SKIPS, maxSkips)
                .putBoolean(KEY_COC_USE_PLAYBOOK, cocUsePlaybookCheck.isChecked())
                .putBoolean(KEY_COC_PLAYBOOK_SWEEP, cocPlaybookSweepCheck.isChecked())
                .putString(KEY_SCRIPT, script)
                .putInt(KEY_LOOPS, loops)
                .putBoolean(KEY_JITTER, jitterCheck.isChecked())
                .apply();

        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
    }

    private Integer parseIntField(EditText edit, String fieldName, int minValue) {
        String s = edit.getText().toString().trim();
        if (s.isEmpty()) {
            if (minValue == 0) {
                return 0;
            }
            showError(fieldName + "不能为空。");
            return null;
        }
        try {
            int val = Integer.parseInt(s);
            if (val < minValue) {
                showError(fieldName + "必须 ≥ " + minValue + "。");
                return null;
            }
            return val;
        } catch (NumberFormatException e) {
            showError(fieldName + "必须是整数。");
            return null;
        }
    }

    private void confirmClearCalib() {
        new AlertDialog.Builder(this)
                .setTitle("清除全部校准")
                .setMessage("确定要删除所有已保存的部落冲突坐标与识别模板吗？")
                .setPositiveButton("清除", (d, which) -> {
                    Calib.clearAll(this);
                    refreshCalibStatus();
                    Toast.makeText(this, "已清除全部校准数据", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void refreshCalibStatus() {
        int planSteps = Playbook.count(this);
        if (planSteps > 0) {
            playbookStatusView.setText("自定义战术板：已保存 " + planSteps + " 步（游戏内点悬浮条「战术」可随时修改）");
        } else {
            playbookStatusView.setText("自定义战术板：未录制（游戏内侦察界面点「战术」即可画轨迹编排）");
        }
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        cocUsePlaybookCheck.setChecked(prefs.getBoolean(KEY_COC_USE_PLAYBOOK, false));

        StringBuilder sb = new StringBuilder();
        int[] scr = Calib.getSavedScreenSize(this);
        if (scr[0] > 0 && scr[1] > 0) {
            sb.append("校准分辨率：").append(scr[0]).append("×").append(scr[1]).append("\n");
        }
        for (Calib.Item item : Calib.Item.values()) {
            boolean done = Calib.isCalibrated(this, item);
            sb.append(done ? "✓ " : "✗ ").append(item.label).append("\n");
        }
        calibStatusView.setText(sb.toString().trim());
    }

    private void showError(String message) {
        new AlertDialog.Builder(this)
                .setTitle("配置错误")
                .setMessage(message)
                .setPositiveButton("确定", null)
                .show();
    }

    private void refreshServiceStatus() {
        boolean enabled = isAccessibilityServiceEnabled();
        if (enabled) {
            statusView.setText("无障碍服务：已开启");
            statusView.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            statusView.setText("无障碍服务：未开启（请先点击下方按钮开启）");
            statusView.setTextColor(Color.parseColor("#C62828"));
        }
    }

    private boolean isAccessibilityServiceEnabled() {
        int accEnabled = Settings.Secure.getInt(
                getContentResolver(),
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0);
        if (accEnabled != 1) {
            return false;
        }
        String enabledServices = Settings.Secure.getString(
                getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabledServices == null || enabledServices.isEmpty()) {
            return false;
        }
        ComponentName expected = new ComponentName(this, AutoService.class);
        String[] parts = enabledServices.split(":");
        for (String part : parts) {
            ComponentName cn = ComponentName.unflattenFromString(part);
            if (expected.equals(cn)) {
                return true;
            }
        }
        return false;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
