"""Blender 5 authoring. The same vertices drive shape keys and the LumenFX LFC1 stream.
Set asset_dir to the luoyu_umbrellas asset folder and export_dir to the output directory.
"""
import bpy, math, struct, json
from pathlib import Path
from mathutils import Vector
from math import pi, cos, sin
from functools import partial

asset_dir, export_dir = Path(asset_dir), Path(export_dir)
(export_dir/'源文件').mkdir(exist_ok=True,parents=True)
(asset_dir/'canopies').mkdir(exist_ok=True)
bpy.context.preferences.filepaths.save_version=0
bpy.context.scene.render.fps=30
bpy.context.scene.frame_start=1
bpy.context.scene.frame_end=40
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
TAU=pi*2
def pt(v):
    return (v.x,-v.z,v.y)

def mat(name,part):
    m=bpy.data.materials.new(('Clear PVC','Rice paper','Steel','Trim')[part])
    m.use_nodes=True
    nt=m.node_tree
    surf=nt.nodes.get('Principled BSDF')
    surf.inputs['Roughness'].default_value=[.16,.68,.27,.41][part]
    surf.inputs['Metallic'].default_value= .81 if part==2 else 0
    def tex(suffix):
        node=nt.nodes.new('ShaderNodeTexImage')
        node.image=bpy.data.images.load(str(asset_dir/'textures/canopy'/(name+suffix+'.png')),check_existing=True)
        node.interpolation='Closest'
        node.image.pack()
        node.location=(-705,150 if not suffix else -180)
        return node
    c=tex('')
    nt.links.new(c.outputs['Color'],surf.inputs['Base Color'])
    if part==0:
        nt.links.new(c.outputs['Alpha'],surf.inputs['Alpha'])
        m.surface_render_method='DITHERED'
        surf.inputs['Coat Weight'].default_value=.28
    if part<=1:
        n=tex('_n')
        n.image.colorspace_settings.name='Non-Color'
        norm=nt.nodes.new('ShaderNodeNormalMap')
        norm.location=(-390,-180)
        nt.links.new(n.outputs['Color'],norm.inputs['Color'])
        nt.links.new(norm.outputs['Normal'],surf.inputs['Normal'])
    return m

