"""heightmap.py <save dir> x0 z0 x1 z1 out.bin : ground heights out of a saved world, for Scene.java and Play.java. Water reads as deep; tree trunks are pared off."""
import sys,zlib,struct,gzip,os
import numpy as np
W=sys.argv[1]; x0,z0,x1,z1=map(int,sys.argv[2:6])
def nbt(b):
    p=0
    def rd(f):
        nonlocal p; n=struct.calcsize(f); v=struct.unpack_from(f,b,p); p+=n; return v[0]
    def s():
        nonlocal p; n=rd('>H'); v=b[p:p+n].decode('utf8','replace'); p+=n; return v
    def pay(t):
        nonlocal p
        if t==1:return rd('>b')
        if t==2:return rd('>h')
        if t==3:return rd('>i')
        if t==4:return rd('>q')
        if t==5:return rd('>f')
        if t==6:return rd('>d')
        if t==7:
            n=rd('>i'); p+=n; return None
        if t==8:return s()
        if t==9:
            k=rd('>b');n=rd('>i');return [pay(k) for _ in range(n)]
        if t==10:
            d={}
            while True:
                k=rd('>b')
                if k==0:return d
                nm=s(); d[nm]=pay(k)
        if t==11:
            n=rd('>i');v=np.frombuffer(b,'>i4',n,p);p+=4*n;return v
        if t==12:
            n=rd('>i');v=np.frombuffer(b,'>i8',n,p);p+=8*n;return v
    rd('>b');s();return pay(10)
H=np.full((z1-z0+1,x1-x0+1),-999)
bio={}
for rz in range(z0>>9,(z1>>9)+1):
  for rx in range(x0>>9,(x1>>9)+1):
    f=f'{W}/dimensions/minecraft/overworld/region/r.{rx}.{rz}.mca'
    if not os.path.exists(f):continue
    d=open(f,'rb').read()
    for i in range(1024):
        o=struct.unpack_from('>I',d,i*4)[0]
        if not o:continue
        cx=rx*32+i%32;cz=rz*32+i//32
        if cx*16>x1 or cx*16+15<x0 or cz*16>z1 or cz*16+15<z0:continue
        a=(o>>8)*4096;n=struct.unpack_from('>I',d,a)[0]
        t=d[a+4]; raw=d[a+5:a+4+n]
        try:c=nbt(zlib.decompress(raw) if t==2 else raw)
        except Exception as e: print(t,e);continue
        h=c.get('Heightmaps',{}).get('MOTION_BLOCKING_NO_LEAVES')
        if h is None:continue
        v=[]
        for l in h:
            l=int(l)&(2**64-1)
            for k in range(7): v.append(l>>(9*k)&511)
        for k in range(256):
            x=cx*16+k%16;z=cz*16+k//16
            if x0<=x<=x1 and z0<=z<=z1:H[z-z0,x-x0]=v[k]-64-1
print('covered',(H>-999).mean(),'highest',H.max())
n,m=H.shape;p=np.pad(H,1,mode='edge')
H=np.min([p[1+a:n+1+a,1+b:m+1+b] for a in(-1,0,1) for b in(-1,0,1)],0)
H[H<=62]=54
H.astype('>i2').tofile(sys.argv[6])
