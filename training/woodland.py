"""Fit on a registered pair of 288x384 RGB frames. No training images distributed.
python training/woodland.py before.png after.png
Dependencies: NumPy, Pillow, SciPy. Output is the flattened knot table in Woodland.kt.
"""
import sys
import numpy as np
from PIL import Image
from scipy.ndimage import zoom

x,y=[np.asarray(Image.open(path).convert("RGB"),float) for path in sys.argv[1:]]
assert x.shape==y.shape==(384,288,3)
h,w=x.shape[:2]
v,u=np.mgrid[:h,:w]
split=(v//32+u//32*3)%5==0
l=(x@[.3,.6,.1]).astype(int)
g=np.clip((x[:,:,1]-x[:,:,2])/45,0,1)
def soft(t):
 t=np.clip(t,0,1);return t*t*(3-2*t)
m=soft(1-((u/w-.59)/.51)**2-((v/h-.425)/.54)**2)
q=soft((v/h-.56)*3.6)
Y=l.reshape(16,24,12,24).mean((1,3))
def expand(Y):
 return zoom(Y,(24,24),order=1,grid_mode=True,mode='nearest')
s=soft((expand(Y)-36)/101)
t=np.clip(.48*m+.58*s-.64*q,0,1)
knots=np.arange(0,257,32)
A=np.maximum(0,1-abs(l[...,None]-knots)/32)
F=np.concatenate([A*((np.maximum(0,1-abs(t*3-i)))*c)[...,None] for i in range(4) for c in [1-g,g]],axis=2)
X=F[~split];T=y[~split]
D=np.diff(np.eye(72).reshape(8,9,72),2,axis=1).reshape(-1,72)
B=np.linalg.solve(X.T@X+np.eye(72)*0.15+35*D.T@D,X.T@T)
pred=F@B
print("Held-out block MAE", abs(pred-y)[split].mean())
for row in B.reshape(8,-1):
    print(",".join(f"{value:.3f}f" for value in row)+",")
