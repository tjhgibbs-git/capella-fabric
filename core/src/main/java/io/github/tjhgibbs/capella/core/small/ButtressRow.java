package io.github.tjhgibbs.capella.core.small;

/**
 * Flying buttresses on their own, to set against any wall: after Amiens and Cologne, a pier that steps in as it climbs and ends in an
 * open canopy under a spirelet, and arches that rise from it to the wall with a straight coping over them and slots between the two.
 * Where they meet the wall a shaft carries them to the ground, so that they stand by themselves too.
 *
 * <p>The wall is to the east; {@code d} counts outwards from it.
 */
final class ButtressRow {
    private final Masses b;
    private final Mason m;
    private final Style s;
    private final int wall, half, head, reach, wide;

    ButtressRow(Masses b, int length, int width, int height) {
        this.b = b;
        m = b.m;
        s = b.s;
        wall = Math.clamp(length, 8, 25) - 1;
        half = width / 2;
        head = Math.max(12, height);
        // A tall pier needs breadth, or it looks like a pole.
        wide = head >= 30 && length >= 15 && width >= 9 ? 2 : 1;
        // A low wall cannot take an arch from far off: its pier stands closer in.
        reach = Math.min(wall - 2 - wide, 2 + (head - 5) * 3 / 4);
    }

    void build() {
        int bays = Math.max(half >= 4 ? 1 : 0, (int) Math.round(2.0 * (half - wide) / (8 + wide)));
        for (int i = 0; i <= bays; i++) {
            int z = bays == 0 ? 0 : i * 2 <= bays ? wide - half + offset(i, bays) : half - wide - offset(bays - i, bays);
            one(z);
        }
    }

    private int offset(int i, int bays) {
        return (int) Math.round(i * 2.0 * (half - wide) / bays);
    }

    private int span() {
        return reach - wide;
    }

    /** How far the coping of an arch has come down at {@code d}, and how far its underside has. */
    private int coping(int d) {
        return (int) Math.round(d * 0.62);
    }

    private int soffit(int d) {
        double u = (d + 0.5) / span() * 0.96;
        return 3 + (int) Math.round(span() * 1.05 * (1 - Math.sqrt(1 - u * u)));
    }

    private void one(int z) {
        int top = Math.max(9, head - coping(span()) + 1);
        pier(z, top);
        canopy(z, top);
        int tiers = head >= 56 ? 3 : head >= 26 ? 2 : 1, apart = Math.max(coping(span()) + 7, top / tiers);
        shaft(z);
        for (int k = 0; k < tiers; k++) {
            int at = head - k * apart;
            if (k > 0 && at - soffit(span() - 1) < 5) break;
            arch(z, at);
        }
    }

    /** From broad at the foot to slender at the head: each stage a block less deep, under a sloping ledge, and sunk panels in its sides. */
    private void pier(int z, int top) {
        int stages = top >= 40 ? 4 : top >= 14 ? 3 : 2;
        for (int i = 0, from = -1; i < stages; i++) {
            int to = i == stages - 1 ? top : top * (i + 1) * (i + 5) / (stages * (stages + 4)), out = wide + (wide == 2 || stages < 4 ? stages : 3) - 1 - i;
            out = Math.min(out, wide + 2);
            int in = -wide;
            for (int y = from; y <= to; y++) for (int d = in; d <= out; d++) for (int c = -wide; c <= wide; c++) {
                int x = wall - reach - d, pz = z + c;
                boolean corner = Math.abs(c) == wide && (d == in || d == out), last = y == to;
                boolean side = Math.abs(c) == wide && !corner && d != in && d < out, front = d == out && !corner;
                boolean sunk = to - Math.max(from, 0) >= 9 && y > Math.max(from, 0) + 2 && y < to - 2 && (side || front) && (wide == 2 || front || d == (in + out) / 2);
                if (y <= 0) b.plinth(x, y, pz);
                else if (last) b.trim(x, y, pz);
                else if (sunk) {
                    String back = front ? "east" : Mason.dir(0, -Integer.signum(c));
                    if (y == to - 3) b.stairs(s.trim, x, y, pz, back, true);
                    else if (y == Math.max(from, 0) + 3) b.stairs(s.trim, x, y, pz, back, false);
                } else if (corner && y % 4 < 2) b.trim(x, y, pz);
                else b.set(b.calm, x, y, pz);
            }
            // Rain runs off each step.
            if (i + 1 < stages) for (int c = -wide; c <= wide; c++) b.stairs(s.trim, wall - reach - out, to + 1, z + c, "east", false);
            if (i == 0) foot(z, in, out);
            b.glow(wall - reach - out - 1, to - 2, z);
            from = to + 1;
            if (i + 1 < stages) for (int c = -wide; c <= wide; c++) for (int d = in; d < out; d++) b.set(b.calm, wall - reach - d, to + 1, z + c);
        }
        string(z, top, -wide, wide);
    }

    /** A plinth that spreads a little on to the ground. */
    private void foot(int z, int in, int out) {
        for (int d = in; d <= out + 1; d++) for (int c = -wide - 1; c <= wide + 1; c++) {
            boolean side = Math.abs(c) > wide;
            if (!side && d <= out) continue;
            int x = wall - reach - d;
            if (x < 0) continue;
            b.plinth(x, -1, z + c);
            b.stairs(s.plinth, x, 0, z + c, side && d <= out ? Mason.dir(0, -Integer.signum(c)) : "east", false);
        }
    }

