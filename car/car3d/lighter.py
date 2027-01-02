"""Adds a lighter copy of a car's parts, for while it moves: python lighter.py FOLDER (after split.py, which calls it; needs pip meshoptimizer)

On a car screen the moving car is some 450 dots long and has 240,000 triangles, most of them smaller than a dot. The graphics chip pays for each.
The copies use the same points, just fewer triangles, and are called like the part with a - instead of the + (or before the name).
What bounds a group stays as it is, so nothing opens up between them. Edges (+?E) and lamps (+?L) lose less: more of their shape is in the triangles.
"""
import ctypes, struct, sys, numpy as np
from pathlib import Path

ALSO = ('mirror', 'seats', 'cabin', 'wells', 'bay', 'boot', 'steer', 'wheel', 'rails')
OFF, TURN = .004, .03                                                  # how far the skin may move, in metres, and what a whole turn of the light counts as

def lighter(folder):
    import meshoptimizer as mo
    f = Path(folder) / 'car.bin'; raw = f.read_bytes(); np_, nv, ni = struct.unpack('<III', raw[:12]); o = 12 + np_*16
    parts = [(raw[p:p+8].rstrip(b'\0').decode(), *struct.unpack('<II', raw[p+8:p+16])) for p in range(12, o, 16)]
    first = [a for n, a, c in parts if n[0] == '-']; ni = min(first + [ni]); parts = [p for p in parts if p[0][0] != '-']
    pts = raw[o:o+nv*16]; F = np.frombuffer(raw[o+nv*16:], '<u2')[:ni]
    q = np.frombuffer(pts, np.dtype([('p', '<i2', 3), ('s', '<i2'), ('n', '<i2', 4)]))
    P = (q['p']*1e-4).astype('f4'); A = np.column_stack([q['n']/32767, q['s']*1e-4]).astype('f4')
    more, out, at = [], [F], ni; was = now = 0
    for n, a, c in parts:
        if n[0] != '+' and n not in ALSO: continue
        t = F[a:a+c].astype('u4'); d = np.zeros_like(t)
        k = simplify(mo, t, P, A, d, *((3, OFF/2) if n[0] == '+' and n[2] in 'EL' else (10, OFF)))
        d = mo_order(mo, d[:k], nv); more.append(('-' + n.lstrip('+'), at, k)); out.append(d.astype('<u2')); at += k; was += c; now += k
        print(f'{n} {c//3} -> {k//3}', end=', ')
    with open(f, 'wb') as w:
        w.write(struct.pack('<III', len(parts) + len(more), nv, at))
        for n, a, c in parts + more: w.write(n.encode().ljust(8, b'\0') + struct.pack('<II', a, c))
        w.write(pts); w.write(np.concatenate(out).tobytes())
    print(f'\nlighter: {was//3} -> {now//3}')

def simplify(mo, t, P, A, d, less, off):
    from meshoptimizer._loader import lib                                # its own wrapper passes lengths as 32 bits, which crashes
    f, z, v = ctypes.c_float, ctypes.c_size_t, ctypes.c_void_p; w = np.array([TURN]*3 + [TURN/2, .2], 'f4'); e = f()
    call = lib.meshopt_simplifyWithAttributes; call.restype = z; call.argtypes = [v, v, z, v, z, z, v, z, v, z, v, z, f, ctypes.c_uint, v]
    return call(d.ctypes.data, t.ctypes.data, len(t), P.ctypes.data, len(P), P.strides[0], A.ctypes.data, A.strides[0], w.ctypes.data, 5, None, len(t)//(less*3)*3, off, mo.SIMPLIFY_LOCK_BORDER | mo.SIMPLIFY_ERROR_ABSOLUTE, ctypes.byref(e))

def mo_order(mo, t, nv):
    d = np.zeros_like(t); mo.optimize_vertex_cache(d, t, len(t), nv); return d

if __name__ == '__main__': lighter(sys.argv[1])
