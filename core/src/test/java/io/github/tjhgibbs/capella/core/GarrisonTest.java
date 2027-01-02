package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.*;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.Fortification;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import static org.junit.jupiter.api.Assertions.*;

class GarrisonTest {
    /** The sentry tower has a single-course shell (so a 7-wide tower still has a 5x5 room),
     *  slit loops with dressed sills and heads, and a door under a one-block-proud arch. */
    @Test void sentryTowerHasThinWallsLoopsAndADoor() {
        for(int w:new int[]{7,8,9,13}) for(int h:new int[]{8,17,32}) {
            var p=Presets.get("sentrytower").params(7).set(Params.WIDTH,w).set(Params.HEIGHT,h).set(Params.FURNISHINGS,false);
            Volume v=Fortification.build(p,0);
            int z1=-w/2+w-1;
            assertFalse(v.isAirAt(2,2,z1),"wall");
            assertTrue(v.isAirAt(2,2,z1-1),"single wall course leaves the room clear");
            for(int y=5;y<h-3;y+=5) {
                int x=w/2;
                for(int dy=0;dy<2;dy++) assertTrue(v.isAirAt(x,y+dy,z1),"slit");
                assertFalse(v.isAirAt(x,y-1,z1),"sill");
                assertFalse(v.isAirAt(x,y+2,z1),"head");
            }
            assertFalse(v.isAirAt(-1,h-2,-w/2+2),"corbel head");
            for(int y=0;y<2;y++) assertTrue(v.keyAt(0,y,0).contains("_door"),"door");
            for(int z:new int[]{-1,1}) for(int y=0;y<3;y++) assertFalse(v.isAirAt(0,y,z),"door frame");
            for(int y=0;y<2;y++) for(int z=-1;z<=1;z++) assertTrue(v.isAirAt(-1,y,z),"arch opening");
            assertTrue(v.isAirAt(-1,2,0),"arch crown");
            for(int y=0;y<2;y++) assertTrue(v.isAirAt(1,y,0),"clear behind the door");
            for(int i=0;i<v.paletteSize();i++) assertTrue(Blockstates.domainViolations(v.stateOfId(i)).isEmpty(),v.keyOfId(i));
        }
    }

    @Test void compactTowerLaddersReachSupportedClearExits() {
        for(String id:List.of("sentrytower","timberwatchtower"))
            for(int w:new int[]{7,8,9,13}) for(int h:new int[]{8,17,32}) for(int seed:new int[]{1,7}) {
                var p=Presets.get(id).params(seed).set(Params.WIDTH,w).set(Params.HEIGHT,h);
                int deck=id.equals("sentrytower")?h:h-4;
                Volume v=Fortification.build(p,0);
                for(int y=0;y<deck;y++) {
                    assertTrue(v.keyAt(w-2,y,1).contains("ladder"),id+" "+w+" "+h+" ladder "+y);
                    assertFalse(v.isAirAt(w-1,y,1));
                }
                assertFalse(v.isAirAt(w-3,deck-1,1),id+" exit support");
                for(int y=deck;y<deck+2;y++) assertTrue(v.isAirAt(w-3,y,1),id+" exit headroom");
                for(int y=0;y<2;y++) for(int x=0;x<3;x++) assertTrue(passable(v,x,y,0),id+" entrance");
                assertEquals(p,BuildingParams.decode(p.encode()));
                Volume off=Fortification.build(p.copy().set(Params.ACCESS, Params.Access.NONE),0);
                assertFalse(java.util.stream.IntStream.range(0,off.paletteSize()).anyMatch(i->off.keyOfId(i).contains("ladder")));
                for(int turn=1;turn<4;turn++) {
                    Volume rotated=Fortification.build(p,turn);
                    int x=w-2,z=1;
                    for(int t=0;t<turn;t++){int nx=-z;z=x;x=nx;}
                    assertEquals(new String[]{"west","north","east","south"}[turn],rotated.at(x,0,z).props.get("facing"));
                }
            }
    }

