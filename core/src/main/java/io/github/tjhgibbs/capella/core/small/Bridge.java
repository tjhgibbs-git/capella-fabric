package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.*;
import io.github.tjhgibbs.capella.core.raster.Volume;

/** Deck datum is y=0 at the centre of the west landing; supports extend below it.
 * All forms use the selected castle stone/timber suite and keep a two-high clear roadway.
 */
public final class Bridge {
    private final BuildingParams p;
    private final Mason m;
    private final Style s;
    /** The wall stone without its odd blocks: piers and pylons are broad surfaces. */
    private final Style.Mix wall;
    private final int l, w, h, z0, z1;
    /** Whether the bridge lies along the grid, where fences and ladders hold together. */
    private final boolean square;

    private Bridge(BuildingParams source) {
        p=source.copy(); Params.clampSizes(p);
        l=p.integer(Params.LENGTH); w=p.integer(Params.WIDTH); h=p.integer(Params.HEIGHT);
        z0=-w/2; z1=z0+w-1;
        m=new Mason(p.seed()); s=Style.of(p.get(Params.STONE));
        wall=s.wall.without("stone","mossy_stone_bricks","mud_bricks","chiseled_sandstone","diorite","packed_ice_bricks","cobbled_deepslate");
        square=p.integer(Params.BRIDGE_HEADING)%4==0;
    }

    public static Volume build(BuildingParams p, int turns) {
        if (!p.get(Params.TYPE).bridge()) throw new IllegalArgumentException("Not a bridge");
        if (p.get(Params.TYPE)==Params.BuildingType.GOTHIC_BRIDGE || p.get(Params.TYPE)==Params.BuildingType.STONE_VIADUCT) {
            BuildingParams q=p.copy(); Params.clampSizes(q);
            return GothicBridge.build(q,Math.floorMod(q.integer(Params.BRIDGE_HEADING),16)+4*Math.floorMod(turns,4));
        }
        Bridge b=new Bridge(p); b.build();
        return b.m.offsetColumns(b::deckBase).toVolumeHeading(Math.floorMod(p.integer(Params.BRIDGE_HEADING),16)+4*Math.floorMod(turns,4));
    }

    /** Gallery walking levels of a Gothic bridge, bridge frame before the grade; empty otherwise. */
    public static int[] galleryLevels(BuildingParams p) {
        if (p.get(Params.TYPE)!=Params.BuildingType.GOTHIC_BRIDGE) return new int[0];
        BuildingParams q=p.copy(); Params.clampSizes(q);
        return GothicBridge.galleryLevels(q);
    }

    /** Gate towers or houses on a bridge: {first column, last column, floors...} each, in its own frame with the grade in. */
    public static java.util.List<int[]> buildings(BuildingParams p) {
        BuildingParams q=p.copy(); Params.clampSizes(q);
        return p.get(Params.TYPE)==Params.BuildingType.GOTHIC_BRIDGE ? GothicBridge.buildings(q) : java.util.List.of();
    }

    /** The top of each arcade a bridge stands on, bridge frame before the grade, lowest first; the last is the deck's at 0. */
    public static int[] tierTops(BuildingParams p) {
        BuildingParams q=p.copy(); Params.clampSizes(q);
        return p.get(Params.TYPE)==Params.BuildingType.GOTHIC_BRIDGE ? GothicBridge.tierTops(q) : new int[]{0};
    }

    /** How far the grade lifts the deck, in whole blocks, at a place along the bridge. */
    public static int lift(BuildingParams p,int x) {
        BuildingParams q=p.copy(); Params.clampSizes(q);
        return Math.floorDiv((int)Math.round(2.0*Math.clamp(x,0,q.integer(Params.LENGTH)-1)*q.integer(Params.BRIDGE_SLOPE)/100.0),2);
    }

