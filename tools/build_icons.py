"""Render a standalone item icon pack from a local Java Edition client JAR."""
import argparse, zipfile, json, re
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("client", help="Path to the Minecraft client JAR")
parser.add_argument("output", help="Output ZIP path")
args = parser.parse_args()
z = zipfile.ZipFile(args.client)
def get(s):return json.loads(z.read('assets/minecraft/'+s+'.json'))
items={s.split('/')[-1][:-5]:json.loads(z.read(s))['model'] for s in z.namelist() if s.startswith('assets/minecraft/items/') and s.endswith('.json')}
def resolve(i):
 t=i['type'].split(':')[-1]
 if t=='condition':return resolve(i['on_false'])
 if t=='select':return resolve(i.get('fallback',i['cases'][0]['model']))
 if t=='range_dispatch':return resolve(i['entries'][0]['model'])
 if t=='composite':return sum([resolve(m) for m in i['models']],[])
 return [i]
def key(s):return s.removeprefix('minecraft:')
from functools import lru_cache
@lru_cache(None)
def model(name):
 if name.startswith('builtin/'):return {}
 m=get('models/'+name)
 p=model(key(m['parent'])) if 'parent' in m else {}
 return {**p,**m,'textures':{**p.get('textures',{}),**m.get('textures',{})},'display':{**p.get('display',{}),**m.get('display',{})}}
import math,io,numpy as np
from PIL import Image,ImageChops,ImageDraw,ImageOps
N=32
S=96
cols=42
@lru_cache(None)
def tex(name):
 a=Image.open(io.BytesIO(z.read('assets/minecraft/textures/'+key(name)+'.png'))).convert('RGBA')
 if a.height>a.width and not name.startswith('entity/'):a=a.crop((0,0,a.width,a.width))
 return a
def tint(a,c):
 return ImageChops.multiply(a,Image.new('RGBA',a.size,((c>>16)&255,(c>>8)&255,c&255,255)))
def rot(axis,ang):
 a=math.radians(ang);c=math.cos(a);s=math.sin(a)
 return np.array([[[1,0,0],[0,c,-s],[0,s,c]],[[c,0,s],[0,1,0],[-s,0,c]],[[c,-s,0],[s,c,0],[0,0,1]]][axis])
def faces(a,b):
 x,y,z=a;X,Y,Z=b
 return dict(north=([X,Y,z],[x,Y,z],[X,y,z]),south=([x,Y,Z],[X,Y,Z],[x,y,Z]),
  west=([x,Y,z],[x,Y,Z],[x,y,z]),east=([X,Y,Z],[X,Y,z],[X,y,Z]),
  up=([x,Y,z],[X,Y,z],[x,Y,Z]),down=([x,y,Z],[X,y,Z],[x,y,z]))
def project(quads):
 out=Image.new('RGBA',(S,S))
 if not quads:return out
 pts=np.vstack([np.vstack([p,p[1]+p[2]-p[0]]) for p,t in quads])[:,:2]
 center=(pts.min(0)+pts.max(0))/2
 scale=S*.94/max(24,np.ptp(pts,axis=0).max())
 for p,t in sorted(quads,key=lambda q:(q[0][1,2]+q[0][2,2])/2):
  xy=(p[:,:2]-center)*[scale,-scale]+S/2
  mat=np.array([xy[1]-xy[0],xy[2]-xy[0]]).T
  if abs(np.linalg.det(mat))<0.01:continue
  inv=np.diag(t.size)@np.linalg.inv(mat)
  out.alpha_composite(t.transform(out.size,Image.Transform.AFFINE,np.column_stack([inv,-inv@xy[0]]).ravel(),Image.Resampling.NEAREST))
 return out
def geom(q,m,ts,offset):
 rx,ry,rz=m['display'].get('gui',{}).get('rotation',[30,225,0])
 R=rot(0,rx)@rot(1,ry)@rot(2,rz)
 for e in m['elements']:
  p0=e['from'];p1=e['to'];f=faces(p0,p1)
  x,y,z0=p0;X,Y,Z=p1
  auto=dict(north=[16-X,16-Y,16-x,16-y],south=[x,16-Y,X,16-y],west=[z0,16-Y,Z,16-y],east=[16-Z,16-Y,16-z0,16-y],up=[x,z0,X,Z],down=[x,16-Z,X,16-z0])
  for d,face in e['faces'].items():
   p=np.array(f[d],float)
   if r:=e.get('rotation'):
    ax='xyz'.index(r['axis']);origin=np.array(r['origin'])
    p=(p-origin)@rot(ax,r['angle']).T
    if r.get('rescale'):p[:,[i for i in range(3) if i!=ax]]/=math.cos(math.radians(r['angle']))
    p+=origin
   p=(p+offset)@R.T
   cross=np.cross(p[1]-p[0],p[2]-p[0])
   if cross[2]>=-1e-6:continue
   name=face['texture']
   while isinstance(name,str) and name.lstrip('#') in m['textures']:name=m['textures'][name.lstrip('#')]
   if isinstance(name,dict):name=name['sprite']
   t=tex(name)
   u,v,U,V=face.get('uv',auto[d])
   t=t.crop((min(u,U)*t.width/16,min(v,V)*t.height/16,max(u,U)*t.width/16,max(v,V)*t.height/16))
   if 0 in t.size:continue
   if u>U:t=ImageOps.mirror(t)
   if v>V:t=ImageOps.flip(t)
   if face.get('rotation'):t=t.rotate(-face['rotation'],expand=True)
   if face.get('tintindex') in ts:t=tint(t,ts[face['tintindex']])
   n=-cross/np.linalg.norm(cross)
   light=min(1,.78+.23*n[1]-.16*n[0]+.04*n[2])
   q.append((p,tint(t,int(light*255)*65793)))
