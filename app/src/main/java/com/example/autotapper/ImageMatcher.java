package com.example.autotapper;

public class ImageMatcher {

    public static int[] crop(int[] px, int w, int h, int cx, int cy, int side) {
        int s = Math.max(1, Math.min(side, Math.min(w, h)));
        int left = clamp(cx - s / 2, 0, w - s);
        int top = clamp(cy - s / 2, 0, h - s);
        int[] out = new int[s * s];
        for (int y = 0; y < s; y++) {
            System.arraycopy(px, (top + y) * w + left, out, y * s, s);
        }
        return out;
    }

    public static double diff(int[] px, int w, int h, int[] tpl, int tw, int th, int left, int top, int step) {
        if (px == null || tpl == null || tw <= 0 || th <= 0) {
            return 255.0;
        }
        if (left < 0 || top < 0 || left + tw > w || top + th > h) {
            return 255.0;
        }
        int st = Math.max(1, step);
        long sum = 0;
        int count = 0;
        for (int ty = 0; ty < th; ty += st) {
            int srcRow = (top + ty) * w + left;
            int tplRow = ty * tw;
            for (int tx = 0; tx < tw; tx += st) {
                int c1 = px[srcRow + tx];
                int c2 = tpl[tplRow + tx];
                int dr = ((c1 >> 16) & 0xFF) - ((c2 >> 16) & 0xFF);
                int dg = ((c1 >> 8) & 0xFF) - ((c2 >> 8) & 0xFF);
                int db = (c1 & 0xFF) - (c2 & 0xFF);
                sum += (dr < 0 ? -dr : dr) + (dg < 0 ? -dg : dg) + (db < 0 ? -db : db);
                count++;
            }
        }
        if (count == 0) {
            return 255.0;
        }
        return sum / (3.0 * count);
    }

    public static double matchNear(int[] px, int w, int h, int[] tpl, int tw, int th, int cx, int cy, int radius) {
        double best = 255.0;
        int halfW = tw / 2;
        int halfH = th / 2;
        for (int dy = -radius; dy <= radius; dy += 2) {
            for (int dx = -radius; dx <= radius; dx += 2) {
                int left = cx + dx - halfW;
                int top = cy + dy - halfH;
                double d = diff(px, w, h, tpl, tw, th, left, top, 2);
                if (d < best) {
                    best = d;
                }
            }
        }
        return best;
    }

    public static int[] findBest(int[] px, int w, int h, int[] tpl, int tw, int th, int rx, int ry, int rw, int rh) {
        int marginX = tw >= 20 ? tw / 5 : 0;
        int marginY = th >= 20 ? th / 5 : 0;
        int cw = tw - 2 * marginX;
        int ch = th - 2 * marginY;
        int[] coreTpl;
        if (marginX > 0 || marginY > 0) {
            coreTpl = new int[cw * ch];
            for (int y = 0; y < ch; y++) {
                System.arraycopy(tpl, (y + marginY) * tw + marginX, coreTpl, y * cw, cw);
            }
        } else {
            coreTpl = tpl;
        }

        int minLeft = Math.max(0, rx);
        int minTop = Math.max(0, ry);
        int maxLeft = Math.min(w - cw, rx + rw - cw);
        int maxTop = Math.min(h - ch, ry + rh - ch);
        if (maxLeft < minLeft || maxTop < minTop) {
            return new int[]{-1, -1, 25500};
        }

        int bestLeft = minLeft;
        int bestTop = minTop;
        double bestScore = 255.0;

        for (int top = minTop; top <= maxTop; top += 3) {
            for (int left = minLeft; left <= maxLeft; left += 3) {
                double d = diff(px, w, h, coreTpl, cw, ch, left, top, 3);
                if (d < bestScore) {
                    bestScore = d;
                    bestLeft = left;
                    bestTop = top;
                }
            }
        }

        int refMinLeft = Math.max(minLeft, bestLeft - 3);
        int refMaxLeft = Math.min(maxLeft, bestLeft + 3);
        int refMinTop = Math.max(minTop, bestTop - 3);
        int refMaxTop = Math.min(maxTop, bestTop + 3);

        int refinedLeft = bestLeft;
        int refinedTop = bestTop;
        double refinedScore = 255.0;

        for (int top = refMinTop; top <= refMaxTop; top++) {
            for (int left = refMinLeft; left <= refMaxLeft; left++) {
                double d = diff(px, w, h, coreTpl, cw, ch, left, top, 2);
                if (d < refinedScore) {
                    refinedScore = d;
                    refinedLeft = left;
                    refinedTop = top;
                }
            }
        }

        return new int[]{
                refinedLeft + cw / 2,
                refinedTop + ch / 2,
                (int) Math.round(refinedScore * 100.0)
        };
    }

