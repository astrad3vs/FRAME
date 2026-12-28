"""Smoke-test both actual APK assets. Supply an RGB photo containing a person."""
import sys
from zipfile import ZipFile, ZIP_STORED
from ai_edge_litert.interpreter import Interpreter
from PIL import Image
import numpy as np

with ZipFile(sys.argv[1]) as apk, Image.open(sys.argv[2]) as src:
    def load(name):
        path = 'assets/' + name + '.tflite'
        assert apk.getinfo(path).compress_type == ZIP_STORED
        net = Interpreter(model_content=apk.read(path), num_threads=2)
        net.allocate_tensors()
        return net

    def run(net, x):
        net.set_tensor(net.get_input_details()[0]['index'], x[None])
        net.invoke()
        return [net.get_tensor(t['index'])[0] for t in net.get_output_details()]

    img = src.convert("RGB")
    det = load("subjects")
    boxes, ids, confidence, count = run(det, np.asarray(img.resize((320, 320))))
    names = apk.read('assets/classes.txt').decode().splitlines()
    assert boxes.shape == (25, 4)
    assert any(names[int(ids[i])] == 'person' and confidence[i] >= .51 for i in range(int(count)))
    print('Top detection', names[int(ids[0])], confidence[0])

    nima = load("aesthetic")
    rgb = np.asarray(img.resize((224,224)),dtype=np.float32)
    ratings = []
    for view in (rgb, rgb*.4, np.minimum(rgb*1.5,255), rgb[:,::-1,:].copy(), rgb):
        p, = run(nima,view/127.5-1)
        assert p.shape == (10,) and (p >= 0).all() and abs(p.sum()-1)<1e-5
        ratings.append(float(p@np.arange(1,11)))
    print('NIMA scores', ratings)
    assert abs(ratings[0]-ratings[-1]) < 1e-5
    assert max(ratings)-min(ratings)>.01