    /** Half-block terraces keep steps at or below the player's normal step height.
     * The 25% limit spaces terraces far enough apart even after diagonal inverse sampling.
     * Aprons are level with their respective landing, including descending bridges.
     */
    private int halfRise(int x) {
        return (int)Math.round(2.0*Math.clamp(x,0,l-1)*p.integer(Params.BRIDGE_SLOPE)/100.0);
    }

    private int deckBase(int x) { return Math.floorDiv(halfRise(x),2); }

    private void stone(int x,int y,int z,boolean trim) {
        m.set(x,y,z,(trim?s.trim:wall).block(p.seed(),x,y,z,0));
    }

    private void log(int x,int y,int z,String axis) { m.set(x,y,z,s.timberLog,"axis",axis); }

    private void stair(int x,int y,int z,String up,boolean top) {
        m.stairs(x,y,z,s.trim.stairs(p.seed(),x,y,z,0),up,top);
    }

    private void brace(int x,int y,int z,String up) { m.stairs(x,y,z,s.timberStairs,up,true); }

    private void build() {
        boolean hung=p.get(Params.TYPE)==Params.BuildingType.SUSPENSION_BRIDGE;
        // The full-block deck survives diagonal rasterisation without slab-height changes.
        for(int x=-1;x<=l;x++) for(int z=z0;z<=z1;z++) {
            if(z>z0 && z<z1) m.set(x,-1,z,s.timber); else { log(x,-1,z,"x"); rail(x,z); }
        }
        for(int x:new int[]{0,l-4}) abutment(x);
        if(hung) suspension(); else trestle();
        // Add the half terraces above the full structural deck, before shifting columns.
        // The roadway uses slabs rather than cardinal stairs so all sixteen headings work.
        for(int x=-1;x<=l;x++) if(Math.floorMod(halfRise(x),2)==1)
            for(int z=z0+1;z<z1;z++) m.slab(x,0,z,s.timberSlab,false);
    }

    /** Posts and two rails. Off the grid a fence would lose its arms, so the rails are boarded there. */
    private void rail(int x,int z) {
        if(fromEnd(x)%4==0) { log(x,0,z,"y"); log(x,1,z,"y"); return; }
        m.set(x,0,z,square?s.timberFence:s.timber);
        m.slab(x,1,z,s.timberSlab,false);
    }

    /** Distance in from the nearer end, so that patterns mirror about mid-span. */
    private int fromEnd(int x) { return Math.min(x+1,l-x); }

    /** The stone the deck lands on: four blocks deep, battered at the foot, with dressed quoins and a coping the road beams bear on. */
    private void abutment(int from) {
        for(int x=from;x<from+4;x++) for(int z=z0-1;z<=z1+1;z++) for(int y=-h;y<-1;y++) {
            boolean quoin=(x==from || x==from+3) && (z==z0-1 || z==z1+1);
            m.set(x,y,z,(y==-h?s.plinth:y==-2||quoin?s.trim:wall).block(p.seed(),x,y,z,0));
        }
        for(int x=from;x<from+4;x++) { stair(x,-1,z0-1,"south",false); stair(x,-1,z1+1,"north",false); }
        int foot=h>=12?2:1;
        for(int x=from;x<from+4;x++) for(int side:new int[]{-1,1}) {
            int z=side<0?z0-2:z1+2;
            for(int y=-h;y<-h+foot-1;y++) m.set(x,y,z,s.plinth.block(p.seed(),x,y,z,0));
            stair(x,-h+foot-1,z,side<0?"south":"north",false);
        }
        int face=from==0?from+4:from-1;
        for(int z=z0-1;z<=z1+1;z++) {
            for(int y=-h;y<-h+foot-1;y++) m.set(face,y,z,s.plinth.block(p.seed(),face,y,z,0));
            stair(face,-h+foot-1,z,from==0?"west":"east",false);
        }
    }

    // ---- Suspension bridge ---------------------------------------------------------------------

    /** Where the cables hang from: the pylons' height over the deck. */
    private int pylon() { return Math.clamp(h,8,24); }

