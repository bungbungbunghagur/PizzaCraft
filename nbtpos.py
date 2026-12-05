import gzip, struct, sys, glob, os

def read(f):
    t = f.read(1)[0]
    if t == 0: return None
    n = struct.unpack('>H', f.read(2))[0]
    name = f.read(n).decode('utf-8', 'ignore')
    return t, name, read_payload(f, t)

def read_payload(f, t):
    if t == 1: return struct.unpack('>b', f.read(1))[0]
    if t == 2: return struct.unpack('>h', f.read(2))[0]
    if t == 3: return struct.unpack('>i', f.read(4))[0]
    if t == 4: return struct.unpack('>q', f.read(8))[0]
    if t == 5: return struct.unpack('>f', f.read(4))[0]
    if t == 6: return struct.unpack('>d', f.read(8))[0]
    if t == 7:
        n = struct.unpack('>i', f.read(4))[0]; return list(f.read(n))
    if t == 8:
        n = struct.unpack('>H', f.read(2))[0]; return f.read(n).decode('utf-8', 'ignore')
    if t == 9:
        et = f.read(1)[0]; n = struct.unpack('>i', f.read(4))[0]
        return [read_payload(f, et) for _ in range(n)]
    if t == 10:
        d = {}
        while True:
            tag = read(f)
            if tag is None: return d
            d[tag[1]] = tag[2]
    if t == 11:
        n = struct.unpack('>i', f.read(4))[0]
        return [struct.unpack('>i', f.read(4))[0] for _ in range(n)]
    if t == 12:
        n = struct.unpack('>i', f.read(4))[0]
        return [struct.unpack('>q', f.read(8))[0] for _ in range(n)]
    raise ValueError(t)

for p in glob.glob('run/saves/PTTest/playerdata/*.dat'):
    with gzip.open(p, 'rb') as f:
        tag = read(f)
        d = tag[2]
        print(os.path.basename(p), 'Pos=', d.get('Pos'), 'Dim=', d.get('Dimension'), 'OnGround=', d.get('OnGround'), 'Health=', d.get('Health'))
