import sys,json
from materialyoucolor.hct import Hct
from materialyoucolor.scheme.scheme_vibrant import SchemeVibrant
from materialyoucolor.scheme.scheme_expressive import SchemeExpressive
from materialyoucolor.scheme.scheme_tonal_spot import SchemeTonalSpot
from materialyoucolor.scheme.scheme_fidelity import SchemeFidelity
from materialyoucolor.dynamiccolor.material_dynamic_colors import MaterialDynamicColors as M
def scheme(seed,dark,kind=SchemeFidelity):
    s=kind(Hct.from_int(int('ff'+seed.lstrip('#'),16)),dark,0.0); o={}
    m=M()
    for k in dir(m):
        c=getattr(m,k)
        if hasattr(c,'get_hct'):
            try: h=c.get_hct(s); v=h.to_int()&0xffffff; o[k]='#%06x'%v
            except Exception as e: pass
    return o
if __name__=='__main__':
    for sd in sys.argv[1:]:
        for d in(0,1):
            o=scheme(sd,bool(d)); print(sd,d,{k:o.get(k) for k in('primary','onPrimary','primaryContainer','onPrimaryContainer','secondaryContainer','tertiary','tertiaryContainer','surface','surfaceContainer','surfaceContainerHigh','onSurface','onSurfaceVariant')})