    /**
     * Castellated pylons, as Telford gave the bridge under Conwy Castle, with a walk over the road between them. The cables are
     * laid by half blocks, one slab thick where they hang flat, so that the sweep reads as a line and not as a stack of blocks.
     */
    private void suspension() {
        int a=Math.max(3,l/5), b=l-1-a, top=pylon();
        // Hangers mirror about mid-span; each rises on a chain from a rail post.
        for(int x=0;x<l;x++) for(int z:new int[]{z0,z1}) {
            log(x,-2,z,"x");
            int here=cable(x,a,b), low=Math.min(here,Math.min(x>0?cable(x-1,a,b):here,x<l-1?cable(x+1,a,b):here)+1);
            for(int y=Math.floorDiv(low,2);y<=Math.floorDiv(here,2);y++) {
                boolean under=2*y>=low, over=2*y+1<=here;
                if(under && over) m.set(x,y,z,CABLE+"s"); else m.slab(x,y,z,CABLE+"_slab",over);
            }
            if(Math.min(x,l-1-x)%3!=0 || x<2 || x>l-3) continue;
            log(x,0,z,"y"); log(x,1,z,"y");
            for(int y=2;y<Math.floorDiv(low,2);y++) m.set(x,y,z,"minecraft:iron_chain","axis","y");
            // Stiffening cross-beams frame the underside.
            if(z==z0) for(int dz=z0;dz<=z1;dz++) log(x,-2,dz,"z");
        }
        // Anchor blocks at each landing take the cable ends.
        for(int end:new int[]{0,1}) for(int side:new int[]{-1,1}) for(int k=0;k<=1;k++) {
            int z=(side<0?z0:z1)+k*side;
            for(int i=-1;i<=1;i++) {
                int x=end==0?i:l-1-i;
                for(int y=k==0?0:-1;y<=(i<1?2:1);y++) stone(x,y,z,y==2);
                if(i<1) m.slab(x,3,z,s.trim.slab(p.seed(),x,3,z,0),false); else stair(x,2,z,end==0?"west":"east",false);
            }
            if(k==1) m.set(end==0?0:l-1,3,z,"minecraft:lantern","hanging","false");
        }
        for(int x:new int[]{a,b}) pylon(x,top);
    }

    private static final String CABLE="minecraft:deepslate_tile";

