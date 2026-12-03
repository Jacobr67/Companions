"""internal preview only (coarse palette render of our own models; not shipped)"""
import sys, math
sys.argv=[sys.argv[0]]
sys.path[:0]=['/workspace/eden/showcase/perimeter-media','/workspace/eden/showcase','/workspace/eden/elevator','/workspace/eden']
import plib
from PIL import Image
plib.M='/tmp/cpm/'
NECK=(0,0.58,0.30); HIPS=[(sx*0.11,0.48,z) for z in (0.24,-0.26) for sx in (1,-1)]; TAIL=(0,0.57,-0.37)
def hound(head=0, legs=(0,0,0,0), tail=0, sit=0.0, lie=0.0, ry=0):
    # same pose maths as GameBridge.matrix (rotation about the rear hip, legs counter-rotated)
    ps=[plib.P('HnBody'), plib.P('HnHead',*NECK,rx=head), plib.P('HnTail',*TAIL,ry=tail)]
    for (x,y,z),a in zip(HIPS,legs): ps.append(plib.P('HnLeg',x,y,z,rx=a))
    return plib.G(ps,ry=ry)
def drone():
    ps=[plib.P('DnBody'), plib.P('DnLamp',0,-0.07,0.14)]
    for sz in (1,-1):
        for sx in (1,-1): ps.append(plib.P('DnRotor',sx*0.27,0.05,sz*0.27,ry=30*sx*sz))
    return plib.G(ps)
views=[(hound(),15,40),(hound(head=-15,legs=(25,-25,-25,25),tail=25),8,90),(drone(),25,30),(plib.G([plib.P('CpHouse')]),20,35)]
W=Image.new('RGBA',(900,640),(40,44,52,255))
for i,(g,rx,ry) in enumerate(views):
    W.alpha_composite(plib.render(plib.merge(g),450,320,rot_x=rx,rot_y=ry),((i%2)*450,(i//2)*320))
W.save('/workspace/eden/work/Companions/preview/sheet.png'); print('ok')