    /** From outside the door by the ladder to every storey and the deck, and nearly all of each floor can be walked to. */
    @Test void compactTowersAreReachedOnEveryStorey() {
        for(String id:List.of("sentrytower","timberwatchtower")) for(int w=7;w<=13;w++) for(int h:new int[]{8,9,12,17,18,25,32}) for(int seed:new int[]{1,7}) {
            Volume v=Fortification.build(Presets.get(id).params(seed).set(Params.WIDTH,w).set(Params.HEIGHT,h),0);
            String tag=id+" w"+w+" h"+h+" seed "+seed;
            int z0=-w/2, deck=id.equals("sentrytower")?h:h-4, levels=0;
            Set<Long> seen=walk(v,0,0,0);
            for(int y=0;y<=deck;y++) {
                int floor=0, standable=0, reached=0;
                for(int x=1;x<w-1;x++) for(int z=z0+1;z<z0+w-1;z++) {
                    if(v.contains(x,y-1,z) && !passable(v,x,y-1,z)) floor++;
                    if(!stand(v,x,y,z) || ladder(v,x,y,z)) continue;
                    standable++;
                    if(seen.contains(key(x,y,z))) reached++;
                }
                // A floor fills the room but for the ladder's hole; furniture does not.
                if(floor<(w-2)*(w-2)-2) continue;
                levels++;
                assertTrue(reached>=8 && reached>=standable*0.9,tag+" level "+y+": "+reached+"/"+standable);
            }
            assertTrue(levels>=1+deck/7,tag+" has "+levels+" levels");
        }
    }

    @Test void garrisonRangesAreTraversableOnEveryStorey() {
        for(String id:List.of("barracks","stables")) for(int w:new int[]{9,10,12,13,21})
            for(int h:new int[]{5,9,10,14,24}) for(int l:new int[]{15,29,65}) {
                var p=Presets.get(id).params(7).set(Params.WIDTH,w).set(Params.HEIGHT,h).set(Params.LENGTH,l);
                Volume v=Fortification.build(p,0);
                String tag=id+" w"+w+" h"+h+" l"+l;
                int z0=-w/2, z1=z0+w-1, storeys=Math.max(1,(h+1)/5);
                // In through the west door, along the ground floor.
                int dz=id.equals("stables") && w<13 ? z0+2 : 0;
                for(int y=0;y<2;y++) assertTrue(passable(v,0,y,dz),tag+" door");
                Set<Long> seen=walk(v,0,0,dz);
                for(int i=0;i<storeys;i++) {
                    int y=5*i, standable=0, reached=0; StringBuilder missed=new StringBuilder();
                    for(int x=1;x<l-1;x++) for(int z=z0+1;z<z1;z++) if(stand(v,x,y,z)) {
                        standable++;
                        if(seen.contains(key(x,y,z))) reached++; else missed.append(" ").append(x).append(",").append(z);
                    }
                    assertTrue(standable>(l-2)*(w-2)/4,tag+" storey "+i+" floor area "+standable);
                    assertTrue(reached>=standable*0.97,tag+" storey "+i+" reached "+reached+"/"+standable+" missed"+missed);
                }
                if(id.equals("stables")) for(int x=0;x<l;x++) {
                    int zc=w>=13?0:z0+2;
                    for(int y=0;y<3;y++) assertTrue(passable(v,x,y,zc),tag+" aisle "+x+","+y);
                }
                assertEquals(p,BuildingParams.decode(p.encode()));
                Volume off=Fortification.build(p.copy().set(Params.FURNISHINGS,false),0);
                for(int i=0;i<off.paletteSize();i++) {
                    String key=off.keyOfId(i);
                    assertFalse(key.contains("_bed") || key.contains("hay_block") || key.contains("cauldron") || key.contains("barrel"),key);
                }
                for(int turn=0;turn<4;turn++) for(int i=0;i<v.paletteSize();i++)
                    assertTrue(Blockstates.domainViolations(v.stateOfId(i)).isEmpty(),v.keyOfId(i));
                assertTrue(Params.applies(Params.LENGTH,p.get(Params.TYPE)));
                assertFalse(Params.applies(Params.FLOOR_HEIGHT,p.get(Params.TYPE)));
            }
    }

    /** In by every door, up at both ends and on into the roof, for somebody who cannot jump except up a ladder. */
    @Test void everyWayIntoAGarrisonRangeReachesItsRoofFloor() {
        for(String id:List.of("barracks","stables")) for(int w:new int[]{11,12,13,16,21}) for(int h:new int[]{9,13,15,24}) for(int l:new int[]{21,26,29,41}) for(boolean furnished:new boolean[]{true,false}) {
            Volume v=Fortification.build(Presets.get(id).params(5).set(Params.WIDTH,w).set(Params.HEIGHT,h).set(Params.LENGTH,l).set(Params.FURNISHINGS,furnished),0);
            String tag=id+" w"+w+" h"+h+" l"+l+" "+furnished;
            boolean stables=id.equals("stables");
            int z0=-w/2, z1=z0+w-1, storeys=(h+1)/5, roof=stables?h+1:5*storeys, door=stables && w<13?z0+2:0;
            List<int[]> doors=new ArrayList<>(List.of(new int[]{0,door}));
            if(stables) doors.add(new int[]{l-1,door});
            else for(int z:new int[]{z0,z1}) doors.add(new int[]{(l-1)/2,z});
            for(int[] d:doors) {
                Set<Long> seen=walk(v,d[0],0,d[1]);
                assertTrue(seen.size()>1,tag+" door "+d[0]+","+d[1]);
                for(int end:new int[]{1,l-4}) {
                    int n=0;
                    for(int x=end;x<end+3;x++) for(int z=z0+1;z<z1;z++) if(seen.contains(key(x,roof,z))) n++;
                    assertTrue(n>0,tag+" roof floor at "+end+" from door "+d[0]+","+d[1]);
                }
            }
        }
    }

