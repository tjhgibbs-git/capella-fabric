import io.github.tjhgibbs.capella.core.*;import io.github.tjhgibbs.capella.core.compose.*;import io.github.tjhgibbs.capella.core.params.*;import io.github.tjhgibbs.capella.core.preview.*;import io.github.tjhgibbs.capella.core.voxel.*;
import java.awt.image.BufferedImage;import java.io.*;import java.nio.file.*;import java.util.*;
/** Scene spec.txt out.json preview.png : lines "p name preset x z turns k=v,.." (fit base edge margin y lift steps stilts are ground settings) and "k a b KIND k=v,.." (ya yb: nearest socket heights; a or b may be x/y/z). "d k=v,.." sets defaults. */
public class Scene{
 static final int SIZE=Integer.getInteger("size",512),HX=Integer.getInteger("hx",0),HZ=Integer.getInteger("hz",0);static short[] hm=new short[SIZE*SIZE];
 static int land(int x,int z){int a=Math.clamp(x-HX,0,SIZE-1),b=Math.clamp(z-HZ,0,SIZE-1);return hm[b*SIZE+a];}
 static Map<String,String> opts(String[] w,int i){Map<String,String> m=new LinkedHashMap<>();for(;i<w.length;i++)for(String s:w[i].split(","))if(s.contains("="))m.put(s.substring(0,s.indexOf('=')),s.substring(s.indexOf('=')+1));return m;}
 public static void main(String[] a)throws Exception{
  var in=new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(Path.of(System.getProperty("hm")))));for(int i=0;i<hm.length;i++)hm[i]=in.readShort();
  Project p=new Project();p.id=UUID.randomUUID().toString();p.name=System.getProperty("name","Citadel");p.level="minecraft:overworld";Map<String,Integer> ids=new HashMap<>();Map<String,String> def=new LinkedHashMap<>();
  List<String[]> links=new ArrayList<>();
  for(String line:Files.readAllLines(Path.of(a[0]))){line=line.replaceAll("#.*","").trim();if(line.isEmpty())continue;String[] w=line.split("\\s+");
   if(w[0].equals("d"))def.putAll(opts(w,1));
   if(w[0].equals("k"))links.add(w);
   if(w[0].equals("p")){var bp=Presets.get(w[2]).params(ids.size()+11);Map<String,String> o=new LinkedHashMap<>(def);o.putAll(opts(w,6));
    StringBuilder e=new StringBuilder(bp.encode());for(var k:o.entrySet())if(Params.all().stream().anyMatch(q->q.key().equals(k.getKey())))e.append(';').append(k.getKey()).append('=').append(k.getValue());
    var dec=BuildingParams.decode(e.toString());Params.clampSizes(dec);
    Piece q=Piece.of(w[2],dec);q.name=w[1];q.x=Integer.parseInt(w[3]);q.z=Integer.parseInt(w[4]);q.turns=Integer.parseInt(w[5]);
    if(o.containsKey("fit"))q.fit=Piece.Fit.valueOf(o.get("fit"));if(o.containsKey("base"))q.base=Piece.Base.valueOf(o.get("base"));if(o.containsKey("edge"))q.edge=Piece.Edge.valueOf(o.get("edge"));
    if(o.containsKey("margin"))q.margin=Integer.parseInt(o.get("margin"));if(o.containsKey("lift"))q.lift=Integer.parseInt(o.get("lift"));if(o.containsKey("steps"))q.steps=o.get("steps").equals("true");if(o.containsKey("stilts"))q.stilts=o.get("stilts").equals("true");
    if(o.containsKey("y")){q.autoY=false;q.y=Integer.parseInt(o.get("y"));}
    p.add(q);ids.put(w[1],q.id);}}
  Composer c=new Composer();Ground.Source g=Ground.of(Scene::land);var r=c.compose(p,g);
  for(String[] w:links){Map<String,String> o=opts(w,4);Link k=new Link();k.kind=Link.Kind.valueOf(w[3]);k.width=Integer.parseInt(o.getOrDefault("width",""+k.kind.defaultWidth()));k.height=Integer.parseInt(o.getOrDefault("height","10"));
   k.stone=Params.Stone.valueOf(o.getOrDefault("stone",def.getOrDefault("stone","limestone")).toUpperCase());k.roofing=Params.Roofing.valueOf(def.getOrDefault("roofing","match").toUpperCase());k.lights=Params.Floodlights.valueOf(o.getOrDefault("lights",def.getOrDefault("floodlights","none")).toUpperCase());k.crenellated=o.containsKey("cren");
   List<Object> A=ends(w[1],ids,r,o.get("ya"),o.get("da")),B=ends(w[2],ids,r,o.get("yb"),o.get("db"));double best=1e9;Object[] pick=null;String why="";
   for(Object x:A)for(Object y:B){String pr=Composer.problem(k.kind,x instanceof Socket s?s:null,x instanceof int[] i?i:null,y instanceof Socket s?s:null,y instanceof int[] i?i:null);if(!pr.isEmpty()){why=pr;continue;}
    double sc=len(x,y)+want(x,o.get("ya"))*30+want(y,o.get("yb"))*30+turn(x,y)*60+turn(y,x)*60;if(sc<best){best=sc;pick=new Object[]{x,y};}}
   if(pick==null){System.out.println("NO LINK "+String.join(" ",w)+" "+why);for(Object x:A)System.out.println("   a "+(x instanceof Socket s?s:""));continue;}
   k.a=end(pick[0],ids.get(w[1]));k.b=end(pick[1],ids.get(w[2]));p.add(k);System.out.println("link "+w[1]+" "+w[2]+" "+k.kind+" "+show(pick[0])+" -> "+show(pick[1]));}
  r=c.compose(p,g);for(var i:r.pieces().values())System.out.println(p.piece(i.id()).name+" y="+i.y()+" "+Arrays.toString(i.min())+Arrays.toString(i.max())+" "+i.notes());
  for(var i:r.links().values())if(!i.problem().isEmpty())System.out.println("link "+i.id()+" "+i.problem());System.out.println("cells "+r.cells().count());
  Files.writeString(Path.of(a[1]),p.toJson());Files.writeString(Path.of(a[1]+".id"),p.id);
  if(a.length>2){int[] mn={1<<30,0,1<<30},mx={-(1<<30),0,-(1<<30)};for(var i:r.pieces().values()){for(int q=0;q<3;q+=2){mn[q]=Math.min(mn[q],i.min()[q]-24);mx[q]=Math.max(mx[q],i.max()[q]+24);}}
   BlockVolume v=new BlockVolume(mx[0]-mn[0]+1,215,mx[2]-mn[2]+1,0,0,0);for(int x=0;x<v.width;x++)for(int z=0;z<v.length;z++){int h=land(mn[0]+x,mn[2]+z);for(int y=54;y<=Math.max(h,62);y++)v.set(x,y-54,z,y>h?"minecraft:blue_concrete":y==h?"minecraft:grass_block":h-y<4?"minecraft:dirt":"minecraft:stone");}
   r.cells().forEach((x,y,z,id)->{int X=x-mn[0],Z=z-mn[2],Y=y-54;if(X>=0&&Z>=0&&Y>=0&&X<v.width&&Z<v.length&&Y<v.height&&!StateIds.name(id).startsWith("minecraft:light["))v.set(X,Y,Z,StateIds.name(id));});
   int W=1500,H=850;String[] y=System.getProperty("yaws","1.57").split(",");BufferedImage out=new BufferedImage(W,H*y.length,1);for(int i=0;i<y.length;i++){String[] q=y[i].split("/");var view=new PreviewRenderer.View(W,H,Double.parseDouble(q[0]),Double.parseDouble(q.length>1?q[1]:"0.12"),Double.parseDouble(System.getProperty("zoom","1.3")),0,0,false);out.setRGB(0,H*i,W,H,PreviewRenderer.render(v,view,BlockColors::rgb),0,W);}
   javax.imageio.ImageIO.write(out,"png",new File(a[2]));}}
 static List<Object> ends(String w,Map<String,Integer> ids,Composer.Result r,String y,String d){if(w.contains("/")){String[] s=w.split("/");return List.of(new int[]{Integer.parseInt(s[0]),s[1].equals("g")?land(Integer.parseInt(s[0]),Integer.parseInt(s[2]))+1:Integer.parseInt(s[1]),Integer.parseInt(s[2])});}
  List<Object> l=new ArrayList<>();for(Socket s:r.pieces().get(ids.get(w)).sockets())if(d==null||(d.endsWith("$")?s.id().equals(d.substring(0,d.length()-1)):s.id().startsWith(d))||"nesw".charAt(dir(s))==d.charAt(0))l.add(s);return l;}
 static int dir(Socket s){return s.dz()<0?0:s.dx()>0?1:s.dz()>0?2:3;}
 static double[] at(Object o){return o instanceof Socket s?new double[]{s.x(),s.y(),s.z()}:new double[]{((int[])o)[0],((int[])o)[1],((int[])o)[2]};}
 static double len(Object a,Object b){double[] p=at(a),q=at(b);return Math.hypot(p[0]-q[0],p[2]-q[2]);}
 static double want(Object o,String y){return y==null||!(o instanceof Socket s)?0:Math.abs(s.y()-Integer.parseInt(y));}
 static double turn(Object a,Object b){if(!(a instanceof Socket s))return 0;double[] q=at(b);double l=len(a,b);return 1-((q[0]-s.x())*s.dx()+(q[2]-s.z())*s.dz())/Math.max(1,l);}
 static String show(Object o){return o instanceof Socket s?s.id()+"@"+s.x()+","+s.y()+","+s.z():Arrays.toString((int[])o);}
 static Link.End end(Object o,Integer id){return o instanceof Socket s?Link.End.socket(id,s.id()):Link.End.ground(((int[])o)[0],((int[])o)[1],((int[])o)[2]);}
}
