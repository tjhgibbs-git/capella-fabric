package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.*;

/** An integrated gatehouse, in the wall's own frame. One layout owns the portal, towers,
 * deck and junction cuts. Small wall lengths reduce to compact gate piers rather than
 * allowing two independently sized towers to collide with the arch or modular ends. */
public final class CastleGatehouse {
    public record Layout(int gate0, int gate1, int towerWidth, int z0, int z1,
                         int wallHeight, int towerHeight, int spring, int rise, Params.GateArch arch) {
        public int x0() { return gate0 - towerWidth; }
        public int x1() { return gate1 + towerWidth; }
        public int centre() { return (gate0 + gate1) / 2; }
        public int openingTop(int x) {
            int half = (gate1 - gate0) / 2, distance = Math.abs(x - centre());
            int extra = switch(arch) {
                case FLAT -> 0;
                case POINTED -> half - distance;
                case ROUND -> (int)Math.floor(Math.sqrt(Math.max(0, half * half - distance * distance)));
            };
            return spring + Math.min(rise, extra);
        }
        /** The side (-1 or 1) towards which a haunch stair under this column's crown faces, or 0.
         * Haunches fill the half-steps of the stepped intrados; tall openings also chamfer
         * their springing against the jambs, which turns a flat lintel into a shouldered arch. */
        public int haunch(int x) {
            if (x < gate0 || x > gate1) return 0;
            int top = openingTop(x);
            if (spring >= 4 && x == gate0 && top == spring) return -1;
            if (spring >= 4 && x == gate1 && top == spring) return 1;
            boolean left = x > gate0 && openingTop(x - 1) == top - 1;
            boolean right = x < gate1 && openingTop(x + 1) == top - 1;
            return left == right ? 0 : left ? -1 : 1;
        }
        /** Gate piers only: too narrow for rooms. */
        public boolean compact() { return towerWidth < 5; }
        /** Standing level on top of the winch room, a storey above the wall walk. */
        public int gateDeck() { return wallHeight + 5; }
        /** Full-block clearance under the arch, below any haunch stair. */
        public int clearTop(int x) { return haunch(x) != 0 ? openingTop(x) - 1 : openingTop(x); }
    }

    public static Layout layout(BuildingParams source) {
        BuildingParams p=source.copy(); Params.clampSizes(p);
        int l=p.integer(Params.LENGTH), w=p.integer(Params.WIDTH), h=p.integer(Params.HEIGHT);
        int gateWidth=l>=49?7:l>=25?5:3;
        int centre=(l-1)/2, gate0=centre-gateWidth/2, gate1=gate0+gateWidth-1;
        int towerWidth=Math.max(2,Math.min(w+2,Math.min(gate0-1,l-gate1-2)));
        // Move the complete gatehouse without resizing its towers. Reserve one wall-end
        // column on each side, even at slider extremes; 50% retains the legacy centre.
        int travel = l - 2 - 2 * towerWidth - gateWidth;
        gate0 = 1 + towerWidth + (int)Math.floor(travel * p.num(Params.GATE_POSITION));
        gate1 = gate0 + gateWidth - 1;
        // Flanking towers stand proud of both curtain faces, so the gate reads as recessed.
        int proj=Math.max(1,Math.min(3,towerWidth/3));
        int depth=Math.max(w+2*proj,towerWidth), z0=-w/2-(depth-w)/2;
        int spring=Math.max(3,Math.min(7,h/2));
        int rise=Math.max(0,Math.min(gateWidth/2,h-2-spring));
        return new Layout(gate0,gate1,towerWidth,z0,z0+depth-1,h,
                towerTop(h,towerWidth,p.get(Params.GATE_TOWERS)),spring,rise,p.get(Params.GATE_ARCH));
    }

    /** The towers stand level with the roof of the winch room, and over a tall wall one storey higher again. */
    private static int towerTop(int h,int towerWidth,Params.GateTower towers) {
        if(towerWidth<5) return h+Math.max(5,Math.min(8,h/3));
        return h<10||towers==Params.GateTower.ROOFED?h+5:h+10;
    }

    /** The plane the portcullis runs in: one in from the outer face, so the winch room behind keeps its floor. */
    public static int gatePlane(BuildingParams p) { return -p.integer(Params.WIDTH)/2+1; }