class Assembly:
    def __init__(self,paper):
        self.paper=paper
        self.name='oil_paper_umbrella' if paper else 'clear_umbrella'
        self.panels,self.radius,self.sag,self.curve=(24,.87,.32,.14) if paper else (8,.81,.47,.97)
        self.verts=[];self.uv=[];self.faces=[]
    def add(self,points,uv):
        i=len(self.verts)
        self.verts.append([Vector(p) for p in points])
        self.uv.append(uv)
        return i
    def face(self,vs,part,gpu=True):
        self.faces.append((vs,part,gpu))
    def link(self,a,b,part,gpu=True,flip=False):
        for j in range(len(a)):
            k=(j+1)%len(a)
            quad=[a[j],a[k],b[k],b[j]]
            self.face(quad[::-1] if flip else quad,part,gpu)
    def tube(self,fn,r,color,n=8,guide=(1,0,0),loop=False):
        # Sweep each pose around a stable guide. The guide cannot flip at the folded pole.
        paths=[[Vector(p) for p in fn(t)] for t in (0,.5,1)]
        rows=[]
        for i in range(len(paths[0])):
            bases=[]
            for path in paths:
                a=path[i-1] if i or loop else path[0]
                b=path[(i+1)%len(path)] if loop or i+1<len(path) else path[i]
                axis=(b-a).normalized()
                side=axis.cross(Vector(guide)).normalized()
                up=axis.cross(side)
                bases.append((path[i],side,up))
            radius=r[i] if isinstance(r,(list,tuple)) else r
            row=[]
            for j in range(n):
                phi=(j+.5)*TAU/n
                row.append(self.add([p+(cos(phi)*s+sin(phi)*u)*radius for p,s,u in bases],
                    ((color+.5+.405*cos(phi))/8,.009+.019*i/(len(paths[0])-1))))
            rows.append(row)
        part=2 if color==0 else 3
        for a,b in zip(rows,rows[1:]):
            self.link(a,b,part)
        if loop:self.link(rows[-1],rows[0],part)
        else:
            for k in [0,-1]:
                row=rows[k] if k else rows[k][::-1]
                for i in range(1,len(row)-1):self.face([row[0],row[i],row[i+1]],part)
    def crown(self,t,a,f):
        d=1-cos(a*self.panels)
        radius=(.041+(self.radius-.041)*t)*(1-d*(.004 if self.paper else .026))
        radius+=(1-t)*.0115*d*sin(pi*f)
        y=-(.88+(self.sag-.88)*t)*f*(1-self.curve*t*(1-f))
        return Vector((radius*f*cos(a),y,radius*f*sin(a)))

    bands=tuple(.055+.945*i/12 for i in range(13))
    def membrane(self):
        samples=self.panels*(4 if self.paper else 10)
        part=int(self.paper)
        rings=[]
        for side in (0,1):
            rows=[]
            for f in self.bands:
                row=[]
                for j in range(samples):
                    a=j*TAU/samples
                    pts=[self.crown(t,a,f)-Vector((0,.0028*side,0)) for t in (0,.5,1)]
                    row.append(self.add(pts,(.5+.446*f*cos(a),.5+.446*f*sin(a))))
                rows.append(row)
            # The double-sided in-game pipeline needs one skin. Close both
            # surfaces for the editable mesh and the GLB export.
            for inner,outer in zip(rows,rows[1:]):
                self.link(inner,outer,part,side==0,side==1)
            rings.append(rows)
        self.link(rings[0][-1],rings[1][-1],part,self.paper)
        self.link(rings[1][0],rings[0][0],part,False)
        self.tube(lambda t:[self.crown(t,j*TAU/samples,1) for j in range(samples)],
                  .005,5 if self.paper else 2,6,(0,1,0),True)

    def frame(self):
        rib=3 if self.paper else 0
        cap=4 if self.paper else 1
        def rod(y1,y2,r,c):
            self.tube(lambda t:[(0,y1,0),(0,y2,0)],r,c,4)
        # A single ferrule seated over the folded cloth. The underside follows
        # the sliding collar, leaving only the bevel and a short finial exposed.
        rod(-1.287,.009,.022 if self.paper else .015,rib)
        self.tube(lambda t:[(0,y,0) for y in (-.064,-.026,-.004,.013)],
                  [.024,.036,.053,.042],rib,6)
        if self.paper:
            self.tube(lambda t:[(0,y,0) for y in (-.003,.010,.017,.040,.064,.068)],
                      [.066,.061,.037,.027,.022,.018],4,8)
            rod(.013,.020,[.048,.037],5)
        else:
            self.tube(lambda t:[(0,y,0) for y in (.001,.009,.015,.022,.066,.072)],
                      [.054,.049,.029,.019,.014,.009],1,8)
        def runner(t):
            return -.807+(.472 if self.paper else .503)*t+.116*t*(1-t)
        self.tube(lambda t:[(0,runner(t)+off,0) for off in (-.054,-.046,-.011,.004,.024)],
                  [.020,.026,.026,.040,.034],cap,6)
        for j in range(self.panels):
            a=j*TAU/self.panels
            guide=(-sin(a),0,cos(a))
            under=Vector((0,-.011,0))
            self.tube(lambda t:[self.crown(t,a,f)+under for f in self.bands],
                      .009 if self.paper else .0075,rib,4,guide)
            def brace(t):
                base=Vector((.035*cos(a),runner(t)+.012,.035*sin(a)))
                return [base,self.crown(t,a,.48)+under]
            self.tube(brace,.007 if self.paper else .006,rib,4,guide)
        if self.paper:
            # The wood narrows where the fingers close. Two fine bindings secure
            # a cord that passes through the foot of the handle.
            self.tube(lambda t:[(0,y,0) for y in (-1.397,-1.384,-1.346,-1.223,-1.167,-1.148)],
                      [.023,.033,.031,.027,.032,.022],3,8)
            rod(-1.183,-1.168,.0355,4)
            rod(-1.378,-1.364,.037,5)
            self.tube(lambda t:[(-.021,-1.367,0),(-.048,-1.398,-.006),
                                (-.039,-1.434,.013*t),(.015,-1.442,.020*t),
                                (.034,-1.395,.011),(.019,-1.367,0)],.0055,5,4,(0,0,1))
            self.tube(lambda t:[(-.023,-1.433,.017*t),(-.026,-1.453,.019*t),
                                (-.031,-1.465,.023*t),(-.034,-1.482,.026*t),
                                (-.046,-1.574,.047*t)],[.007,.018,.010,.013,.025],5,5)
            self.tube(lambda t:[(-.032,-1.466,.023*t),(-.034,-1.478,.026*t)],.014,6,5)
        else:
            # The crook turns out from the wrist. A low facet count keeps the
            # silhouette readable while the taper removes the squared-off ends.
            self.tube(lambda t:[(0,-1.141,0),(0,-1.17,0),(0,-1.31,0),
                                (-.008,-1.35,0),(-.034,-1.38,0),(-.070,-1.391,0),
                                (-.105,-1.383,0),(-.13,-1.358,0),(-.141,-1.325,0),
                                (-.141,-1.289,0),(-.136,-1.273,0),(-.132,-1.268,0)],
                      [.016,.024,.022,.021,.021,.022,.022,.021,.020,.019,.016,.009],1,8,(0,0,1))
            rod(-1.17,-1.16,[.025,.023],0)

    def create(self):
        self.frame()
        self.membrane()
        mesh=bpy.data.meshes.new(self.name)
        mesh.from_pydata([pt(p[2]) for p in self.verts],[],[v for v,_,_ in self.faces])
        obj=bpy.data.objects.new(self.name,mesh)
        bpy.context.scene.collection.objects.link(obj)
        bpy.context.view_layer.objects.active=obj
        obj.select_set(True)
        mats=sorted(set(part for vs,part,gpu in self.faces))
        for k in mats:mesh.materials.append(mat(self.name,k))
        uv=mesh.uv_layers.new(name='UVMap')
        for poly,(_,part,_) in zip(mesh.polygons,self.faces):
            poly.material_index=mats.index(part)
            poly.use_smooth=False
            for li in poly.loop_indices:
                u,v=self.uv[mesh.loops[li].vertex_index]
                uv.data[li].uv=(u,1-v)
        mesh.update()
        obj.shape_key_add(name='Open')
        stow=obj.shape_key_add(name='Folded')
        bend=obj.shape_key_add(name='Runner')
        for i,(c,m,o) in enumerate(self.verts):
            stow.data[i].co=pt(c)
            bend.data[i].co=pt(o+m-(c+o)*.5)
        for f in range(1,41):
            t=min(1,(f-1)/15.625) if f<=19 else max(0,1-(f-19)/18.99)
            t=t*t*(3-2*t)
            stow.value=1-t
            bend.value=4*t*(1-t)
            for key in [stow,bend]:key.keyframe_insert(data_path='value',frame=f)
        act=mesh.shape_keys.animation_data.action
        act.name=self.name+' | Deploy and stow'
        for layer in act.layers:
            for strip in layer.strips:
                for bag in strip.channelbags:
                    for fc in bag.fcurves:
                        for kp in fc.keyframe_points:
                            kp.handle_left_type=kp.handle_right_type='FREE'
                        pts=fc.keyframe_points
                        for i,kp in enumerate(pts):
                            slope=(pts[min(len(pts)-1,i+1)].co.y-pts[max(0,i-1)].co.y)*.5
                            kp.handle_left=kp.co-Vector((1/3,slope/3))
                            kp.handle_right=kp.co+Vector((1/3,slope/3))
        # A single outward sheet in the transparent pass prevents double opacity.
        rigid=bytearray(); film=bytearray()
        for vs,part,gpu in self.faces:
            if not gpu: continue
            out=film if part==0 else rigid
            for j in range(1,len(vs)-1):
                for i in [vs[0],vs[j],vs[j+1]]:
                    c,m,o=self.verts[i]
                    out.extend(struct.pack('<12f',*c,*m,*o,*self.uv[i],part))
        with (asset_dir/'canopies'/(self.name+'.lfc')).open('wb') as stream:
            stream.write(struct.pack('>4sii',b'LFC1',(len(rigid)+len(film))//48,len(rigid)//48))
            stream.write(rigid);stream.write(film)
        return obj

objects=[]
for paper in (False,True):
    bpy.ops.object.select_all(action='DESELECT')
    obj=Assembly(paper).create()
    objects.append(obj)
    bpy.context.scene.frame_set(18)
    bpy.ops.export_scene.gltf(filepath=str(export_dir/'源文件'/(obj.name+'.glb')),use_selection=True,export_format='GLB',
        export_animations=True,export_morph=True,export_frame_range=True,export_force_sampling=True,export_animation_mode='SCENE')
objects[0].location.x=-1.035
objects[1].location.x=1.035
bpy.context.scene.frame_set(18)
bpy.ops.wm.save_as_mainfile(filepath=str(export_dir/'源文件'/'Rain Atelier.blend'))
result={o.name:[len(o.data.vertices),len(o.data.polygons)] for o in objects}

