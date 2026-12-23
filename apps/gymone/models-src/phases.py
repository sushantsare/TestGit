import sys;sys.path.insert(0,'/home/claude/work')
from ex import EX; import enc
o=['package com.sushant.gymone.ui.components','','/** What the film of one exercise shows: its length and the words for each part of the repetition (up to which fraction). */','class Film(val ms: Long, vararg val steps: Pair<Float, String>)','','/** Written by models-src/phases.py from the same table the films are made from. */','internal val FILMS: Map<String, Film> = mapOf(']
n=lambda s:s
rows={'straight_bar_pushdown':('A',('Push down','Return slowly'),0)}
for i,e in EX.items(): rows[i]=(e['kind'],e['say'],e.get('T',0))
for i in sorted(rows):
    k,s,T=rows[i]; ms={'A':3900,'B':3900,'D':3200}.get(k,round(T*30)*1000//30)
    o.append(f'    "{i}" to Film({ms}, '+', '.join(f'{a if a!=1 else 1}f to "{b}"' for a,b in enc.phases(k,s))+'),')
o.append(')'); open(sys.argv[1],'w').write('\n'.join(o)+'\n')