    private final Mason m;
    private final Style s;
    private final BuildingParams p;
    private final Layout a;
    private final int wallZ0, wallZ1;
    private CastleGatehouse(Mason m,Style s,BuildingParams p) {
        this.m=m;this.s=s;this.p=p;a=layout(p);
        wallZ0=-p.integer(Params.WIDTH)/2;wallZ1=wallZ0+p.integer(Params.WIDTH)-1;
    }
    static void build(Mason m,Style s,BuildingParams p) { new CastleGatehouse(m,s,p).build(); }
    private void stone(int x,int y,int z,boolean trim) { Fortification.stone(m,s,x,y,z,trim); }
    private void stairs(int x,int y,int z,String facing,boolean top) { m.stairs(x,y,z,s.trim.stairs(p.seed(),x,y,z,0),facing,top); }
    private void slab(int x,int y,int z) { m.slab(x,y,z,s.trim.slab(p.seed(),x,y,z,0),false); }

    private void build() {
        int h=a.wallHeight();
        // Remove old arcades, panels, buttresses, corbels and merlons within the joint footprint.
        // Keep the end planes intact, even on a nine-block module.
        for(int x=a.x0();x<=a.x1();x++) for(int z=Math.min(a.z0()-1,wallZ0-3);z<=Math.max(a.z1()+1,wallZ1+3);z++)
            for(int y=-1;y<=h+3;y++) m.clear(x,y,z);
        for(int x=a.x0();x<=a.x1();x++) for(int z=wallZ0;z<=wallZ1;z++) {
            for(int y=-1;y<h;y++) stone(x,y,z,y==-1||y==h-1);
            if(z==wallZ0||z==wallZ1) {
                stone(x,h,z,false);
                if((x-a.gate0())%4==0) {stone(x,h+1,z,false);slab(x,h+2,z);}
            }
        }
        tower(a.x0(),a.gate0()-1);
        tower(a.gate1()+1,a.x1());
        // The arch is carved last, through the entire approach depth, so no old buttress or
        // tower-crown blocks survive in the gateway. Both portal elevations share the same cut.
        for(int x=a.gate0();x<=a.gate1();x++) {
            int top=a.openingTop(x);
            for(int z=a.z0()-1;z<=a.z1()+1;z++) {
                stone(x,-1,z,true);
                for(int y=0;y<top;y++) m.clear(x,y,z);
            }
            for(int z:new int[]{wallZ0-1,wallZ1+1}) {
                stone(x,top,z,true);
                // Extrados follows the curve with stairs; level crowns take a slab hood.
                int up=x>a.gate0()&&a.openingTop(x-1)==top+1?-1:x<a.gate1()&&a.openingTop(x+1)==top+1?1:0;
                if(up!=0) m.stairs(x,top+1,z,s.trim.stairs(p.seed(),x,top,z,0),up<0?"west":"east",false);
                else slab(x,top+1,z);
                // Flush inner voussoir bonds the projecting ring to the load-bearing spandrel.
                stone(x,top,z<0?wallZ0:wallZ1,true);
            }
            int side=a.haunch(x);
            if(side!=0) for(int z=wallZ0-1;z<=wallZ1+1;z++)
                m.stairs(x,top-1,z,s.trim.stairs(p.seed(),x,top,z,0),side<0?"west":"east",true);
        }
        for(int x:new int[]{a.gate0()-1,a.gate1()+1}) for(int z:new int[]{wallZ0-1,wallZ1+1})
            for(int y=0;y<=a.spring();y++) stone(x,y,z,true);
        gate();
        // Bond the curtain cornice into a straight abutment collar before a round tower
        // curves away. The support course prevents a dangling end to the projecting ledge.
        for(int x:new int[]{a.x0(),a.x1()}) for(int z=wallZ0-1;z<=wallZ1+1;z++) {
            stone(x,h-1,z,true);
            if(z==wallZ0-1||z==wallZ1+1) stone(x,h-2,z,true);
        }
        if(!a.compact()) gateBlock();
        // One continuous horizontal walk crosses both tower chambers and the gate bridge.
        // Recut the side-wall doorways after all decoration, retaining the supporting deck.
        // Towers with rooms in them are entered by a doorway, piers stand aside for the whole walk.
        for(int x=a.x0();x<=a.x1();x++) for(int z=wallZ0+1;z<wallZ1;z++) {
            boolean side=x==a.x0()||x==a.x1()||x==a.gate0()-1||x==a.gate1()+1;
            if(!a.compact()&&(!side||Math.abs(z)>(wallZ1-wallZ0>=6?1:0))) continue;
            stone(x,h-1,z,true);
            if(!p.bool(Params.WALKABLE)&&(x==a.x0()||x==a.x1())) {
                stone(x,h,z,false);stone(x,h+1,z,false);
            } else { m.clear(x,h,z);m.clear(x,h+1,z); }
        }
    }

