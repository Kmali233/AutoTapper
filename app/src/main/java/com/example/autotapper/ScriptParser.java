package com.example.autotapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ScriptParser {

    public enum Type {
        TAP,
        PRESS,
        DRAG,
        WAIT
    }

    public static class Step {
        public final Type type;
        public final int[] args;
        public final int lineNumber;

        public Step(Type type, int[] args, int lineNumber) {
            this.type = type;
            this.args = args;
            this.lineNumber = lineNumber;
        }
    }

    public static class ParseException extends Exception {
        public ParseException(String message) {
            super(message);
        }
    }

    public static List<Step> parse(String text) throws ParseException {
        List<Step> steps = new ArrayList<>();
        if (text == null) {
            return steps;
        }

        String[] lines = text.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            int lineNo = i + 1;
            String raw = lines[i];

            int hashIdx = raw.indexOf('#');
            if (hashIdx >= 0) {
                raw = raw.substring(0, hashIdx);
            }
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }

            String[] tokens = line.split("[\\s,，]+");
            String cmd = tokens[0].toLowerCase(Locale.ROOT);

            switch (cmd) {
                case "tap":
                case "点击": {
                    if (tokens.length != 3) {
                        throw new ParseException("第 " + lineNo + " 行：tap/点击 需要 2 个参数 (x y)");
                    }
                    int x = parseNonNegativeInt(tokens[1], lineNo, "x");
                    int y = parseNonNegativeInt(tokens[2], lineNo, "y");
                    steps.add(new Step(Type.TAP, new int[]{x, y}, lineNo));
                    break;
                }
                case "press":
                case "长按": {
                    if (tokens.length != 4) {
                        throw new ParseException("第 " + lineNo + " 行：press/长按 需要 3 个参数 (x y 毫秒)");
                    }
                    int x = parseNonNegativeInt(tokens[1], lineNo, "x");
                    int y = parseNonNegativeInt(tokens[2], lineNo, "y");
                    int ms = parsePositiveInt(tokens[3], lineNo, "时长(毫秒)");
                    steps.add(new Step(Type.PRESS, new int[]{x, y, ms}, lineNo));
                    break;
                }
                case "drag":
                case "拖动": {
                    if (tokens.length != 5 && tokens.length != 6) {
                        throw new ParseException("第 " + lineNo + " 行：drag/拖动 需要 4 或 5 个参数 (x1 y1 x2 y2 [毫秒])");
                    }
                    int x1 = parseNonNegativeInt(tokens[1], lineNo, "x1");
                    int y1 = parseNonNegativeInt(tokens[2], lineNo, "y1");
                    int x2 = parseNonNegativeInt(tokens[3], lineNo, "x2");
                    int y2 = parseNonNegativeInt(tokens[4], lineNo, "y2");
                    int ms = (tokens.length == 6)
                            ? parsePositiveInt(tokens[5], lineNo, "时长(毫秒)")
                            : 500;
                    steps.add(new Step(Type.DRAG, new int[]{x1, y1, x2, y2, ms}, lineNo));
                    break;
                }
                case "wait":
                case "等待": {
                    if (tokens.length != 2) {
                        throw new ParseException("第 " + lineNo + " 行：wait/等待 需要 1 个参数 (毫秒)");
                    }
                    int ms = parseNonNegativeInt(tokens[1], lineNo, "等待时间(毫秒)");
                    steps.add(new Step(Type.WAIT, new int[]{ms}, lineNo));
                    break;
                }
                default:
                    throw new ParseException("第 " + lineNo + " 行：未知指令「" + tokens[0] + "」，支持 tap/点击、press/长按、drag/拖动、wait/等待");
            }
        }
        return steps;
    }

    private static int parseNonNegativeInt(String token, int lineNo, String name) throws ParseException {
        try {
            int val = Integer.parseInt(token);
            if (val < 0) {
                throw new ParseException("第 " + lineNo + " 行：" + name + " 不能为负数");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new ParseException("第 " + lineNo + " 行：" + name + " 必须是整数，当前为「" + token + "」");
        }
    }

    private static int parsePositiveInt(String token, int lineNo, String name) throws ParseException {
        int val = parseNonNegativeInt(token, lineNo, name);
        if (val <= 0) {
            throw new ParseException("第 " + lineNo + " 行：" + name + " 必须大于 0");
        }
        return val;
    }
}
