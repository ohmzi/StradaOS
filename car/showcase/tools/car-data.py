"""Packs the 3D car for the demo: python tools/car-data.py FOLDER, with car.bin, paint.png and trim.png in it.
Make them with `python car3d/shape.py FOLDER`."""
import base64, json, pathlib, sys
here = pathlib.Path(__file__).resolve().parent.parent; made = pathlib.Path(sys.argv[1]); app = here.parent.parent / 'app/src/main/assets/car'
b64 = lambda f: base64.b64encode((made / f).read_bytes()).decode()
car = {'vert': (app / 'car.vert').read_text(), 'frag': (app / 'car.frag').read_text(), 'paint': b64('paint.png'), 'trim': b64('trim.png'), 'mesh': b64('car.bin')}
(here / 'site/car-data.js').write_text('// The 3D car: the mesh, the two drawings and the shaders. Made by tools/car-data.py\nconst CAR = ' + json.dumps(car) + ';\n')
