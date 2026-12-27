"""Build the original Titan beer stein in a clean Blender background session."""
import bpy, bmesh, math
from math import sin, cos, pi
from mathutils import Vector
from pathlib import Path
from collections import Counter

root=Path(__file__).resolve().parents[1]
dest=root/'src/main/resources/assets/titan/models/item'
source=root/'demo/0.9.0'
source.mkdir(parents=True,exist_ok=True)
if not bpy.app.background or bpy.data.filepath:
    raise RuntimeError('Run in a fresh background session')
bpy.ops.wm.read_factory_settings(use_empty=True)
scene=bpy.context.scene
scene.name='Titan Brewery'
materials={}
parts=[]
def finish(rgb):
    if rgb not in materials:
        m=bpy.data.materials.new('Enamel '+rgb)
        channels=[c/255 for c in bytes.fromhex(rgb)]
        m.diffuse_color=tuple(c**2.2 for c in channels)+(1,)
        m.roughness=.32
        materials[rgb]=m
    return materials[rgb]

def part(name,verts,faces,colors,soft=False):
    mesh=bpy.data.meshes.new(name)
    mesh.from_pydata(verts,[],faces)
    palette=list(dict.fromkeys(colors))
    for key in palette: mesh.materials.append(finish(key))
    for f,c in zip(mesh.polygons,colors):
        f.material_index=palette.index(c)
        f.use_smooth=soft
    bm=bmesh.new()
    bm.from_mesh(mesh)
    bmesh.ops.recalc_face_normals(bm,faces=list(bm.faces))
    assert all(e.is_manifold for e in bm.edges),name
    assert all(f.calc_area()>1e-9 for f in bm.faces),name
    assert bm.calc_volume(signed=True)>0,name
    bm.to_mesh(mesh)
    bm.free()
    mesh.update()
    obj=bpy.data.objects.new(name,mesh)
    scene.collection.objects.link(obj)
    parts.append((obj,palette))

def rings(name,rows,colors,soft=False):
    n=len(rows[0])
    pts=sum(rows,[])
    faces=[]; paint=[]
    for j,c in enumerate(colors):
        for i in range(n):
            k=(i+1)%n
            faces.append((j*n+i,j*n+k,j*n+k+n,j*n+i+n))
            paint.append(c[i] if isinstance(c,list) else c)
    for j,c in [(0,colors[0]),(len(rows)-1,colors[-1])]:
        pts.append(sum((Vector(v) for v in rows[j]),Vector())/n)
        for i in range(n):
            faces.append((j*n+i,j*n+(i+1)%n,len(pts)-1))
            paint.append(c[i] if isinstance(c,list) else c)
    part(name,pts,faces,paint,soft)

def turn(name,profile,colors,n=24,fn=lambda x,y,z:(x,y,z),soft=False):
    rows=[ [fn(r*cos(2*pi*i/n),r*sin(2*pi*i/n),z) for i in range(n)] for z,r in profile ]
    rings(name,rows,colors,soft)

# Polished facets are baked into the material palette so they remain readable in low light.
def ribs(base,lit,shine,shadow):
    return [shine if i in (4,15) else lit if i in (3,5,9,14,16,20) else shadow if i in (0,7,12,18,22) else base for i in range(24)]
steel=ribs('73919f','a3c5ce','ecffff','435263')
pale=ribs('cae8e8','efffff','ffffff','96b8c2')
brass=ribs('bb6722','ffb63c','ffde80','873820')
turn('Thick cut foot',[(.03,.252),(.048,.279),(.085,.279),(.101,.267),(.116,.265)],
     [steel,pale,steel,'684127'])
turn('Amber brew',[(.09,.261),(.165,.263),(.32,.261),(.55,.257),(.71,.255),(.741,.258)],
     [ribs('a64106','cc690b','fff0a4','832b09'),ribs('ce5e08','ed9316','ffe586','bb4807'),
      ribs('f4910c','ffbd22','fff8b8','df6908'),ribs('ffb41a','ffcf49','ffffc4','ed830c'),'ffe884'])
for z in (.116,.648):
    turn('Forged hoop',[(z-.017,.258),(z-.010,.273),(z+.004,.276),(z+.039,.276),(z+.05,.266),(z+.055,.254)],
         ['422735',steel,brass,'ffd172','66381b'])
    for i in range(8):
        a=2*pi*(i+.5)/8
        turn('Rivet',[(.269,.012),(.278,.012),(.284,.009)],['45313a','fff1b2'],8,
            lambda x,y,d:(cos(a)*d-sin(a)*x,sin(a)*d+cos(a)*x,z+.022+y))
turn('Glass lip',[(.696,.253),(.705,.269),(.73,.269),(.747,.254),(.747,.227),(.70,.226)],
     [steel,pale,'fcffff',pale,steel])

# Sweep a rounded polygon through the two attachments and the bowed handle.
path=[(.229,.593),(.322,.60),(.378,.60),(.418,.59),(.45,.56),(.465,.517),(.465,.31),(.451,.275),(.418,.24),(.38,.229),(.32,.229),(.23,.237)]
rows=[]
for i,(x,z) in enumerate(path):
    a,b=path[max(0,i-1)],path[min(len(path)-1,i+1)]
    dx,dz=b[0]-a[0],b[1]-a[1]
    length=math.hypot(dx,dz)
    radius=.044 if i not in (0,1,10,11) else .053
    rows.append([(x-radius*dz/length*cos(j*pi/5),radius*sin(j*pi/5),z+radius*dx/length*cos(j*pi/5)) for j in range(10)])