    public static double redRatio(int[] px, int w, int h, int cx, int cy, int side) {
        int s = Math.max(1, Math.min(side, Math.min(w, h)));
        int left = clamp(cx - s / 2, 0, w - s);
        int top = clamp(cy - s / 2, 0, h - s);
        int redCount = 0;
        int total = s * s;
        for (int y = 0; y < s; y++) {
            int row = (top + y) * w + left;
            for (int x = 0; x < s; x++) {
                int c = px[row + x];
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                if (r > 180 && (r - g) > 65 && (r - b) > 65 && (g - b) < 20) {
                    redCount++;
                }
            }
        }
        return total == 0 ? 0.0 : (double) redCount / total;
    }

    public static double yellowRatio(int[] px, int w, int h, int cx, int cy, int side) {
        int s = Math.max(1, Math.min(side, Math.min(w, h)));
        int left = clamp(cx - s / 2, 0, w - s);
        int top = clamp(cy - s / 2, 0, h - s);
        int yellowCount = 0;
        int total = 0;
        for (int y = 0; y < s; y += 2) {
            int row = (top + y) * w + left;
            for (int x = 0; x < s; x += 2) {
                int c = px[row + x];
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                if (r > 205 && g > 155 && b < 115 && (r - b) > 105) {
                    yellowCount++;
                }
                total++;
            }
        }
        return total == 0 ? 0.0 : (double) yellowCount / total;
    }

    public static double limeGreenRatio(int[] px, int w, int h, int cx, int cy, int rw, int rh) {
        int bw = Math.max(1, Math.min(rw, w));
        int bh = Math.max(1, Math.min(rh, h));
        int left = clamp(cx - bw / 2, 0, w - bw);
        int top = clamp(cy - bh / 2, 0, h - bh);
        int greenCount = 0;
        int total = 0;
        for (int y = 0; y < bh; y += 2) {
            int row = (top + y) * w + left;
            for (int x = 0; x < bw; x += 2) {
                int c = px[row + x];
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                if (g > 175 && (g - b) > 75 && g >= r && r > 110) {
                    greenCount++;
                }
                total++;
            }
        }
        return total == 0 ? 0.0 : (double) greenCount / total;
    }

    public static double regionDiff(int[] a, int[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 255.0;
        }
        long sum = 0;
        for (int i = 0; i < a.length; i++) {
            int c1 = a[i];
            int c2 = b[i];
            int dr = ((c1 >> 16) & 0xFF) - ((c2 >> 16) & 0xFF);
            int dg = ((c1 >> 8) & 0xFF) - ((c2 >> 8) & 0xFF);
            int db = (c1 & 0xFF) - (c2 & 0xFF);
            sum += (dr < 0 ? -dr : dr) + (dg < 0 ? -dg : dg) + (db < 0 ? -db : db);
        }
        return sum / (3.0 * a.length);
    }

    public static double avgSaturation(int[] px) {
        if (px == null || px.length == 0) {
            return 0.0;
        }
        long sum = 0;
        for (int c : px) {
            int r = (c >> 16) & 0xFF;
            int g = (c >> 8) & 0xFF;
            int b = c & 0xFF;
            int max = Math.max(r, Math.max(g, b));
            int min = Math.min(r, Math.min(g, b));
            sum += (max - min);
        }
        return (double) sum / px.length;
    }

    private static int clamp(int v, int min, int max) {
        if (v < min) {
            return min;
        }
        if (v > max) {
            return max;
        }
        return v;
    }
}