    /**
     * The room over the gateway: the portcullis comes up through its floor to a windlass, murder holes look down into the
     * passage on both sides of it, and the wall walk runs through behind. Its front stands out over the arch on corbels; on
     * top is a fighting deck between the towers, or a roof where they are roofed.
     */
    private void gateBlock() {
        int h=a.wallHeight(),deck=a.gateDeck(),front=wallZ0-1,plane=gatePlane(p),c=a.centre();
        boolean roofed=p.get(Params.GATE_TOWERS)==Params.GateTower.ROOFED;
        for(int x=a.gate0();x<=a.gate1();x++) {
            if(m.air(x,h-2,front)) stairs(x,h-2,front,"south",true);
            stone(x,h-1,front,true);
        }
        for(int z:new int[]{front,wallZ1}) for(int x=a.gate0()-1;x<=a.gate1()+1;x++) for(int y=h;y<deck;y++) {
            // A round tower curves away from the front: the wall runs on until it meets it.
            if((x<a.gate0()||x>a.gate1())&&!m.air(x,y,z)) continue;
            if((x<a.gate0()||x>a.gate1())&&y==h&&m.air(x,h-1,z)) stone(x,h-1,z,true);
            stone(x,y,z,y==deck-1);
        }
        for(int x=a.gate0();x<=a.gate1();x++) for(int z=wallZ0;z<wallZ1;z++) {
            for(int y=h;y<deck-1;y++) m.clear(x,y,z);
            m.set(x,h-1,z,z==0?s.trim.block(p.seed(),x,h-1,z,0):s.floorField.block(p.seed(),x,h-1,z,0));
            if(!roofed) { stone(x,deck-1,z,true); }
            else m.set(x,deck-1,z,s.timber);
        }
        // Where a round tower has curved away behind the front, the gap beside it is filled, so that nobody falls down it.
        for(int x:new int[]{a.gate0()-1,a.gate1()+1}) for(int z=front+1;z<wallZ1;z++)
            if(!footprint(x,z,a.x0(),a.gate0()-1)&&!footprint(x,z,a.gate1()+1,a.x1())) for(int y=h-1;y<deck;y++) if(m.air(x,y,z)) stone(x,y,z,y==deck-1);
        // Loops to the field either side of the middle; barred lights to the court.
        for(int x=a.gate0();x<=a.gate1();x++) if((x-c)%2==0) {
            loop(x,h+1,front);
            if(h+2<deck-1) for(int y=h+1;y<=h+2;y++) m.set(x,y,wallZ1,"minecraft:iron_bars");
        }
        if(front-1>=a.z0()-1) m.set(c,h-1,front-1,"minecraft:red_wall_banner","facing","north");
        murderHoles(plane);
        if(p.get(Params.GATE_STYLE)!=Params.GateStyle.OPEN) {
            // The grille's head stands in its slot, flush with the floor, on two chains from the windlass.
            for(int x=a.gate0();x<=a.gate1();x++) {
                for(int y=a.clearTop(x);y<h;y++) m.set(x,y,plane,"minecraft:iron_bars");
                m.set(x,h+3,plane,s.timberLog,"axis","x");
            }
            for(int x:new int[]{a.gate0(),a.gate1()}) for(int y=h;y<=h+2;y++) m.set(x,y,plane,"minecraft:iron_chain","axis","y");
            if(a.gate1()-a.gate0()>=4) m.set(c,h+2,plane,"minecraft:lantern","hanging","true");
        } else if(a.gate1()-a.gate0()>=2) m.set(c,h+3,plane,"minecraft:lantern","hanging","true");
        if(p.bool(Params.FURNISHINGS)) {
            // Stones and a kettle for the murder holes, by the front wall.
            m.set(a.gate0(),h,wallZ0,"minecraft:cobblestone");
            m.set(a.gate1(),h,wallZ0,"minecraft:cauldron");
            if(wallZ1-1>0) {
                m.set(a.gate0(),h,wallZ1-1,"minecraft:barrel","facing","up");
                m.set(a.gate1(),h,wallZ1-1,"minecraft:grindstone","face","floor","facing","north");
            }
        }
        if(roofed) { gateRoof(front); return; }
        for(int z:new int[]{front,wallZ1}) for(int x=a.gate0();x<=a.gate1();x++) {
            stone(x,deck,z,false);
            if((x-c)%2==0) { stone(x,deck+1,z,false);slab(x,deck+2,z); } else slab(x,deck+1,z);
        }
    }