handle=['758d9a','becfd4','f6ffff','cde7ea','95acb9','708598','466078','7697ad','accbd3','edf8ff']
rings('Open glass handle',rows,[handle]*11,True)
for z in (.595,.233):
    turn('Grip ferrule',[(.228,.057),(.27,.068),(.302,.063),(.311,.055)],['4c3133','ce7625','ffe293'],12,
          lambda x,y,d:(d,x,z+y))

# Raised foundry mark on both sides.
for side in [-1,1]:
    turn('Seal',[(.22,.104),(.254,.124),(.267,.124),(.276,.112),(.277,.097),(.28,.095)],
          ['62341f','a74f18','ffd778','db8422','29323c'],12,lambda x,y,d:(x,side*d,.405+y))
    turn('Titan cross bar',[(.279,.067),(.292,.067)],['ffcf56'],4,
         lambda x,y,d:((x+y),side*d,.45+(x-y)*.22))
    turn('Titan stem',[(.279,.017),(.291,.017)],['ffb532'],4,
         lambda x,y,d:((x+y),side*d,.385+(x-y)*3.1))

def bubble(name,x,y,z,r,h,color='fff5d6',n=10):
    turn(name,[(-.93,.31),(-.54,.84),(.02,1),(.62,.8),(.94,.32)],
        ['f4c482' if name=='Foam' else color,color,color,'ffffeb'],n,
        lambda a,b,c:(x+r*a,y+r*b,z+h*c),True)
turn('Head',[(.673,.219),(.756,.246),(.804,.211)],['ffe2aa','fff3ce'],24,soft=True)
for i in range(11):
    a=2*pi*i/11
    bubble('Foam',.19*cos(a),.19*sin(a),.77+.018*cos(3*a),.085+.014*sin(4*a),.068+.018*sin(a*5))
for x,y,z,r,h in [(-.074,0,.823,.149,.105),(.091,-.053,.816,.122,.075),(.055,.09,.82,.108,.095),(-.046,-.123,.83,.086,.072)]:
    bubble('Foam',x,y,z,r,h)
for a,z,h in [(4.06,.695,.125),(4.37,.737,.054),(5.56,.709,.087),(1.1,.70,.089)]:
    bubble('Foam',.257*cos(a),.257*sin(a),z,.039,h)
for a,z in [(4.14,.35),(4.16,.39),(5.39,.52),(5.45,.54),(5.28,.56),(4.47,.57),(4.85,.23)]:
    bubble('Sparkle',.258*cos(a),.258*sin(a),z,.0085,.011,'ffda66',6)

# Export material-tinted faces using the OBJ conventions of Forge 1.20.1.
# One material per palette swatch, no per-pixel approximation of the silhouette.
with (dest/'beer_mug.mtl').open('w',encoding='ascii') as out:
    for key in materials:
        rgb=' '.join('%.5f'%(c/255) for c in bytes.fromhex(key))
        out.write(f'newmtl metal_{key}\nKa 0 0 0\nKd {rgb}\nmap_Kd #skin\n\n')
lines=['mtllib beer_mug.mtl','o Titan_Mug','vt 0.25 0.25','vt 0.75 0.25','vt 0.75 0.75','vt 0.25 0.75']
faces={c:[] for c in materials}
normals={}
offset=0
for obj,palette in parts:
    m=obj.data
    # Each face samples the neutral enamel swatch, tinted by its material.
    uv=m.uv_layers.new(name='Enamel')
    for face in m.polygons:
        for i,coord in zip(face.loop_indices,[(.25,.25),(.75,.25),(.75,.75),(.25,.75)]):
            uv.data[i].uv=coord
    for v in m.vertices:
        x,y,z=v.co
        lines.append('v %.6f %.6f %.6f'%(x+.402,z+.025,.5-y))
    for face in m.polygons:
        assert len(face.vertices) in (3,4)
        ids=[]
        for j,i in enumerate(face.vertices):
            x,y,z=m.vertices[i].normal if face.use_smooth else face.normal
            key='vn %.5f %.5f %.5f'%(x,z,-y)
            idx=normals.setdefault(key,len(normals)+1)
            ids.append(f'{offset+i+1}/{j+1}/{idx}')
        faces[palette[face.material_index]].append('f '+' '.join(ids))
    offset+=len(m.vertices)
lines.extend(normals)
for key,group in faces.items():
    lines.append('usemtl metal_'+key)
    lines.extend(group)
(dest/'beer_mug.obj').write_text('\n'.join(lines)+'\n',encoding='ascii')
img=bpy.data.images.new('Enamel white',width=16,height=16)
img.pixels=[1.0]*(16*16*4)
img.filepath_raw=str(root/'src/main/resources/assets/titan/textures/item/enamel.png')
img.file_format='PNG'
img.save()
bpy.data.images.remove(img)
print('Titan mug',len(parts),'solid parts',offset,'vertices',sum(map(len,faces.values())),'faces')
scene.render.engine='BLENDER_WORKBENCH'
scene.display.shading.color_type='MATERIAL'
scene.display.shading.light='STUDIO'
scene.view_settings.view_transform='Standard'
bpy.context.preferences.filepaths.save_version=0
bpy.ops.wm.save_as_mainfile(filepath=str(source/'Titan-Mug.blend'),compress=True)
