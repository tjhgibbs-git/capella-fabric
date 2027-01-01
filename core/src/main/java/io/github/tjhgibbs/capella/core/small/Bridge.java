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
    private final int l, w, h, z0, z1;

    private Bridge(BuildingParams source) {
        p=source.copy(); Params.clampSizes(p);
        l=p.integer(Params.LENGTH); w=p.integer(Params.WIDTH); h=p.integer(Params.HEIGHT);
        z0=-w/2; z1=z0+w-1;
        m=new Mason(p.seed()); s=Style.of(p.get(Params.STONE));
    }

    public static Volume build(BuildingParams p, int turns) {
        if (!p.get(Params.TYPE).bridge()) throw new IllegalArgumentException("Not a bridge");
        if (p.get(Params.TYPE)==Params.BuildingType.GOTHIC_BRIDGE) {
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
        m.set(x,y,z,(trim?s.trim:s.wall).block(p.seed(),x,y,z,0));
    }

    private void build() {
        var type=p.get(Params.TYPE);
        boolean wood=type==Params.BuildingType.SUSPENSION_BRIDGE || type==Params.BuildingType.TIMBER_TRESTLE;
        // The full-block deck survives diagonal rasterisation without slab-height changes.
        for(int x=-1;x<=l;x++) for(int z=z0;z<=z1;z++) {
            if(wood && z>z0 && z<z1) m.set(x,-1,z,s.timber);
            else if(carriageway(z)) m.set(x,-1,z,s.plinth.block(p.seed(),x,-1,z,0));
            else stone(x,-1,z,true);
            if(z==z0 || z==z1) {
                if(wood) {
                    // A solid knee wall under a plank capping rail: no fence arms to break up on
                    // diagonals, and still too high to step over.
                    m.set(x,0,z,s.timber);
                    m.slab(x,1,z,s.timberSlab,false);
                }
                else {
                    stone(x,0,z,false);
                    m.slab(x,1,z,s.trim.slab(p.seed(),x,1,z,0),false);
                }
            }
        }
        if(type==Params.BuildingType.SUSPENSION_BRIDGE) suspension();
        else if(type==Params.BuildingType.TIMBER_TRESTLE) trestle();
        else arches();
        for(int x=4;x<l-3;x+=9) for(int z:new int[]{z0,z1}) {
            if(type==Params.BuildingType.SUSPENSION_BRIDGE) continue;
            if(wood) m.set(x,1,z,s.timberLog,"axis","y"); else stone(x,1,z,true);
            m.set(x,2,z,"minecraft:lantern","hanging","false");
        }
        // Add the half terraces above the full structural deck, before shifting columns.
        // The roadway uses slabs rather than cardinal stairs so all sixteen headings work.
        for(int x=-1;x<=l;x++) if(Math.floorMod(halfRise(x),2)==1)
            for(int z=z0+1;z<z1;z++)
                m.slab(x,0,z,wood?s.timberSlab:(carriageway(z)?s.plinth:s.trim).slab(p.seed(),x,0,z,0),false);
        // End abutments, with no block above the walking datum in the roadway.
        for(int x:new int[]{0,1,l-2,l-1}) for(int z=z0-1;z<=z1+1;z++)
            for(int y=-h;y<-1;y++) stone(x,y,z,y==-h);
    }

    /** A stone deck's roadway between dressed kerbs, one in from each parapet. */
    private boolean carriageway(int z) {
        return w>=5 && z>z0+1 && z<z1-1;
    }

    private void arches() {
        int bays=Math.max(1,(l-1)/14);
        for(int x=0;x<l;x++) {
            double bay=x*(double)bays/(l-1), f=bay-Math.floor(bay);
            double d=Math.abs(f*2-1);
            int rise=Math.max(2,h-3);
            // Round intrados (the Gothic bridge has its own builder: GothicBridge).
            int top=-h+(int)Math.round(rise*Math.sqrt(Math.max(0,1-d*d)));
            boolean pier=f<0.11 || f>0.89;
            for(int z=z0;z<=z1;z++) for(int y=-h;y<-1;y++)
                if(pier || y>=top) stone(x,y,z,!pier && y==top);
            for(int z:new int[]{z0-1,z1+1}) {
                if(!pier) {
                    stone(x,top,z,true);
                    m.slab(x,top+1,z,s.trim.slab(p.seed(),x,top,z,0),false);
                } else {
                    // Cutwaters taper into the dressed capital instead of a flat extruded pier.
                    for(int y=-h;y<-2;y++) stone(x,y,z,y==-h);
                    m.stairs(x,-2,z,s.trim.stairs(p.seed(),x,-2,z,0),z<0?"south":"north",false);
                }
                stone(x,-1,z,true);
            }
        }
    }

    private void suspension() {
        int a=Math.max(3,l/5), b=l-1-a;
        // Hangers mirror about mid-span; each rises on a chain from a capped rail post.
        java.util.function.IntPredicate hanger=x->Math.min(x,l-1-x)%3==0;
        for(int x=0;x<l;x++) {
            int cable=cableHeight(x,a,b);
            for(int z:new int[]{z0,z1}) {
                // One block per column except on steep runs, so the sweep reads as a thin line.
                int previous=x>0?cableHeight(x-1,a,b)+deckBase(x-1)-deckBase(x):cable;
                boolean steep=Math.abs(previous-cable)>2;
                if(previous<cable) for(int y=previous+1;y<=cable;y++) m.set(x,y,z,s.timberLog,"axis",steep?"y":"x");
                else for(int y=cable;y<Math.max(previous,cable+1);y++) m.set(x,y,z,s.timberLog,"axis",steep?"y":"x");
                if(hanger.test(x) && x>0 && x<l-1) {
                    m.set(x,1,z,s.timberLog,"axis","y");
                    for(int y=2;y<cable;y++) m.set(x,y,z,"minecraft:iron_chain","axis","y");
                    // Stiffening cross-beams and edge girders frame the underside.
                    for(int dz=z0;dz<=z1;dz++) m.set(x,-2,dz,s.timberLog,"axis","z");
                }
                m.set(x,-2,z,s.timberLog,"axis","x");
            }
        }
        // Anchor posts at each landing take the cable ends.
        for(int x:new int[]{0,l-1}) for(int z:new int[]{z0,z1}) {
            stone(x,1,z,true); stone(x,2,z,false); stone(x,3,z,true);
            m.set(x,4,z,"minecraft:lantern","hanging","false");
        }
        for(int x:new int[]{a,b}) {
            for(int z:new int[]{z0,z1}) {
                // Footing, three-wide legs tapering above the rail, and a capped single shaft.
                for(int dx=-2;dx<=2;dx++) for(int dz=-1;dz<=1;dz++) stone(x+dx,-h,z+dz,true);
                for(int dx=-1;dx<=1;dx++) for(int y=-h+1;y<=h/2;y++) stone(x+dx,y,z,y==-1 || y==h/2);
                for(int dx:new int[]{-1,1})
                    m.stairs(x+dx,h/2+1,z,s.trim.stairs(p.seed(),x+dx,h/2+1,z,0),dx<0?"east":"west",false);
                for(int y=h/2+1;y<=h;y++) stone(x,y,z,y==h);
                stone(x,h+1,z,true);
                m.slab(x,h+2,z,s.trim.slab(p.seed(),x,h+2,z,0),false);
            }
            // Portal lintel on stair brackets well above headroom, and a cross-beam under the deck.
            for(int z=z0+1;z<z1;z++) { stone(x,h-1,z,true); stone(x,-2,z,true); }
            m.stairs(x,h-2,z0+1,s.trim.stairs(p.seed(),x,h-2,z0+1,0),"north",true);
            m.stairs(x,h-2,z1-1,s.trim.stairs(p.seed(),x,h-2,z1-1,0),"south",true);
            for(int z=-((w-1)%2);z<=0;z++) m.set(x,h-2,z,"minecraft:lantern","hanging","true");
        }
    }

    private int cableHeight(int x,int a,int b) {
        double t=x<a?x/(double)a:x>b?(l-1-x)/(double)a:0;
        double q=2.0*(x-a)/(b-a)-1;
        // The sag bottoms out clear of head height so mid-span keeps open sight lines.
        int lo=Math.min(h-1,Math.max(4,h/3));
        return x<a || x>b?2+(int)Math.round((h-2)*t):lo+(int)Math.round((h-lo)*q*q);
    }

    private void trestle() {
        int bays=Math.max(2,(l-1)/8);
        for(int i=0;i<=bays;i++) {
            int x=(int)Math.round(i*(l-1.0)/bays);
            for(int z:new int[]{z0,z1}) {
                stone(x,-h,z,true);
                for(int y=-h+1;y<-1;y++) m.set(x,y,z,s.timberLog,"axis","y");
            }
            for(int z=z0;z<=z1;z++) m.set(x,-2,z,s.timberLog,"axis","z");
            for(int y=-h+1;y<-2;y++) {
                int dz=(int)Math.round((y+h-1.0)*(w-1)/Math.max(1,h-3));
                for(int z:new int[]{z0+dz,z1-dz}) m.set(x,y,z,s.timberLog,"axis","y");
            }
            if(i<bays) {
                // Straight members only: an edge girder under each parapet, a mid-height wale,
                // and a one-block knee brace from each post up to the girder.
                int next=(int)Math.round((i+1)*(l-1.0)/bays), mid=-h+1+(h-3)/2;
                for(int xx=x+1;xx<next;xx++) for(int z:new int[]{z0,z1}) {
                    m.set(xx,-2,z,s.timberLog,"axis","x");
                    m.set(xx,mid,z,s.timberLog,"axis","x");
                }
                if(next-x>=4 && mid<-3) for(int z:new int[]{z0,z1}) {
                    m.set(x+1,-3,z,s.timberLog,"axis","x");
                    m.set(next-1,-3,z,s.timberLog,"axis","x");
                }
            }
        }
    }
}