    private void pylon(int at,int top) {
        int za=z0-2, zb=z1+2, walk=top+2, foot=-h+Math.max(2,h/3);
        for(int z=za;z<=zb;z++) {
            boolean leg=z<=z0 || z>=z1;
            int off=Math.min(z-z0,z1-z); // in from the legs' road side
            for(int dx=-1;dx<=1;dx++) for(int y=-h;y<walk;y++) {
                int x=at+dx;
                // A round arch over the road: the haunch steps in from the legs.
                int arch=Math.min(top-3,top-5+Math.min(off,3));
                if(!leg && y>=0 && y<arch) continue;
                if(!leg && y<-4) continue;
                if(!leg && y==-1) continue;
                boolean quoin=(z==za || z==zb || z==z0 || z==z1) && dx!=0;
                boolean dressed=quoin || y==walk-1 || y==-2 || !leg && y==arch;
                m.set(x,y,z,(y==-h?s.plinth:dressed?s.trim:wall).block(p.seed(),x,y,z,0));
                if(!leg && y==arch && off<=3 && off>0 && y>top-5) stair(x,y-1,z,z<0?"north":"south",true);
            }
            // The legs are broader below.
            if(leg) for(int dx:new int[]{-2,2}) {
                for(int y=-h;y<foot;y++) m.set(at+dx,y,z,(y==-h?s.plinth:wall).block(p.seed(),at+dx,y,z,0));
                stair(at+dx,foot,z,dx<0?"east":"west",false);
            }
            // The walk over the road, its battlements carried out on corbels.
            for(int dx:new int[]{-2,2}) {
                stair(at+dx,walk-1,z,dx<0?"east":"west",true);
                stone(at+dx,walk,z,false);
                if(Math.min(z-za,zb-z)%3!=2) { stone(at+dx,walk+1,z,false); m.slab(at+dx,walk+2,z,s.trim.slab(p.seed(),at+dx,walk+2,z,0),false); }
            }
        }
        for(int z:new int[]{za-1,zb+1}) for(int dx=-2;dx<=2;dx++) {
            stair(at+dx,walk-1,z,z<0?"south":"north",true);
            stone(at+dx,walk,z,false);
            if(dx!=0) { stone(at+dx,walk+1,z,false); m.slab(at+dx,walk+2,z,s.trim.slab(p.seed(),at+dx,walk+2,z,0),false); }
        }
        for(int z:new int[]{za-1,zb+1}) for(int dx:new int[]{-1,1}) for(int y=-h;y<foot;y++) if(h>=12)
            m.set(at+dx,y,z,(y==-h?s.plinth:wall).block(p.seed(),at+dx,y,z,0));
        for(int z:new int[]{za-1,zb+1}) if(h>=12) for(int dx=-1;dx<=1;dx++) {
            for(int y=-h;y<foot;y++) m.set(at+dx,y,z,(y==-h?s.plinth:wall).block(p.seed(),at+dx,y,z,0));
            stair(at+dx,foot,z,z<0?"south":"north",false);
        }
        int mid=z0+w/2;
        m.set(at,Math.min(top-4,top-6+Math.min(3,Math.min(mid-z0,z1-mid))),mid,"minecraft:lantern","hanging","true");
        // Off the grid a ladder may come away from its wall, and the pylons stay solid.
        if(!square) return;
        for(int side:new int[]{-1,1}) {
            int z=side<0?z0:z1, lift=Math.floorMod(halfRise(at),2);
            for(int y=0;y<walk;y++) {
                if(y<2+lift) m.clear(at,y,z);
                m.clear(at,y,z+side);
                if(y>=lift) m.set(at,y,z+side,"minecraft:ladder","facing",side<0?"south":"north");
            }
            if(lift==1) for(int k=0;k<2;k++) m.slab(at,0,z+k*side,s.trim.slab(p.seed(),at,0,z+k*side,0),false);
            stone(at,2+lift,z,true);
        }
        m.set(at-1,walk,mid,"minecraft:barrel","facing","up");
        m.set(at+1,walk,mid,"minecraft:barrel","facing","up");
        m.set(at+1,walk+1,mid,"minecraft:lantern","hanging","false");
    }

    /** The cable's top at a place along the bridge, in half blocks over the deck's own whole-block grade. */
    private int cable(int x,int a,int b) {
        double top=pylon();
        double t=x<a?x/(double)a:(l-1-x)/(double)a, q=2.0*(x-a)/(b-a)-1;
        // The sag bottoms out clear of head height so mid-span keeps open sight lines.
        double low=Math.min(top-1,Math.max(4,top/3));
        double y=x<a || x>b?2.5+(top-2.5)*(0.8*t+0.2*t*t):low+(top-low)*q*q;
        return (int)Math.round(2*y)+Math.floorMod(halfRise(x),2);
    }

    // ---- Timber trestle ------------------------------------------------------------------------

