"""Makes every film again from the pictures already rendered."""
import sys,os; from multiprocessing import Pool; from ex import EX; import enc
def go(i): return i,enc.encode(f'/home/claude/work/frames/{i}',f'{sys.argv[1]}/{i}.mp4',EX[i]['kind'],EX[i].get('T',0))
if __name__=='__main__':
    with Pool(2) as p:
        r=list(p.imap_unordered(go,EX)); print(len(r),'films',sum(k for _,k in r)//1024,'MB')