    /** Shafts from the winch room down through the vault, before and behind the portcullis, grated at the floor. */
    private void murderHoles(int plane) {
        int h=a.wallHeight();
        int[] rows=wallZ1-1>0?new int[]{wallZ0,wallZ1-1}:new int[]{wallZ0};
        for(int x=a.gate0();x<=a.gate1();x++) {
            if((x-a.centre())%2!=0||a.haunch(x)!=0||a.openingTop(x)>h-2) continue;
            for(int z:rows) {
                for(int y=a.openingTop(x);y<h-1;y++) m.clear(x,y,z);
                m.set(x,h-1,z,"minecraft:iron_bars");
                // The front shaft is open to the face: a keystone carried up to the corbels closes it.
                if(z==wallZ0) for(int y=a.openingTop(x);y<h-1;y++) stone(x,y,wallZ0-1,true);
            }
        }
    }

    /** A pitched roof from tower to tower over the winch room. */
    private void gateRoof(int front) {
        int y0=a.gateDeck(),lo=front-1,hi=wallZ1+1;
        for(int x=a.gate0();x<=a.gate1();x++) for(int i=0;lo+i<=hi-i;i++) {
            int n=lo+i,t=hi-i,y=y0-1+i;
            if(i==0) y=y0-1;
            m.stairs(x,y,n,s.roof.stairs(p.seed(),x,y,n,0),"south",false);
            m.stairs(x,y,t,s.roof.stairs(p.seed(),x,y,t,0),"north",false);
            if(n==t) m.slab(x,y,n,s.ridge.slab(p.seed(),x,y,n,0),false);
            // Closed under the slope: the towers are beyond, and nobody lives up there.
            for(int z=n+1;z<t;z++) m.set(x,y,z,s.timber);
        }
    }

    private boolean footprint(int x,int z,int x0,int x1) {
        if(x<x0||x>x1||z<a.z0()||z>a.z1()) return false;
        if(p.get(Params.GATE_TOWERS)!=Params.GateTower.ROUND || a.towerWidth()<5) return true;
        // Round to the field and square to the court, like the gate towers at Harlech and Beaumaris.
        double r=(x1-x0+1)/2.0,dx=x-(x0+x1)/2.0,dz=Math.min(0,z-(a.z0()+r-.5));
        return dx*dx+dz*dz<=r*r;
    }

    /** Standing levels inside a tower: whole storeys of five or more up to the wall walk, then the gate deck and its own. */
    private int[] levels() {
        int h=a.wallHeight(),n=Math.max(1,h/5);
        java.util.List<Integer> out=new java.util.ArrayList<>();
        for(int i=0;i<=n;i++) out.add(i*h/n);
        if(!a.compact()) for(int y=a.gateDeck();y<=a.towerHeight();y+=5) out.add(y);
        else out.add(a.towerHeight());
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    private void tower(int x0,int x1) {
        int h=a.wallHeight(),top=a.towerHeight();
        int[] lv=levels();
        java.util.Set<Integer> floors=new java.util.HashSet<>();
        for(int y:lv) floors.add(y-1);
        for(int x=x0;x<=x1;x++) for(int z=a.z0();z<=a.z1();z++) {
            if(!footprint(x,z,x0,x1)) continue;
            boolean edge=edge(x,z,x0,x1);
            for(int y=-1;y<top;y++) {
                boolean floor=floors.contains(y);
                if(!edge&&!floor) { m.clear(x,y,z); continue; }
                // Floors show outside as courses only at the walk and the head; the wall between reads plain.
                if(edge) stone(x,y,z,y==-1||y==1||y==h-1||y==top-1);
                else if(y==-1) m.set(x,y,z,s.floorField.block(p.seed(),x,y,z,0));
                else if(y==h-1||y==top-1) stone(x,y,z,true);
                else m.set(x,y,z,s.timber);
            }
            if(edge&&!crowned(x,z,x0,x1)) parapet(x,z,x0,x1);
        }
        // Corbelled fighting crown wherever the tower stands clear of the curtain and its walk.
        for(int x=x0-1;x<=x1+1;x++) for(int z=a.z0()-1;z<=a.z1()+1;z++) {
            if(!crown(x,z,x0,x1)) continue;
            int[] in=inward(x,z,x0,x1);
            m.stairs(x,top-2,z,s.trim.stairs(p.seed(),x,top,z,0),Mason.dir(in[0],in[1]),true);
            stone(x,top-1,z,true);
            parapet(x,z,x0,x1);
        }
        if(!a.compact()) { dress(x0,x1);inside(x0,x1,lv); }
        if(p.get(Params.GATE_TOWERS)==Params.GateTower.ROOFED) towerRoof(x0,x1);
    }

    /** Outside: a spreading foot, a course that carries the line of the wall walk round the tower, brackets under the eaves. */
    private void dress(int x0,int x1) {
        int h=a.wallHeight(),top=a.towerHeight();
        boolean roofed=p.get(Params.GATE_TOWERS)==Params.GateTower.ROOFED;
        for(int x=x0-1;x<=x1+1;x++) for(int z=a.z0()-1;z<=a.z1()+1;z++) {
            if(footprint(x,z,x0,x1)||x>=a.gate0()&&x<=a.gate1()) continue;
            int[] in=inward(x,z,x0,x1);
            boolean beside=footprint(x+in[0],z+in[1],x0,x1),near=beside;
            for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) near|=footprint(x+dx,z+dz,x0,x1);
            if(!near) continue;
            String back=Mason.dir(in[0],in[1]);
            if(z<wallZ0||z>wallZ1) {
                for(int y=-1;y<=0;y++) if(m.air(x,y,z)) stone(x,y,z,false);
                if(m.air(x,1,z)) stairs(x,1,z,back,false);
                if(m.air(x,h-1,z)) m.slab(x,h-1,z,s.trim.slab(p.seed(),x,h-1,z,0),true);
            }
            if(roofed&&beside&&(x<x0||x>x1?Math.min(z-a.z0(),a.z1()-z):Math.min(x-x0,x1-x))%2==0) stairs(x,top+2,z,back,true);
        }
    }

