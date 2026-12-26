package com.example.autotapper;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Playbook {

    public static final String PREFS_NAME = "playbook";
    private static final String KEY_ACTIONS = "actions";

    public enum Kind {
        TAP,
        PRESS,
        LINE,
        WAIT
    }

    public static class Action {
        public final Kind kind;
        public final float fx1;
        public final float fy1;
        public final float fx2;
        public final float fy2;
        public final int durMs;

        public Action(Kind kind, float fx1, float fy1, float fx2, float fy2, int durMs) {
            this.kind = kind;
            this.fx1 = fx1;
            this.fy1 = fy1;
            this.fx2 = fx2;
            this.fy2 = fy2;
            this.durMs = durMs;
        }

        public static Action tap(float fx, float fy) {
            return new Action(Kind.TAP, fx, fy, fx, fy, 60);
        }

        public static Action press(float fx, float fy, int durMs) {
            return new Action(Kind.PRESS, fx, fy, fx, fy, Math.max(250, durMs));
        }

        public static Action line(float fx1, float fy1, float fx2, float fy2, int durMs) {
            return new Action(Kind.LINE, fx1, fy1, fx2, fy2, Math.max(150, durMs));
        }

        public static Action waitStep(int durMs) {
            return new Action(Kind.WAIT, 0f, 0f, 0f, 0f, Math.max(100, durMs));
        }
    }

    public static void save(Context ctx, List<Action> actions) {
        StringBuilder sb = new StringBuilder();
        if (actions != null) {
            for (Action a : actions) {
                switch (a.kind) {
                    case TAP:
                        sb.append(String.format(Locale.US, "TAP %.5f %.5f\n", a.fx1, a.fy1));
                        break;
                    case PRESS:
                        sb.append(String.format(Locale.US, "PRESS %.5f %.5f %d\n", a.fx1, a.fy1, a.durMs));
                        break;
                    case LINE:
                        sb.append(String.format(Locale.US, "LINE %.5f %.5f %.5f %.5f %d\n",
                                a.fx1, a.fy1, a.fx2, a.fy2, a.durMs));
                        break;
                    case WAIT:
                        sb.append(String.format(Locale.US, "WAIT %d\n", a.durMs));
                        break;
                }
            }
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACTIONS, sb.toString())
                .apply();
    }

    public static List<Action> load(Context ctx) {
        String raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIONS, "");
        return parse(raw);
    }

    public static int count(Context ctx) {
        return load(ctx).size();
    }

    public static void clear(Context ctx) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_ACTIONS)
                .apply();
    }

    public static List<Action> parse(String raw) {
        List<Action> list = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return list;
        }
        String[] lines = raw.split("\\r?\\n");
        for (String l : lines) {
            String s = l.trim();
            if (s.isEmpty()) continue;
            String[] t = s.split("\\s+");
            try {
                switch (t[0]) {
                    case "TAP":
                        if (t.length >= 3) {
                            list.add(Action.tap(Float.parseFloat(t[1]), Float.parseFloat(t[2])));
                        }
                        break;
                    case "PRESS":
                        if (t.length >= 4) {
                            list.add(Action.press(
                                    Float.parseFloat(t[1]),
                                    Float.parseFloat(t[2]),
                                    Integer.parseInt(t[3])));
                        }
                        break;
                    case "LINE":
                        if (t.length >= 6) {
                            list.add(Action.line(
                                    Float.parseFloat(t[1]),
                                    Float.parseFloat(t[2]),
                                    Float.parseFloat(t[3]),
                                    Float.parseFloat(t[4]),
                                    Integer.parseInt(t[5])));
                        }
                        break;
                    case "WAIT":
                        if (t.length >= 2) {
                            list.add(Action.waitStep(Integer.parseInt(t[1])));
                        }
                        break;
                    default:
                        break;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return list;
    }
}