    /**
     * Bents of three posts between raking outer legs, sills on stone footings, and a crossbeam with wales along both faces at every
     * lift; struts spread from each bent to the road beams. Every other bent carries a refuge with the line's water butt.
     */
    private void trestle() {
        int bays=Math.max(2,(int)Math.round((l-7)/8.0));
        java.util.List<Integer> bents=new java.util.ArrayList<>();
        for(int i=1;i<bays;i++) {
            int k=Math.min(i,bays-i), x=3+(int)Math.round(k*(l-7.0)/bays);
            bents.add(k==i?x:l-1-x);
        }
        if(bays%2==0 && l%2==0) bents.add(l/2);
        int lifts=Math.max(1,(h-3)/6);
        for(int x:bents) {
            for(int y=-h;y<-2;y++) {
                int out=rake(y);
                java.util.List<Integer> posts=new java.util.ArrayList<>(java.util.List.of(z0-out,z1+out));
                if(out>0) { posts.add(z0); posts.add(z1); }
                posts.add(z0+w/2); if(w%2==0) posts.add(z0+w/2-1);
                for(int z:posts) if(y==-h) stone(x,y,z,true); else log(x,y,z,"y");
            }
            for(int z=z0-1;z<=z1+1;z++) log(x,-2,z,"z");
            for(int i=0;i<lifts;i++) {
                int y=i==0?-h+1:-h+1+i*(h-3)/lifts, out=rake(y);
                for(int z=z0-out-1;z<=z1+out+1;z++) if(i>0 || z>=z0-out && z<=z1+out) log(x,y,z,"z");
            }
            // Footings reach a block either way along the span.
            for(int dx:new int[]{-1,1}) for(int z:new int[]{z0-rake(-h),z1+rake(-h)}) stair(x+dx,-h,z,dx<0?"east":"west",false);
        }
        for(int x=4;x<l-4;x++) for(int z:new int[]{z0,z1}) {
            log(x,-2,z,"x");
            for(int i=1;i<lifts;i++) {
                int y=-h+1+i*(h-3)/lifts, zz=z==z0?z0-rake(y):z1+rake(y);
                if(!bents.contains(x)) log(x,y,zz,"x");
            }
        }
        // Struts, each course a step nearer the post.
        int reach=Math.min(3,h-4);
        for(int x:bents) for(int z:new int[]{z0,z1}) for(int k=1;k<=reach;k++) for(int dir:new int[]{-1,1}) {
            int xx=x+dir*k, y=-3-(reach-k);
            if(!m.air(xx,y,z)) continue;
            if(k<reach) log(xx,y,z,"y");
            brace(xx,y-(k<reach?1:0),z,dir<0?"east":"west");
        }
        for(int x:new int[]{4,l-5}) for(int z:new int[]{z0,z1}) if(h>=6 && m.air(x,-3,z)) brace(x,-3,z,x==4?"west":"east");
        for(int i=0;i<bents.size();i++) refuge(bents.get(i));
        for(int x:new int[]{-1,l}) for(int z:new int[]{z0,z1}) lamp(x,z);
    }

    /** How far the outer legs have spread from the road's edge at this level. */
    private int rake(int y) { return Math.clamp((-3-y)/4,0,3); }

    private void lamp(int x,int z) {
        log(x,0,z,"y"); log(x,1,z,"y");
        m.set(x,2,z,"minecraft:lantern","hanging","false");
    }

    /** A step aside over a bent, railed, with room for one to stand behind a barrel. */
    private void refuge(int x) {
        if(l<25) return;
        for(int side:new int[]{-1,1}) {
            int z=side<0?z0:z1;
            for(int k=1;k<=2;k++) for(int dx=-2;dx<=2;dx++) {
                int zz=z+k*side;
                m.set(x+dx,-1,zz,s.timber);
                if(k==2 || Math.abs(dx)==2) { m.set(x+dx,0,zz,s.timber); m.slab(x+dx,1,zz,s.timberSlab,false); }
                else if(Math.floorMod(halfRise(x+dx),2)==1) m.slab(x+dx,0,zz,s.timberSlab,false);
            }
            for(int dx=-1;dx<=1;dx++) {
                m.clear(x+dx,0,z); m.clear(x+dx,1,z);
                if(Math.floorMod(halfRise(x+dx),2)==1) m.slab(x+dx,0,z,s.timberSlab,false);
            }
            m.set(x+side,0,z+side,"minecraft:barrel","facing","up");
            for(int dx:new int[]{-2,2}) lamp(x+dx,z+2*side);
            log(x,-2,z+2*side,"z");
            log(x,-2,z+side,"z");
            brace(x,-3,z+side,side<0?"south":"north");
        }
    }
}