    private boolean edge(int x,int z,int x0,int x1) {
        return !footprint(x-1,z,x0,x1)||!footprint(x+1,z,x0,x1)||!footprint(x,z-1,x0,x1)||!footprint(x,z+1,x0,x1);
    }

    /** Inside the walls: a round front leaves the corners of its square out in the open. */
    private boolean within(int x,int z,int x0,int x1) { return footprint(x,z,x0,x1)&&!edge(x,z,x0,x1); }

    /** Loops on every floor, the ladder from the ground to the top, and something different in each room. */
    private void inside(int x0,int x1,int[] lv) {
        int h=a.wallHeight(),top=a.towerHeight(),cx=(x0+x1)/2,ladderZ=a.z1()-1;
        boolean first=x1<a.gate0();
        int gateSide=first?x1:x0,away=first?-1:1;
        for(int i=0;i+1<lv.length;i++) {
            int y=lv[i]+1;
            loop(cx,y,a.z0());
            // The court face keeps its loop beside the ladder rather than behind it.
            loop(cx+away,y,a.z1());
            // Along the face of the curtain on one side and across the approach to the gate on the other.
            int z=a.z0()+(x1-x0)/2;
            if(z<wallZ0-1) for(int x:new int[]{x0,x1}) loop(x,y,z);
            else if(a.z0()+1<wallZ0) for(int x:new int[]{x0,x1}) if(footprint(x,a.z0()+1,x0,x1)) loop(x,y,a.z0()+1);
        }
        // Into the passage: a doorway behind the portcullis and a loop before and behind it.
        for(int y=0;y<3;y++) m.clear(gateSide,y,0);
        for(int z:new int[]{wallZ0,wallZ1}) if(z>a.z0()&&z<a.z1()&&m.air(gateSide+away,1,z)) { m.clear(gateSide,1,z);stone(gateSide,2,z,true); }
        for(int y=0;y<top;y++) {
            stone(cx,y,a.z1(),y==1||y==h-1||y==top-1);
            m.set(cx,y,ladderZ,"minecraft:ladder","facing","north");
        }
        m.clear(cx,top,ladderZ);m.clear(cx,top+1,ladderZ);
        // Out on to the roof of the winch room.
        if(p.get(Params.GATE_TOWERS)!=Params.GateTower.ROOFED) for(int y=a.gateDeck();y<=a.gateDeck()+(top==a.gateDeck()?2:1);y++) m.clear(gateSide,y,0);
        // A lantern hangs from each ceiling, clear of the ladder and the doorways.
        int lz=Math.min(-1,(a.z0()+a.z1())/2-1);
        for(int i=0;i+1<lv.length;i++) m.set(cx,lv[i+1]-2,lz,"minecraft:lantern","hanging","true");
        if(p.bool(Params.FURNISHINGS)) for(int i=0;i+1<lv.length;i++) room(x0,x1,lv[i],first?0:1,i);
        if(p.get(Params.GATE_TOWERS)==Params.GateTower.ROOFED) {
            // The lookout under the roof.
            if(p.bool(Params.FURNISHINGS)) room(x0,x1,top,first?0:1,lv.length-1);
            m.set(cx,top+3,lz,s.timberLog,"axis","x");
            for(int x=cx;x>x0&&m.air(x-1,top+3,lz);x--) m.set(x-1,top+3,lz,s.timberLog,"axis","x");
            for(int x=cx;x<x1&&m.air(x+1,top+3,lz);x++) m.set(x+1,top+3,lz,s.timberLog,"axis","x");
            m.set(cx,top+2,lz,"minecraft:lantern","hanging","true");
        }
    }

