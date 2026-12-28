import sys,hashlib
import os
os.environ['TF_NUM_INTRAOP_THREADS']='2'
os.environ['TF_NUM_INTEROP_THREADS']='1'
import tensorflow as tf, numpy as np
from PIL import Image
m=tf.keras.applications.MobileNet(input_shape=(224,224,3),weights=None,include_top=False,pooling="avg")
net=tf.keras.Model(m.input,tf.keras.layers.Dense(10,activation="softmax")(m.output))
assert hashlib.sha256(open('weights_mobilenet_aesthetic_0.07.hdf5','rb').read()).hexdigest() == 'e563ad91b3d47410e45f7238f07ab8f6abd1bd0c4b18a4b0af9c681a21a91cb2'
net.load_weights("weights_mobilenet_aesthetic_0.07.hdf5")
from tensorflow.python.framework.convert_to_constants import convert_variables_to_constants_v2
f=convert_variables_to_constants_v2(tf.function(lambda x: net(x,training=False)).get_concrete_function(tf.TensorSpec([1,224,224,3],tf.float32)))
c=tf.lite.TFLiteConverter.from_concrete_functions([f])
c.optimizations=[tf.lite.Optimize.DEFAULT]
c.target_spec.supported_types=[tf.float16]
buf=c.convert()
open('aesthetic.tflite','wb').write(buf)
d=tf.lite.Interpreter(model_content=buf);d.allocate_tensors()
for a in [np.asarray(Image.open(sys.argv[1]).convert('RGB').resize((224,224))),np.full((224,224,3),125)]:
 x=np.float32(a[None])/127.5-1
 ref=net(x,training=False).numpy()[0]
 d.set_tensor(d.get_input_details()[0]['index'],x);d.invoke()
 out=d.get_tensor(d.get_output_details()[0]['index'])[0]
 print('scores',ref@np.arange(1,11),out@np.arange(1,11))
 assert abs((ref-out)@np.arange(1,11))<0.03
