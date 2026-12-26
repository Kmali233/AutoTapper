package com.example.autotapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class LootReader {

    // 8x12 二值模板（Supercell-Magic 字体 0~9）
    private static final String[] DIGIT_TPL = new String[]{
            /* 0 */ "011111101111111111110111111001111110011111100111111001111110011111100111111101111111111100111100",
            /* 1 */ "111111111111111111111111111111111111111111111111111111111111111100111111000111110001111100011111",
            /* 2 */ "000111101111111111011111000001110000011100011111011111101111100011100000111100001111111111111111",
            /* 3 */ "011111101111111000001111000011110000011000111110000111110000011100000111000001111111111111111100",
            /* 4 */ "001111100011111000111110011111100110011011101110111011101111111111111111000011100000111000000110",
            /* 5 */ "011111111111111111110000111000001111000011111111111111110000011100000111001111110111111101111000",
            /* 6 */ "000111100111111011110000111100001110000011111100111111111110011111100111111001111111111001111110",
            /* 7 */ "111111110001111100011111000011110000111000011110000111100001110001111000011110000111100001110000",
            /* 8 */ "011111100110111001101110111011100111111000111110001111101110011111100111111001111110111001111110",
            /* 9 */ "011111101111111111111111111001111111111111111111111111110000011100000111011111110111111101111000"
    };

    private static final double[] DIGIT_AR = new double[]{
            0.898, 0.357, 0.662, 0.662, 0.926, 0.715, 0.800, 0.704, 0.916, 0.822
    };

    private static class Comp {
        int c1, r1, c2, r2;
        int[] ptR;
        int[] ptC;
        int ptCount;
    }

    /**
     * 自动定位侦察界面左上角「可获得的战利品」中的金币与圣水数值。
     * 返回 int[]{gold, elixir}；某项未识别到时为 -1。
     */
    public static int[] readLoot(int[] px, int w, int h) {
        if (px == null || w <= 0 || h <= 0) {
            return new int[]{-1, -1};
        }

        int xMin = Math.round(0.02f * w);
        int xMax = Math.round(0.15f * w);
        int gyMin = Math.round(0.08f * h);
        int gyMax = Math.round(0.24f * h);
        int eyMin = Math.round(0.12f * h);
        int eyMax = Math.round(0.30f * h);

        long gxSum = 0, gySum = 0;
        int gCnt = 0;
        long exSum = 0, eySum = 0;
        int eCnt = 0;

        for (int y = gyMin; y < eyMax && y < h; y++) {
            int row = y * w;
            for (int x = xMin; x < xMax && x < w; x++) {
                int c = px[row + x];
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                if (y < gyMax && r > 205 && g > 170 && b < 90 && (r - b) > 125) {
                    gxSum += x;
                    gySum += y;
                    gCnt++;
                } else if (y >= eyMin && r > 155 && g < 100 && b > 180) {
                    exSum += x;
                    eySum += y;
                    eCnt++;
                }
            }
        }

        if (gCnt < 12 || eCnt < 12) {
            return new int[]{-1, -1};
        }

        int goldX = (int) (gxSum / gCnt);
        int goldY = (int) (gySum / gCnt);
        int elixX = (int) (exSum / eCnt);
        int elixY = (int) (eySum / eCnt);

        int dy = elixY - goldY;
        if (dy < Math.round(0.025f * h) || dy > Math.round(0.10f * h)) {
            return new int[]{-1, -1};
        }

        int tx1 = Math.max(goldX, elixX) + Math.round(0.42f * dy);
        int tx2 = Math.min(w, tx1 + Math.round(5.0f * dy));
        int halfH = Math.round(0.48f * dy);

        int gold = readNumberInBox(px, w, h, tx1, tx2,
                Math.max(0, goldY - halfH), Math.min(h, goldY + halfH), dy);
        int elixir = readNumberInBox(px, w, h, tx1, tx2,
                Math.max(0, elixY - halfH), Math.min(h, elixY + halfH), dy);

        return new int[]{gold, elixir};
    }

    public static int readNumberInBox(int[] px, int w, int h, int x1, int x2, int y1, int y2, int dyUnit) {
        int bw = x2 - x1;
        int bh = y2 - y1;
        if (bw <= 4 || bh <= 4) {
            return -1;
        }

        boolean[] mask = new boolean[bw * bh];
        for (int r = 0; r < bh; r++) {
            int srcRow = (y1 + r) * w + x1;
            int mRow = r * bw;
            for (int c = 0; c < bw; c++) {
                mask[mRow + c] = isWhite(px[srcRow + c]);
            }
        }

        boolean[] vis = new boolean[bw * bh];
        int[] qR = new int[bw * bh];
        int[] qC = new int[bw * bh];

        int minH = Math.max(4, Math.round(0.32f * dyUnit));
        int maxH = Math.max(8, Math.round(0.68f * dyUnit));
        int maxW = Math.max(6, Math.round(0.55f * dyUnit));
        int pad = Math.max(2, Math.round(0.20f * dyUnit));

        List<Comp> comps = new ArrayList<>();

        for (int r = 0; r < bh; r++) {
            for (int c = 0; c < bw; c++) {
                int idx = r * bw + c;
                if (!mask[idx] || vis[idx]) {
                    continue;
                }
                int head = 0, tail = 0;
                qR[tail] = r;
                qC[tail] = c;
                tail++;
                vis[idx] = true;

                int r1 = r, r2 = r, c1 = c, c2 = c;
                while (head < tail) {
                    int cr = qR[head];
                    int cc = qC[head];
                    head++;
                    if (cr < r1) r1 = cr;
                    if (cr > r2) r2 = cr;
                    if (cc < c1) c1 = cc;
                    if (cc > c2) c2 = cc;

                    for (int dr = -1; dr <= 1; dr++) {
                        int nr = cr + dr;
                        if (nr < 0 || nr >= bh) continue;
                        int nRow = nr * bw;
                        for (int dc = -1; dc <= 1; dc++) {
                            if (dr == 0 && dc == 0) continue;
                            int nc = cc + dc;
                            if (nc < 0 || nc >= bw) continue;
                            int nIdx = nRow + nc;
                            if (mask[nIdx] && !vis[nIdx]) {
                                vis[nIdx] = true;
                                qR[tail] = nr;
                                qC[tail] = nc;
                                tail++;
                            }
                        }
                    }
                }

                int ch = r2 - r1 + 1;
                int cw = c2 - c1 + 1;
                if (ch < minH || ch > maxH || cw < 1 || cw > maxW) {
                    continue;
                }

                // 校验上下黑描边，滤除地图白雪/云朵干扰
                int topOk = 0, botOk = 0;
                for (int cc = c1; cc <= c2; cc++) {
                    int sx = x1 + cc;
                    for (int k = 1; k <= pad + 1; k++) {
                        int ty = y1 + r1 - k;
                        if (ty >= 0 && ty < h && isDark(px[ty * w + sx])) {
                            topOk++;
                            break;
                        }
                    }
                    for (int k = 1; k <= pad + 1; k++) {
                        int by = y1 + r2 + k;
                        if (by >= 0 && by < h && isDark(px[by * w + sx])) {
                            botOk++;
                            break;
                        }
                    }
                }
                if (topOk * 100 < cw * 35 || botOk * 100 < cw * 35) {
                    continue;
                }

                Comp comp = new Comp();
                comp.c1 = c1;
                comp.r1 = r1;
                comp.c2 = c2;
                comp.r2 = r2;
                comp.ptR = new int[tail];
                comp.ptC = new int[tail];
                comp.ptCount = tail;
                System.arraycopy(qR, 0, comp.ptR, 0, tail);
                System.arraycopy(qC, 0, comp.ptC, 0, tail);
                comps.add(comp);
            }
        }

        if (comps.isEmpty()) {
            return -1;
        }

        Collections.sort(comps, new Comparator<Comp>() {
            @Override
            public int compare(Comp a, Comp b) {
                return Integer.compare(a.c1, b.c1);
            }
        });

        // 按垂直中心中位数过滤偏离基线的噪点
        List<Integer> ycs = new ArrayList<>(comps.size());
        for (Comp cp : comps) {
            ycs.add((cp.r1 + cp.r2) / 2);
        }
        Collections.sort(ycs);
        int medYc = ycs.get(ycs.size() / 2);
        int maxYOff = Math.max(2, Math.round(0.25f * dyUnit));

        int maxGap = Math.max(8, Math.round(0.60f * dyUnit));
        List<Comp> line = new ArrayList<>();
        for (Comp cp : comps) {
            int yc = (cp.r1 + cp.r2) / 2;
            if (Math.abs(yc - medYc) > maxYOff) {
                continue;
            }
            if (line.isEmpty()) {
                if (cp.c1 <= maxGap * 2) {
                    line.add(cp);
                }
            } else {
                if (cp.c1 - line.get(line.size() - 1).c2 <= maxGap) {
                    line.add(cp);
                } else {
                    break;
                }
            }
        }

        if (line.isEmpty() || line.size() > 8) {
            return -1;
        }

        long value = 0;
        for (Comp cp : line) {
            int d = recognizeDigit(cp);
            if (d < 0) {
                return -1;
            }
            value = value * 10 + d;
        }
        return (int) Math.min(Integer.MAX_VALUE, value);
    }

    private static int recognizeDigit(Comp cp) {
        int bw = cp.c2 - cp.c1 + 1;
        int bh = cp.r2 - cp.r1 + 1;
        boolean[] loc = new boolean[bw * bh];
        for (int i = 0; i < cp.ptCount; i++) {
            int lr = cp.ptR[i] - cp.r1;
            int lc = cp.ptC[i] - cp.c1;
            loc[lr * bw + lc] = true;
        }

        int[] bits = new int[96];
        for (int gy = 0; gy < 12; gy++) {
            int sy = Math.min(bh - 1, (int) ((gy + 0.5) * bh / 12.0));
            for (int gx = 0; gx < 8; gx++) {
                int sx = Math.min(bw - 1, (int) ((gx + 0.5) * bw / 8.0));
                bits[gy * 8 + gx] = loc[sy * bw + sx] ? 1 : 0;
            }
        }

        double ar = (double) bw / bh;
        int bestDigit = -1;
        double bestErr = 1e9;
        for (int d = 0; d < 10; d++) {
            String tpl = DIGIT_TPL[d];
            int hamming = 0;
            for (int i = 0; i < 96; i++) {
                int tb = tpl.charAt(i) == '1' ? 1 : 0;
                if (bits[i] != tb) {
                    hamming++;
                }
            }
            double err = hamming + Math.abs(ar - DIGIT_AR[d]) * 22.0;
            if (err < bestErr) {
                bestErr = err;
                bestDigit = d;
            }
        }
        return bestDigit;
    }

    private static boolean isWhite(int c) {
        int r = (c >> 16) & 0xFF;
        int g = (c >> 8) & 0xFF;
        int b = c & 0xFF;
        if (r <= 188 || g <= 188 || b <= 178) {
            return false;
        }
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        return (max - min) < 48;
    }

    private static boolean isDark(int c) {
        int r = (c >> 16) & 0xFF;
        int g = (c >> 8) & 0xFF;
        int b = c & 0xFF;
        return (r + g + b) < 330;
    }
}
