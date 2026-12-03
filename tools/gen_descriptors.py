"""Companions: writes data/descriptors/*.json. Never rename these files or the mod id: the loader makes each
descriptor's uid from "edenmod:<mod id>:<file name>" and the mod's code looks them up by file name.
  companions-hound
      the pet: not buildable, never saved as a piece (the mod creates it while you play and keeps its name and
      orders in its own file). Every part uses the game's Elevator behaviour (35) so the loader's onPieceMatrix hook
      can move legs, head and tail; no colliders.
  companions-house
      the Companion House: a normal buildable piece (build menu "Companions", data/menu.json), saved with the world.
      Behaviour 35 lets the mod find placed houses (onPieceUpdate) and handle "use" (onPieceUse).
Joint positions must match models/gen_models.py (HN_NECK, HN_HIPS, HN_TAIL).
Usage: python3 tools/gen_descriptors.py <data/descriptors folder>
"""
import json, os, sys, copy
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, '..', 'data', 'descriptors')
os.makedirs(OUT, exist_ok=True)
TPL = json.load(open(os.path.join(HERE, 'descriptor-template.json')))

def jhash(s):
    h = 0
    for ch in s: h = (31 * h + ord(ch)) & 0xFFFFFFFF
    return h - (1 << 32) if h >= 1 << 31 else h

def model_uid(name): return jhash(name.replace('_', '-').replace(' ', '-') + ' FBX')

MOVING = 35   # the game's Elevator behaviour, forwarded to the mod by the loader

def part(model, ox=0.0, oy=0.0, oz=0.0, colliders=False):
    return {"PartUid": model_uid(model), "CustomBehaviourId": MOVING, "ActivationMode": 1, "AngleX": 0.0, "AngleY": 0.0,
            "AngleZ": 0.0, "OffsetX": ox, "OffsetY": oy, "OffsetZ": oz, "Scale": 1.0, "NoColliders": not colliders, "Parameters": []}

def companion(fname, name, text, main, children):
    d = copy.deepcopy(TPL)
    d['Name'] = name; d['Description'] = text
    m = part(main); m['Childrens'] = children
    d['Main'] = m
    d['ClassId'] = 0
    d['IsPersistent'] = False; d['Unbreakable'] = True; d['ResistsToWater'] = True; d['HasPhysics'] = False
    d['Hidden'] = True; d['CanBeCrafted'] = False; d['Price'] = 0
    d['Cost']['CanBeBuilt'] = False
    d['InventoryMaxAmount'] = 0; d['InventoryMaxAmountIn'] = 0; d['InventoryMaxAmountOut'] = 0
    d['UpdateRate'] = 0.1
    with open(os.path.join(OUT, fname + '.json'), 'w') as f: json.dump(d, f, indent=2)
    print(fname, '->', name, len(children), 'sub-parts')

def building(fname, name, text, main, children=(), size=0.25):
    d = copy.deepcopy(TPL)
    d['Name'] = name; d['Description'] = text
    m = dict(main); m['ActivationMode'] = 1
    if children: m['Childrens'] = list(children)
    d['Main'] = m
    d['ElementSize'] = size
    d['PositionOnGrid'] = True; d['AngleOnGrid'] = True; d['PlaceOnGround'] = True; d['DefaultAngleAdd'] = 90.0
    with open(os.path.join(OUT, fname + '.json'), 'w') as f: json.dump(d, f, indent=2)
    print(fname, '->', name, '(buildable)')

NECK = (0.0, 0.58, 0.30)
HIPS = [(sx * 0.11, 0.48, z) for z in (0.24, -0.26) for sx in (1, -1)]
TAIL = (0.0, 0.57, -0.37)

hound = [part('HnHead', *NECK), part('HnTail', *TAIL)] + [part('HnLeg', *h) for h in HIPS]
companion('companions-hound', 'Trail Hound', 'Your loyal companion. It follows you, waits where you tell it and keeps you company at home.',
          'HnBody', hound)
building('companions-house', 'Companion House',
         'A home for your Trail Hound, with a water bowl by the door. Use it to send your hound home or call it back.',
         part('CpHouse', colliders=True))