    /** What a tower room is for: guards and prisoners at the gate, stores and beds above, the captain over the walk, a lookout at the top. */
    private void room(int x0,int x1,int y,int which,int i) {
        int cx=(x0+x1)/2,side=which==0?x0+1:x1-1,in=which==0?1:-1;
        // Cells along the wall away from the gate, from the front; the doorway of the walk and the foot of the ladder stay clear.
        java.util.List<Integer> row=new java.util.ArrayList<>();
        for(int z=a.z0()+1;z<a.z1();z++) if(within(side,z,x0,x1)&&m.air(side,y,z)&&!(y==a.wallHeight()&&Math.abs(z)<=1)) row.add(z);
        String toRoom=in>0?"east":"west",toWall=in>0?"west":"east";
        String kind=y==a.wallHeight()?"walk":y==0?which==0?"guard":"cell":y==a.towerHeight()?"lookout":y>a.wallHeight()?which==0?"captain":"arrows":(i+which)%2==1?"beds":"arms";
        String bed=s.carpet.replace("_carpet","_bed");
        int n=row.size();
        for(int j=0;j<n;j++) {
            int z=row.get(j);
            switch(kind) {
                case "guard" -> {
                    if(j==1) { m.slab(side,y,z,s.timberSlab,true);m.set(side,y+1,z,"minecraft:candle","candles","3","lit","true"); }
                    else if(j==0||j==2) m.stairs(side,y,z,s.timberStairs,j==0?"north":"south",false);
                    else if(j==n-1) m.set(side,y,z,"minecraft:barrel","facing","up");
                }
                case "cell" -> {
                    if(j==0) m.slab(side,y,z,s.timberSlab,false);
                    else if(j==1) m.slab(side,y,z,s.timberSlab,false);
                    else if(j==n-1) m.set(side,y,z,"minecraft:cauldron");
                    else if(j==3) m.set(side,y+1,z,"minecraft:iron_chain","axis","y");
                }
                case "beds","captain" -> {
                    if(j%3==0&&j+1<n&&row.get(j+1)==z+1&&(j==0||kind.equals("beds"))) {
                        m.set(side,y,z,bed,"part","head","facing","north");
                        m.set(side,y,z+1,bed,"part","foot","facing","north");
                    } else if(j%3==2) m.set(side,y,z,"minecraft:chest","facing",toRoom);
                    else if(j==n-1&&kind.equals("captain")) m.set(side,y,z,"minecraft:lectern","facing",toRoom);
                }
                case "arms" -> {
                    if(j==0) m.set(side,y,z,"minecraft:fletching_table");
                    else if(j==1) m.set(side,y,z,"minecraft:grindstone","face","floor","facing",toRoom);
                    else if(j==n-1) m.set(side,y,z,"minecraft:chest","facing",toRoom);
                    else if(j%2==1) m.set(side,y,z,"minecraft:barrel","facing","up");
                }
                case "arrows" -> {
                    if(j!=2) { m.set(side,y,z,"minecraft:barrel","facing",toRoom);if(j<2) m.set(side,y+1,z,"minecraft:barrel","facing",toRoom); }
                }
                case "walk" -> {
                    if(j==0||j==n-1) m.set(side,y,z,"minecraft:barrel","facing","up");
                    else if(j==1) m.stairs(side,y,z,s.timberStairs,toWall,false);
                }
                default -> {
                    if(j==0) m.set(side,y,z,"minecraft:cartography_table");
                    else if(j==1) m.stairs(side,y,z,s.timberStairs,"south",false);
                    else if(j==n-1) m.set(side,y,z,"minecraft:cobblestone");
                }
            }
        }
        acrossTheRoom(kind,x0,x1,which==0?x1-1:x0+1,y,in);
        if(kind.equals("captain")) for(int z=a.z0()+2;z<a.z1()-1;z++) if(m.air(cx,y,z)) m.set(cx,y,z,s.carpet);
    }

