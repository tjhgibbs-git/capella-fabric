import io.github.tjhgibbs.capella.core.*;import io.github.tjhgibbs.capella.core.compose.*;import io.github.tjhgibbs.capella.core.voxel.*;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Play project.json x z : walks from the land there; per building, which floors can be reached, light, falls, headroom. */
public class Play{
 static final int SIZE=Integer.getInteger("size",512),HX=Integer.getInteger("hx",0),HZ=Integer.getInteger("hz",0);static short[] hm=new short[SIZE*SIZE];static int land(int x,int z){return hm[Math.clamp(z-HZ,0,SIZE-1)*SIZE+Math.clamp(x-HX,0,SIZE-1)];}
 static int X0,Y0=56,Z0,W,H=230,L;static String[] pal;static int[] g;
 static String at(int x,int y,int z){int a=x-X0,b=y-Y0,c=z-Z0;if(a<0||b<0||c<0||a>=W||b>=H||c>=L)return "minecraft:barrier";return pal[g[(b*L+c)*W+a]];}
 public static void main(String[] a)throws Exception{
  var in=new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(Path.of(System.getProperty("hm")))));for(int i=0;i<hm.length;i++)hm[i]=in.readShort();
  Project p=Project.fromJson(Files.readString(Path.of(a[0])));var r=new Composer().compose(p,Ground.of(Play::land));
  int x1=-1<<20,z1=x1;X0=Z0=1<<20;for(var i:r.pieces().values()){X0=Math.min(X0,i.min()[0]-30);Z0=Math.min(Z0,i.min()[2]-30);x1=Math.max(x1,i.max()[0]+30);z1=Math.max(z1,i.max()[2]+30);}
  W=x1-X0+1;L=z1-Z0+1;g=new int[W*L*H];Map<String,Integer> ids=new LinkedHashMap<>();for(String s:new String[]{"minecraft:air","minecraft:stone","minecraft:water"})ids.put(s,ids.size());
  for(int x=0;x<W;x++)for(int z=0;z<L;z++){int h=land(X0+x,Z0+z);for(int y=0;y<H;y++)g[(y*L+z)*W+x]=y+Y0<=h?1:y+Y0<=62?2:0;}
  r.cells().forEach((x,y,z,id)->{int A=x-X0,B=y-Y0,C=z-Z0;if(A>=0&&B>=0&&C>=0&&A<W&&B<H&&C<L){String s=StateIds.name(id);g[(B*L+C)*W+A]=ids.computeIfAbsent(s,k->ids.size());}});pal=ids.keySet().toArray(new String[0]);
  // light
  byte[] lt=new byte[g.length];ArrayDeque<Integer>[] q=new ArrayDeque[16];for(int i=0;i<16;i++)q[i]=new ArrayDeque<>();boolean[] clear=new boolean[pal.length];int[] em=new int[pal.length];
  for(int i=0;i<pal.length;i++){String s=pal[i];clear[i]=!s.equals("minecraft:stone")&&(s.contains("air")||s.contains(":light[")||s.contains("lantern")||s.contains("pane")||s.contains("glass")||s.contains("_wall")||s.contains("slab")||s.contains("stairs")||s.contains("chain")||s.contains("candle")||s.contains("carpet")||s.contains("fence")||s.contains("door")||s.contains("rod")||s.contains("cluster")||s.contains("water"));
   em[i]=s.contains(":light[")?Integer.parseInt(s.replaceAll(".*level=(\\d+).*","$1")):s.contains("froglight")||s.contains("lantern")&&!s.contains("soul")?15:s.contains("end_rod")?14:s.contains("soul_lantern")?10:s.contains("candle")&&s.contains("lit=true")?9:0;}
  for(int i=0;i<g.length;i++)if(em[g[i]]>0){lt[i]=(byte)em[g[i]];q[lt[i]].add(i);}
  int[] st={1,-1,W,-W,W*L,-W*L};for(int v=15;v>1;v--)while(!q[v].isEmpty()){int i=q[v].poll();if(lt[i]!=v)continue;for(int d:st){int o=i+d;if(o<0||o>=g.length||!clear[g[o]]||lt[o]>=v-1)continue;lt[o]=(byte)(v-1);q[v-1].add(o);}}
  int sx=Integer.parseInt(a[1]),sz=Integer.parseInt(a[a.length-1]);int sy=a.length>3?Integer.parseInt(a[2]):land(sx,sz)+1;out:for(int rr=0;rr<9;rr++)for(int ddx=-rr;ddx<=rr;ddx++)for(int ddz=-rr;ddz<=rr;ddz++)for(int ddy=3;ddy>=-3;ddy--)if(!Double.isNaN(Walker.stand(Play::at,sx+ddx,sy+ddy,sz+ddz))&&!at(sx+ddx,sy+ddy,sz+ddz).contains("water")){sx+=ddx;sy+=ddy;sz+=ddz;break out;}long t=System.currentTimeMillis();Set<Long> seen=Walker.walk(Play::at,sx,sy,sz,4000000);
  System.out.println("start "+sx+","+sy+","+sz+" reached "+seen.size()+" cells ("+(System.currentTimeMillis()-t)+" ms)");
  for(var i:r.pieces().values()){String n=p.piece(i.id()).name;TreeMap<Integer,int[]> lv=new TreeMap<>();
   for(int y=i.min()[1];y<=Math.min(i.max()[1],Y0+H-4);y++)for(int x=i.min()[0]+3;x<=i.max()[0]-3;x++)for(int z=i.min()[2]+3;z<=i.max()[2]-3;z++){if(Double.isNaN(Walker.stand(Play::at,x,y,z)))continue;
     boolean roofed=false;for(int k=2;k<45&&!roofed;k++){String s=at(x,y+k,z);roofed=!s.contains("air")&&!s.contains(":light[")&&!s.contains("barrier");}if(!roofed)continue;
     int[] c=lv.computeIfAbsent(y,k->new int[3]);c[0]++;if(seen.contains(Walker.key(x,y,z)))c[1]++;if(lt[((y-Y0)*L+z-Z0)*W+x-X0]==0)c[2]++;}
   System.out.print("\n"+n+" (y "+i.y()+", "+(i.max()[1]-i.min()[1])+" high) floors [y: area reached% dark%]:");for(var e:lv.entrySet())if(e.getValue()[0]>=40)System.out.print("  "+e.getKey()+": "+e.getValue()[0]+" "+100*e.getValue()[1]/e.getValue()[0]+"% "+100*e.getValue()[2]/e.getValue()[0]+"%");
   System.out.println();for(Socket s:i.sockets())if(s.id().length()<3||a.length>9)System.out.println("   door/socket "+s.id()+" at "+s.x()+","+s.y()+","+s.z()+" facing "+s.dx()+","+s.dz()+(near(seen,s)?" REACHED":" not reached"));}
  int[] ext={1<<20,1<<20,1<<20,-1<<20,-1<<20,-1<<20};int wild=0;for(long k:seen){int x=(int)(k>>40)-4096,y=(int)(k>>20&0xfffff)-512,z=(int)(k&0xfffff)-4096;if(x<X0+6||x>X0+W-7||z<Z0+6||z>Z0+L-7)wild++;ext[0]=Math.min(ext[0],x);ext[1]=Math.min(ext[1],y);ext[2]=Math.min(ext[2],z);ext[3]=Math.max(ext[3],x);ext[4]=Math.max(ext[4],y);ext[5]=Math.max(ext[5],z);}
  System.out.println("reached box "+Arrays.toString(ext)+", cells at the edge of the map (open country): "+wild);
  for(var e:r.links().entrySet())System.out.println("linkinfo "+e.getKey()+" "+e.getValue());
  for(Link k:p.links)System.out.println("link "+k.kind+" "+k.a.piece+" -> "+k.b.piece+" "+k.a+" "+k.b);
 }
 static boolean near(Set<Long> s,Socket k){for(int x=-2;x<=2;x++)for(int y=-1;y<=1;y++)for(int z=-2;z<=2;z++)if(s.contains(Walker.key(k.x()+x,k.y()+y,k.z()+z)))return true;return false;}
}
