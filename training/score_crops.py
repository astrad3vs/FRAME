"""Sample fast.ai Imagenette2-160 train and val, label nine 1.43x crops per photo with NIMA."""
import multiprocessing as mp
from pathlib import Path
import sys
import numpy as np
from PIL import Image,ImageOps
from ai_edge_litert.interpreter import Interpreter

def init():
    global net
    net=Interpreter(model_path='app/src/main/assets/aesthetic.tflite',num_threads=1)
    net.allocate_tensors()

def process(path):
    with Image.open(path) as im:
        frame=ImageOps.fit(im.convert('RGB'),(120,160),method=Image.Resampling.BILINEAR)
    ratings=[]
    for y in [0,24,48]:
        for x in [0,18,36]:
            crop=frame.crop((x,y,x+84,y+112)).resize((224,224),Image.Resampling.BILINEAR)
            net.set_tensor(net.get_input_details()[0]['index'],np.asarray(crop,dtype=np.float32)[None]/127.5-1)
            net.invoke()
            ratings.append(net.get_tensor(net.get_output_details()[0]['index'])[0]@np.arange(1,11))
    return np.asarray(frame),ratings

if __name__=='__main__':
    rng=np.random.default_rng(211)
    with mp.Pool(4,initializer=init) as pool:
        for split,n in [('train',1800),('val',200)]:
            paths=sorted((Path(sys.argv[1])/split).glob('*/*.JPEG'))
            rng.shuffle(paths)
            samples=[]
            for i,s in enumerate(pool.imap(process,paths[:n],chunksize=5)):
                samples.append(s)
                if (i+1)%100==0:print(split,i+1,flush=True)
            frames,y=zip(*samples)
            np.savez(sys.argv[2]+'/'+split+'.npz',frames=frames,y=y)