    /** The wall towards the gate: something to sit at, or the other half of the stores. */
    private void acrossTheRoom(String kind,int x0,int x1,int side,int y,int in) {
        java.util.List<Integer> row=new java.util.ArrayList<>();
        boolean door=y==0||y==a.wallHeight()||y==a.gateDeck();
        for(int z=a.z0()+1;z<a.z1()-1;z++)
            if(within(side,z,x0,x1)&&m.air(side,y,z)&&!m.air(side+in,y+1,z)&&!(door&&Math.abs(z)<=1)) row.add(z);
        String toRoom=in>0?"west":"east";
        for(int j=0;j<row.size();j++) {
            int z=row.get(j);
            switch(kind) {
                case "beds" -> {
                    if(j==1||j==2) m.slab(side,y,z,s.timberSlab,true);
                    else if(j==0||j==3) m.stairs(side,y,z,s.timberStairs,j==0?"north":"south",false);
                    if(j==1) m.set(side,y+1,z,"minecraft:candle","candles","2","lit","true");
                }
                case "arms" -> {
                    // Spears stood against the wall.
                    if(j<4) m.set(side,y,z,"minecraft:lightning_rod","facing","up");
                    else if(j==5) m.set(side,y,z,"minecraft:smithing_table");
                }
                case "captain" -> {
                    if(j<2) { m.set(side,y,z,"minecraft:bookshelf");m.set(side,y+1,z,"minecraft:bookshelf"); }
                    else if(j==2) m.set(side,y,z,"minecraft:cartography_table");
                    if(j==2) m.set(side,y+2,z,"minecraft:red_wall_banner","facing",toRoom);
                }
                case "guard" -> { if(j==0) m.set(side,y,z,"minecraft:chest","facing",toRoom);else if(j==1) m.set(side,y,z,"minecraft:barrel","facing","up"); }
                case "arrows" -> { if(j==0) m.set(side,y,z,"minecraft:fletching_table");else if(j<3) m.set(side,y,z,"minecraft:cobblestone"); }
                default -> { }
            }
        }
    }

    /** Hipped over the lookout, with eaves a block out all round. */
    private void towerRoof(int x0,int x1) {
        int y=a.towerHeight()+3;
        for(int inset=-1;;inset++,y++) {
            int lo=x0+inset,hi=x1-inset,zn=a.z0()+inset,zs=a.z1()-inset;
            if(lo>hi||zn>zs) break;
            for(int x=lo;x<=hi;x++) for(int z=zn;z<=zs;z++) {
                if(x!=lo&&x!=hi&&z!=zn&&z!=zs) continue;
                m.stairs(x,y,z,s.roof.stairs(p.seed(),x,y,z,0),x==lo?"east":x==hi?"west":z==zn?"south":"north",false);
            }
            if(hi==lo) for(int z=zn;z<=zs;z++) m.slab(lo,y,z,s.ridge.slab(p.seed(),lo,y,z,0),false);
        }
    }

