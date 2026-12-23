import cv2, numpy as np
G=None
def mid(a,b):
    """picture halfway between two neighbouring ones (uint8 RGB)"""
    global G
    h,w=a.shape[:2]
    if G is None: G=np.stack(np.meshgrid(np.arange(w,dtype=np.float32),np.arange(h,dtype=np.float32)),-1)
    ga,gb=cv2.cvtColor(a,cv2.COLOR_RGB2GRAY),cv2.cvtColor(b,cv2.COLOR_RGB2GRAY); d=cv2.DISOpticalFlow_create(cv2.DISOPTICAL_FLOW_PRESET_MEDIUM); d.setFinestScale(0)
    f=d.calc(ga,gb,None); r=d.calc(gb,ga,None)
    x=cv2.remap(a,G-f*.5,None,cv2.INTER_CUBIC,borderMode=cv2.BORDER_REPLICATE); y=cv2.remap(b,G-r*.5,None,cv2.INTER_CUBIC,borderMode=cv2.BORDER_REPLICATE)
    return cv2.addWeighted(x,.5,y,.5,0)