    /** The long sides of both mirror about their middle, door, dormers and all. */
    @Test void longSidesMirrorAboutTheirMiddle() {
        for(int l:new int[]{15,20,21,26,29,41,65}) {
            Volume v=Fortification.build(Presets.get("barracks").params(3).set(Params.LENGTH,l),0);
            for(int y=0;y<14;y++) for(int x=0;x<l;x++) for(int z:new int[]{-7,-6,6,7})
                assertEquals(shape(v,x,y,z),shape(v,l-1-x,y,z),"l"+l+" "+x+","+y+","+z);
        }
    }

    /** What sort of block it is, whatever it is made of. */
    private static String shape(Volume v,int x,int y,int z) {
        if(v.isAirAt(x,y,z)) return "";
        String k=v.keyAt(x,y,z).replaceAll("\\[.*","");
        for(String s:List.of("stairs","slab","pane","bars","door")) if(k.contains(s)) return s;
        return "block";
    }

    @Test void barracksAndStablesAreDifferentBuildings() {
        Volume b=Fortification.build(Presets.get("barracks").params(3),0), s=Fortification.build(Presets.get("stables").params(3),0);
        var bk=b.blockCounts(); var sk=s.blockCounts();
        assertTrue(bk.keySet().stream().anyMatch(k->k.contains("campfire")),"barracks chimney");
        assertTrue(bk.keySet().stream().anyMatch(k->k.contains("_bed")),"barracks bunks");
        assertTrue(sk.keySet().stream().anyMatch(k->k.contains("_door")),"stable doors");
        assertTrue(sk.keySet().stream().anyMatch(k->k.contains("ladder")),"hayloft ladder");
        assertFalse(sk.keySet().stream().anyMatch(k->k.contains("_bed")),"two-storey stables keep the loft for hay");
    }

    private static long key(int x,int y,int z){return ((long)(x+512)<<22)|((long)(y+512)<<11)|(z+512);}

    private static boolean passable(Volume v,int x,int y,int z) {
        if(v.isAirAt(x,y,z)) return true;
        String k=v.keyAt(x,y,z);
        return k.contains("carpet") || k.contains("ladder") || k.contains("_door") || k.contains("fence_gate") || k.contains("open=true");
    }

    private static boolean ladder(Volume v,int x,int y,int z){return v.keyAt(x,y,z).contains("ladder");}

    private static boolean stand(Volume v,int x,int y,int z) {
        if(!passable(v,x,y,z) || !passable(v,x,y+1,z)) return false;
        return ladder(v,x,y,z) || !passable(v,x,y-1,z) && v.contains(x,y-1,z);
    }

    /** Cells a player's feet can reach: walking, one-block steps up, drops, and ladders. */
    private static Set<Long> walk(Volume v,int sx,int sy,int sz) {
        Set<Long> seen=new HashSet<>(); ArrayDeque<int[]> q=new ArrayDeque<>();
        q.add(new int[]{sx,sy,sz}); seen.add(key(sx,sy,sz));
        int[][] dirs={{1,0},{-1,0},{0,1},{0,-1}};
        while(!q.isEmpty()) {
            int[] c=q.poll(); int x=c[0],y=c[1],z=c[2];
            List<int[]> next=new ArrayList<>();
            if(ladder(v,x,y,z)) { next.add(new int[]{x,y+1,z}); next.add(new int[]{x,y-1,z}); }
            for(int[] d:dirs) {
                int nx=x+d[0], nz=z+d[1];
                if(stand(v,nx,y,nz)) next.add(new int[]{nx,y,nz});
                else if(passable(v,x,y+2,z) && stand(v,nx,y+1,nz)) next.add(new int[]{nx,y+1,nz});
                else if(passable(v,nx,y,nz) && passable(v,nx,y+1,nz)) {
                    for(int fy=y-1;fy>y-30 && passable(v,nx,fy,nz);fy--) if(stand(v,nx,fy,nz)) { next.add(new int[]{nx,fy,nz}); break; }
                }
            }
            for(int[] n:next) if(stand(v,n[0],n[1],n[2]) && seen.add(key(n[0],n[1],n[2]))) q.add(n);
        }
        return seen;
    }
}