    /** Open below and half closed above: one shoots through it but does not climb in. */
    private void loop(int x,int y,int z) {
        if(m.air(x,y,z)) return;
        m.clear(x,y,z);
        // The foot of the tower is notched in front of a loop that stands so low.
        if(y==1) for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) if(m.get(x+d[0],1,z+d[1])!=null&&m.get(x+d[0],1,z+d[1]).name.endsWith("_stairs")) m.clear(x+d[0],1,z+d[1]);
        stone(x,y-1,z,true);
        m.slab(x,y+1,z,s.trim.slab(p.seed(),x,y,z,0),true);
        stone(x,y+2,z,true);
    }

    private void parapet(int x,int z,int x0,int x1) {
        int top=a.towerHeight();
        stone(x,top,z,false);
        if(a.compact()) {
            if(Math.floorMod(x+z,3)!=1) {stone(x,top+1,z,false);slab(x,top+2,z);}
            return;
        }
        int lo=x0,hi=x1,zn=a.z0(),zs=a.z1();
        if(p.get(Params.GATE_TOWERS)==Params.GateTower.ROOFED) {
            // Under a roof the head of the tower is a room with a window every other block.
            boolean post=x==lo||x==hi?(z==zn||z==zs||Math.min(z-zn,zs-z)%2==0):Math.min(x-lo,hi-x)%2==0;
            stone(x,top+2,z,true);
            // The roof over the gate comes up against the inner side.
            post|=x==(x1<a.gate0()?x1:x0);
            if(post) stone(x,top+1,z,false);
            return;
        }
        boolean merlon;
        double r=(x1-x0+1)/2.0,cz=a.z0()+r-.5;
        if(p.get(Params.GATE_TOWERS)==Params.GateTower.ROUND&&z<cz-1) {
            // Round the curve by length of arc, the same both ways from the front.
            double arc=Math.atan2(Math.abs(x-(x0+x1)/2.0),cz-z)*(r+1);
            merlon=Math.floorMod((int)Math.round(arc),4)<2;
        } else {
            boolean flank=x<=lo||x>=hi;
            int d=flank?Math.min(Math.abs(z-(zn-1)),Math.abs(zs+1-z)):Math.min(x-(lo-1),hi+1-x);
            if(p.get(Params.GATE_TOWERS)==Params.GateTower.ROUND&&flank) d=Math.abs(zs+1-z);
            merlon=d%4<2;
        }
        if(merlon) {stone(x,top+1,z,false);slab(x,top+2,z);} else slab(x,top+1,z);
    }

    /** A crown cell: just outside the footprint, clear of the curtain's walk and parapets. */
    private boolean crown(int x,int z,int x0,int x1) {
        // Roofed towers keep their parapets on the wall-head, so the two caps stand clear of
        // each other across the gate instead of meeting eaves to eaves.
        if(p.get(Params.GATE_TOWERS)==Params.GateTower.ROOFED) return false;
        if(footprint(x,z,x0,x1)) return false;
        if(a.compact()) { if((x<x0||x>x1)&&z>=wallZ0-1&&z<=wallZ1+1) return false; }
        // Towards the other tower the parapet stays on the wall-head, so there is room between the two over the gate.
        else if((x<x0||x>x1)&&x>=a.gate0()&&x<=a.gate1()) return false;
        // Diagonal neighbours too, so a stepped round outline keeps a closed parapet.
        for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) if(footprint(x+dx,z+dz,x0,x1)) return true;
        return false;
    }

    private boolean crowned(int x,int z,int x0,int x1) {
        return crown(x-1,z,x0,x1)||crown(x+1,z,x0,x1)||crown(x,z-1,x0,x1)||crown(x,z+1,x0,x1);
    }

    private int[] inward(int x,int z,int x0,int x1) {
        if(footprint(x+1,z,x0,x1)) return new int[]{1,0};
        if(footprint(x-1,z,x0,x1)) return new int[]{-1,0};
        if(footprint(x,z+1,x0,x1)) return new int[]{0,1};
        if(footprint(x,z-1,x0,x1)) return new int[]{0,-1};
        return new int[]{footprint(x+1,z+1,x0,x1)||footprint(x+1,z-1,x0,x1)?1:-1,0};
    }

    private void gate() {
        Params.GateStyle style=p.get(Params.GATE_STYLE);
        if(style==Params.GateStyle.OPEN) return;
        int z=gatePlane(p);
        if(style==Params.GateStyle.RAISED_PORTCULLIS) {
            // The raised grille stays in its slot, its foot hanging under the crown with at
            // least three blocks of clear passage beneath it.
            int foot=Integer.MAX_VALUE;
            for(int x=a.gate0();x<=a.gate1();x++) foot=Math.min(foot,a.clearTop(x));
            foot=Math.max(3,foot-2);
            for(int x=a.gate0();x<=a.gate1();x++)
                for(int y=foot;y<a.clearTop(x);y++) m.set(x,y,z,"minecraft:iron_bars");
            return;
        }
        for(int x=a.gate0();x<=a.gate1();x++) for(int y=0;y<a.clearTop(x);y++) {
            if(style==Params.GateStyle.CLOSED_PORTCULLIS) m.set(x,y,z,"minecraft:iron_bars");
            else {
                m.set(x,y,z,s.timber);
                if(y==2||y==a.spring()-1) m.set(x,y,z,s.timberLog,"axis","x");
            }
        }
        // Shut leaves have a wicket in them for people on foot.
        if(style==Params.GateStyle.TIMBER) for(int y=0;y<2;y++)
            m.set(a.centre(),y,z,s.door,"facing","south","half",y==0?"lower":"upper","hinge","left","open","false");
    }
}
