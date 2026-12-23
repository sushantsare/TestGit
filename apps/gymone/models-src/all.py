import time,shutil
from ex import *; import ex, enc
OUT='/home/claude/work/films'; FR='/home/claude/work/frames'; os.makedirs(OUT,exist_ok=True)
first='barbell_bench_press incline_dumbbell_press cable_fly seated_dumbbell_press dumbbell_lateral_raise rope_pushdown lat_pulldown barbell_row seated_cable_row face_pull barbell_curl hammer_curl squat romanian_deadlift leg_press leg_curl leg_extension standing_calf_raise incline_barbell_press pull_up one_arm_dumbbell_row cable_lateral_raise incline_dumbbell_curl overhead_cable_extension overhead_barbell_press preacher_curl skull_crusher cable_curl bulgarian_split_squat hip_thrust flat_dumbbell_press close_grip_pulldown hanging_leg_raise marching torso_twists arm_circles arm_swings shoulder_rolls leg_swings hip_circles push_up bodyweight_squat'.split()
ids=first+[i for i in EX if i not in first]; assert set(ids)==set(EX)
SIN='russian_twist bicycle_crunch torso_twists leg_swings marching'.split(); COS='mountain_climber arm_swings'.split()
for id in ids:
    out=f'{OUT}/{id}.mp4'
    if os.path.exists(out): continue
    e=EX[id]; d=f'{FR}/{id}'; t=time.time(); only=None; n=25; T=e.get('T',0)
    if e['kind']=='C':
        n=round(T*(24 if id in SIN+COS else 18)/2)*2 if id not in SIN else round(T*24/4)*4; eq=(lambda i:(n//2-i)%n) if id in SIN else (lambda i:(n-i)%n) if id in COS else (lambda i:i)
        only=[i for i in range(n) if i<=eq(i)]
        only=[i for i in only if not os.path.exists(f'{d}/{i:02d}.png')]
    run(id,d,n,only=only) if only is None or only else None
    if e['kind']=='C':
        for i in range(n):
            j=eq(i)
            if j<i: shutil.copy(f'{d}/{j:02d}.png',f'{d}/{i:02d}.png')
    kb=enc.encode(d,out,e['kind'],T); print('DONE',id,len(os.listdir(d)),'frames',round(time.time()-t),'s',kb,'KB',flush=True)
print('ALLDONE',flush=True)
