"""Packs the 3D car for the demo: python tools/car-data.py FOLDER, with car.bin, paint.png, trim.png and fit.json in it.
Make them with `python car3d/shape.py FOLDER`."""
import base64, json, pathlib, sys
here = pathlib.Path(__file__).resolve().parent.parent; made = pathlib.Path(sys.argv[1]); app = here.parent.parent / 'app/src/main/assets/car'
b64 = lambda f: base64.b64encode((made / f).read_bytes()).decode()
fit = json.loads((made / 'fit.json').read_text())
car = {'fit': {k: fit[k] for k in ('wheels', 'halos')}, 'vert': (app / 'car.vert').read_text(), 'frag': (app / 'car.frag').read_text().replace('\n', '\n' + fit['shader'], 1), 'paint': b64('paint.png'), 'trim': b64('trim.png'), 'mesh': b64('car.bin')}
assert not (made / 'relief.png').exists(), 'the demo only draws the sedan'
(here / 'site/car-data.js').write_text('// The 3D car: the mesh, the two drawings and the shaders. Made by tools/car-data.py\nconst CAR = ' + json.dumps(car) + ';\n')
