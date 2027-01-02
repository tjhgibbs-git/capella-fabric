package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Buildings that fall into ruin after they have been joined up in Compose. */
class RuinedPieceTest {
    private static final int LAND = 80;

    private static Piece piece(Project p, String preset, int x, int turns, long seed) {
        Piece q = Piece.of(preset, Presets.get(preset).params(seed));
        q.x = x;
        q.turns = turns;
        return p.add(q);
    }

    private static Walker.World world(Composer.Result r) {
        return (x, y, z) -> {
            int id = r.cells().get(x, y, z);
            return id != 0 ? StateIds.name(id) : y <= LAND ? "minecraft:stone" : "minecraft:air";
        };
    }

    /** The ghost is drawn from the same shape the server builds, so a ruin has to come out of both alike, whichever way it is turned. */
    @Test
    void theGhostIsTheRuinThatIsBuilt() {
        for (int turns = 0; turns < 4; turns++) {
            BuildingParams p = Presets.get("townhouse").params(4).set(Params.RUINATION, Ruination.RUINED);
            var ghost = Composer.shape(p.encode(), turns).volume();
            var again = new Composer();
            Project project = new Project();
            Piece a = Piece.of("townhouse", p);
            a.turns = turns;
            project.add(a);
            Composer.Result r = again.compose(project, Ground.of((x, z) -> LAND));
            int y0 = r.pieces().get(a.id).y(), wrong = 0;
            for (int y = ghost.originY; y < ghost.height; y++) for (int z = 0; z < ghost.length; z++) for (int x = 0; x < ghost.width; x++) {
                String want = ghost.get(x, y, z), got = world(r).at(x - ghost.originX, y0 + y - ghost.originY, z - ghost.originZ);
                if (!StateIds.isAir(want) && !want.equals(got)) wrong++;
            }
            assertEquals(0, wrong, "turned " + turns);
        }
    }

    /** A fountain keeps every drop where it was when it is set in a site, whole or broken. */
    @Test
    void aFountainIsTheSameInCompose() {
        for (String id : List.of("marketfountain", "grandfountain", "palacefountain", "wallfountain", "washhouse", "villagewell", "wellhouse")) for (Ruination state : Ruination.values()) {
            BuildingParams p = Presets.get(id).params(4).set(Params.RUINATION, state);
            var ghost = Composer.shape(p.encode(), 1).volume();
            Project project = new Project();
            Piece a = Piece.of(id, p);
            a.turns = 1;
            project.add(a);
            Composer.Result r = new Composer().compose(project, Ground.of((x, z) -> LAND));
            int y0 = r.pieces().get(a.id).y(), wrong = 0;
            for (int y = 0; y < ghost.height; y++) for (int z = 0; z < ghost.length; z++) for (int x = 0; x < ghost.width; x++) {
                String want = ghost.get(x, y, z), got = world(r).at(x - ghost.originX, y0 + y - ghost.originY, z - ghost.originZ);
                if (!StateIds.isAir(want) && !want.equals(got) || StateIds.isAir(want) && got.contains("water")) wrong++;
            }
            assertEquals(0, wrong, id + " " + state);
        }
    }

    /** A link made between whole buildings finds the nearest floor that is left, or says why it cannot be built. Its ends always meet a floor. */
    @Test
    void linksFollowABuildingIntoRuin() {
        List<String> wrong = links(false);
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void linksLeaveNoPartOfARuinInTheAir() {
        List<String> wrong = links(true);
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    /** What is wrong with links whose buildings fall down after they were made: their ends, or blocks they leave hanging. */
    private static List<String> links(boolean hanging) {
        int built = 0, tried = 0;
        List<String> wrong = new ArrayList<>();
        for (String preset : new String[]{"squarekeep", "warehouse"}) for (Link.Kind kind : new Link.Kind[]{Link.Kind.ARCADE, Link.Kind.TRESTLE, Link.Kind.GALLERY}) {
            for (long seed = 1; seed <= 2; seed++) {
                Project p = new Project();
                Piece a = piece(p, preset, 0, 2, seed), b = piece(p, preset, 80, 0, seed + 5);
                a.fit = b.fit = Piece.Fit.FOUNDATION;
                Composer c = new Composer();
                Composer.Result r = c.compose(p, Ground.of((x, z) -> LAND));
                Socket[] s = Composer.pair(r.pieces().get(a.id).sockets(), r.pieces().get(b.id).sockets(), kind);
                assertNotNull(s, preset + " " + kind);
                Link k = new Link();
                k.kind = kind;
                k.width = kind.defaultWidth();
                k.a = Link.End.socket(a.id, s[0].id());
                k.b = Link.End.socket(b.id, s[1].id());
                p.add(k);
                for (Ruination state : new Ruination[]{Ruination.INTACT, Ruination.WEATHERED, Ruination.BREACHED, Ruination.RUINED, Ruination.REMNANTS}) {
                    for (Piece q : new Piece[]{a, b}) {
                        Piece ruined = q.copy();
                        ruined.params = q.building().set(Params.RUINATION, state).encode();
                        p.replace(ruined);
                    }
                    r = c.compose(p, Ground.of((x, z) -> LAND));
                    tried++;
                    String what = preset + " " + seed + " " + kind + " " + state;
                    if (!r.links().get(k.id).problem().isEmpty()) continue;
                    built++;
                    for (Link.End e : new Link.End[]{k.a, k.b}) {
                        Socket at = Sockets.resolve(r.pieces().get(e.piece).sockets(), e.socket);
                        int in = at.depth() + 1;
                        // A worn floor may lie half a block lower.
                        boolean stands = false;
                        for (int y = at.y() - 1; y <= at.y(); y++) stands |= !Double.isNaN(Walker.stand(world(r), at.x() - at.dx() * in, y, at.z() - at.dz() * in));
                        if (!stands) wrong.add(what + ": nothing to step on to at " + at);
                    }
                    if (!hanging) continue;
                    Project apart = p.copy();
                    apart.links.clear();
                    // Some links have ties and lantern beams of their own that touch nothing, between whole buildings too. What
                    // counts here is that no block of a building is left hanging where a link has cut its way in.
                    Composer.Result alone = new Composer().compose(apart, Ground.of((x, z) -> LAND));
                    Set<Long> before = adrift(alone), stood = cells(alone);
                    int fallen = 0;
                    for (long cell : adrift(r)) if (!before.contains(cell) && stood.contains(cell)) fallen++;
                    if (fallen > 0) wrong.add(what + ": " + fallen + " blocks of a building in the air");
                }
            }
        }
        assertTrue(built >= tried * 0.7, built + " of " + tried + " links still stand");
        return wrong;
    }

    private static Set<Long> cells(Composer.Result r) {
        Set<Long> all = new HashSet<>();
        r.cells().forEach((x, y, z, id) -> {
            if (!StateIds.isAir(StateIds.name(id)) && !StateIds.name(id).contains(":light")) all.add(Ground.cell(x, y, z));
        });
        return all;
    }

    /** Blocks with no chain of others down to the land. */
    private static Set<Long> adrift(Composer.Result r) {
        Set<Long> loose = cells(r);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        r.cells().forEach((x, y, z, id) -> {
            if (y <= LAND + 1 && loose.remove(Ground.cell(x, y, z))) q.add(new int[]{x, y, z});
        });
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                int[] n = {c[0] + d[0], c[1] + d[1], c[2] + d[2]};
                if (loose.remove(Ground.cell(n[0], n[1], n[2]))) q.add(n);
            }
        }
        return loose;
    }
}