    /** A moulding all round the head of the pier. */
    private void string(int z, int y, int in, int out) {
        for (int d = in - 1; d <= out + 1; d++) for (int c = -wide - 1; c <= wide + 1; c++) {
            boolean side = Math.abs(c) > wide, end = d < in || d > out;
            int x = wall - reach - d;
            if (side == end || !m.air(x, y, z + c)) continue;
            b.stairs(s.trim, x, y, z + c, side ? Mason.dir(0, -Integer.signum(c)) : d > out ? "east" : "west", true);
        }
    }

    /** Four corner posts, a figure between them, a gable to each side, and a spirelet. */
    private void canopy(int z, int top) {
        int cx = wall - reach, high = wide == 2 ? head >= 44 ? 5 : 4 : head >= 20 ? 4 : 3, y = top + 1;
        for (int d = -wide; d <= wide; d++) for (int c = -wide; c <= wide; c++) {
            boolean corner = Math.abs(c) == wide && Math.abs(d) == wide, edge = Math.abs(c) == wide || Math.abs(d) == wide;
            if (corner) for (int k = 0; k < high; k++) b.trim(cx - d, y + k, z + c);
            if (edge && !corner) {
                String in = Math.abs(c) == wide ? Mason.dir(0, -Integer.signum(c)) : Mason.dir(Integer.signum(d), 0);
                b.stairs(s.trim, cx - d, y + high - 1, z + c, in, true);
            }
            b.trim(cx - d, y + high, z + c);
        }
        // The figure: a robe and a head, on a little block.
        b.trim(cx, y, z);
        b.trimWall(cx, y + 1, z);
        if (high > 3) b.trimWall(cx, y + 2, z);
        // A gable over each opening, and the spirelet going up between them.
        int roof = y + high + 1, tall = wide == 2 ? head >= 44 ? 11 : 8 : 5;
        double foot = wide * 1.5 + 0.1;
        for (int k = 0; k < tall; k++) for (int d = -wide; d <= wide; d++) for (int c = -wide; c <= wide; c++) {
            // Measured so that it is eight-sided above its first course.
            double r = Math.max(Math.abs(d), Math.abs(c)) + 0.5 * Math.min(Math.abs(d), Math.abs(c)), at = foot * (1 - k / (double) tall);
            if (r > at) continue;
            int x = cx - d;
            boolean edge = r > at - foot / tall && r > 0;
            if (!edge) b.set(s.roof, x, roof + k, z + c);
            else if (Math.abs(d) != Math.abs(c)) b.stairs(s.roof, x, roof + k, z + c, Math.abs(c) > Math.abs(d) ? Mason.dir(0, -Integer.signum(c)) : Mason.dir(Integer.signum(d), 0), false);
            else b.set(s.roof, x, roof + k, z + c);
        }
        for (int c = -1; c <= 1; c += 2) {
            corner(cx - wide, roof, z + c * wide);
            corner(cx + wide, roof, z + c * wide);
        }
        b.finial(cx, roof + tall, z);
    }

    private void corner(int x, int y, int z) {
        b.trim(x, y, z);
        b.trimWall(x, y + 1, z);
        if (wide == 2) b.trimWall(x, y + 2, z);
    }

    /** Against the wall, from the ground to the highest arch: a flat shaft with a slimmer one on either side. */
    private void shaft(int z) {
        for (int y = -1; y <= head; y++) for (int c = -1; c <= 1; c++) {
            if (y <= 0) b.plinth(wall, y, z + c);
            else if (c == 0) b.set(b.calm, wall, y, z);
            else if (y == 1 || y >= head - 1) b.trim(wall, y, z + c);
            else b.trimWall(wall, y, z + c);
        }
    }

    private void arch(int z, int at) {
        int span = span();
        for (int d = 1; d < span; d++) {
            int x = wall - d, line = at - coping(d), low = at - soffit(d), before = at - coping(d - 1);
            boolean open = line - low >= 6 && d % 2 == 0 && d < span - 1;
            for (int y = low; y <= line; y++) {
                if (y == low || y >= line) b.trim(x, y, z);
                else if (open && y > low + 1 && y < line - 1) continue;
                else b.set(b.calm, x, y, z);
            }
            // The coping: smooth where it is level, a step where it drops.
            if (before > line) b.stairs(s.trim, x, line + 1, z, "east", false);
            else m.slab(x, line + 1, z, s.trim.slab(b.seed, x, line + 1, z, 0), false);
            for (int c = -1; c <= 1; c += 2) b.stairs(s.trim, x, line, z + c, Mason.dir(0, -c), true);
            // The underside is chamfered where it steps.
            int next = d + 1 < span ? at - soffit(d + 1) : low;
            if (next < low && m.air(x, low - 1, z)) b.stairs(s.trim, x, low - 1, z, "west", true);
        }
        // A block where it starts from the pier, and one where it bears on the wall.
        int x = wall - span, low = at - soffit(span - 1);
        b.stairs(s.trim, x + 1, low - 1, z, "west", true);
        for (int c = -1; c <= 1; c++) b.trim(wall, at, z + c);
        for (int c = -1; c <= 1; c++) b.trim(wall, at - soffit(0), z + c);
    }
}