def box(q,lo,hi,front,side=None,top=None):
 R=rot(0,30)@rot(1,-40)
 for d,t in [('south',front),('east',side or front),('up',top or front)]:
  q.append((np.array(faces(lo,hi)[d])@R.T,tint(t,{'south':0xebebeb,'east':0xaaaaaa,'up':0xffffff}[d])))
def special(q,i):
 s=i['model'];k=key(s['type']);name=key(s.get('texture',''))
 if k=='trident':return tex('item/trident')
 if k=='chest':
  a=tex('entity/chest/'+name)
  def panel(x):
   t=Image.new('RGBA',(14,14));t.paste(a.crop((x,14,x+14,19)));t.paste(a.crop((x,33,x+14,42)),(0,5));return ImageOps.flip(t)
  t=panel(42);t.paste((217,218,208,255),(6,4,8,8))
  box(q,(1,0,1),(15,14,15),t,panel(0),a.crop((14,0,28,14)))
 elif k=='shulker_box':
  a=tex('entity/shulker/'+name);t=a.crop((0,16,16,32));t.paste(a.crop((0,56,16,64)),(0,8))
  box(q,(0,0,0),(16,16,16),t,t,a.crop((16,0,32,16)))
 elif k in ('head','player_head'):
  mob=s.get('kind','steve');path=dict(steve='player/wide/steve',dragon='enderdragon/dragon',wither_skeleton='skeleton/wither_skeleton').get(mob,mob+'/'+mob)
  a=tex('entity/'+path);w=16 if mob=='dragon' else 8
  box(q,(0,0,0),(15,15,15),a.crop((w,w,w*2,w*2)),a.crop((0,w,w,2*w)),a.crop((w,0,2*w,w)))
 elif k=='banner':
  colors=dict(zip('white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split(),[0xf9ffff,0xf9801d,0xc74ebd,0x3ab3da,0xfed83d,0x80c71f,0xf38baa,0x474f52,0x9d9d97,0x169c9c,0x8932b8,0x3c44aa,0x835432,0x5e7c16,0xb02e26,0x1d1d21]))
  a=Image.new('RGBA',(24,36));a.paste(tex('block/oak_planks').resize((2,34)),(11,1));a.paste(tex('block/oak_planks').resize((20,2)),(2,2))
  a.paste(tint(tex('entity/banner/banner_base').crop((1,1,21,41)),colors[s['color']]).resize((18,26)),(3,3));return a
 elif k=='shield':
  t=tex('entity/shield/shield_base_nopattern').crop((1,1,13,23))
  box(q,(0,0,0),(13,22,2),t,tex('block/oak_planks'))
 elif k=='conduit':
  t=tex('entity/conduit/base');box(q,(0,0,0),(12,12,12),t.crop((6,6,12,12)))
 elif k=='decorated_pot':
  a=tex('entity/decorated_pot/decorated_pot_side');box(q,(0,0,0),(14,14,14),a.crop((1,1,15,15)))
  box(q,(4,14,4),(10,17,10),tex('block/terracotta'))
 elif k=='copper_golem_statue':
  a=tex(name[9:-4]);patina=name[:-4].split('copper_golem')[-1].strip('_')
  t=tex('block/'+(patina+'_copper' if patina else 'copper_block'))
  box(q,(3,0,3),(11,10,10),t);box(q,(1,10,1),(13,20,13),a.crop((10,10,20,20)),t,t)
  for x in (0,11):box(q,(x,2,5),(x+3,10,8),t)
  box(q,(6,20,6),(8,24,8),t)
 else:raise ValueError(k)
def draw(k):
 q=[];out=Image.new('RGBA',(S,S))
 for i in resolve(items[k]):
  ts={j:t.get('value',t.get('default',0x91bd59))&0xffffff for j,t in enumerate(i.get('tints',[]))}
  if i['type'].endswith('special'):
   t=special(q,i)
   if t:out.alpha_composite(t.resize((S,S),Image.Resampling.NEAREST))
   continue
  m=model(key(i['model']))
  if m.get('elements'):
   geom(q,m,ts,np.array(i.get('transformation',{}).get('translation',[0,0,0]))*16)
  else:
   for l in range(6):
    name=m['textures'].get('layer'+str(l))
    if not name:break
    t=tex(name)
    if l in ts:t=tint(t,ts[l])
    out.alpha_composite(t.resize((S,S),Image.Resampling.NEAREST))
 if q:out=project(q)
 assert out.getbbox() or k=='air','empty'
 return out.resize((N,N),Image.Resampling.NEAREST),bool(q)
keys = sorted(set(items) - {"air"})
with zipfile.ZipFile(args.output, "w", zipfile.ZIP_DEFLATED) as pack:
    atlas = Image.new("RGBA", (cols*N, math.ceil(len(keys)/cols)*N))
    for j, item in enumerate(keys):
        if not re.fullmatch("[a-z0-9_]+", item):
            raise ValueError(item)
        image, _ = draw(item)
        atlas.paste(image, (j % cols*N, j // cols*N))
        buf = io.BytesIO()
        image.save(buf, "PNG")
        pack.writestr(item+".png", buf.getvalue())
    buf = io.BytesIO()
    atlas.save(buf, "PNG")
    pack.writestr("atlas.png", buf.getvalue())
    pack.writestr("items.json", json.dumps(keys, separators=(",", ":")))
print(f"Rendered {len(keys)} icons")
