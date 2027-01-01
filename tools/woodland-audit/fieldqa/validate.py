#!/usr/bin/env python3
"""Read independent MCA blockstates, natural leaf distances and original spruce controls."""
import collections,json,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from plot import World,read_tree,category
from botanic_plot import checked_stats
def load(run):
    p=Path(run)/'world';w=World(p/'world/dimensions/minecraft/overworld/region')
    return {(int(row),f):read_tree(w,int(x),int(y),int(z)) for row,f,x,y,z in
            (l.split('\t') for l in (p/'placements.tsv').read_text().splitlines())}
def spruce_check(new,old,key,row):
    # Independently compare every saved coordinate to a clean native placement on the matching seed.
    # A true full foot may shorten the native decay distance, but must never add/delete/move any leaf.
    assert new.keys()==old.keys(),('spruce occupancy changed',row,key)
    changes=0;distance_updates=0;leaves=0
    for pos,(b,pr) in new.items():
       prev,pp=old[pos]
       if category(b)=='leaves':
          assert b==prev and {k:v for k,v in pr.items() if k!='distance'}=={k:v for k,v in pp.items() if k!='distance'},('changed needles',key,pos)
          if pp.get('distance')!=pr.get('distance'):distance_updates+=1
          leaves+=1
       elif (b,pr)!=(prev,pp):
          x,y,z=pos
          assert x==z==0 and 0<=y<=1 and prev=='minecraft:spruce_fence' and b=='minecraft:spruce_log' and pr.get('axis','y')=='y',('unexpected spruce edit',key,pos,prev,b)
          changes+=1
    bark=new[(0,0,0)][0]=='minecraft:spruce_log'
    assert (changes in (1,2) if bark else changes==0 and new==old),('base vs canopy',key,row,changes)
    if row in (9,10):assert (row==9)==bark,('bad stem selector',row,key)
    stats=checked_stats(new)
    assert stats['supported_leaves']==stats['leaves'] and not stats['distance_7'] and not stats['horizontal_rails'] and not stats['floating_woody_blocks']
    return {'bark':bark,'base_logs_changed':changes,'matching_needle_voxels':leaves,'distance_updates':distance_updates}
def main():
 t=load(sys.argv[1]);baseline=load(sys.argv[2]);result={};spruces={}
 for (row,key),blocks in t.items():
    d=checked_stats(blocks)
    if row==5:assert baseline[row,key]==blocks,('spruce regression',key)
    if key.endswith('_stand'):
       oldkey=key.replace('_stand','_clean')
       other=baseline[(5,oldkey)] if row==8 else t[(row+2,oldkey)]
       spruces[f'{row}/{key}']=spruce_check(blocks,other,key,row)
    if not key.endswith('_field'):continue
    log=[p for p,(b,_) in blocks.items() if category(b)=='wood'];wood=[p for p,(b,_) in blocks.items() if category(b) in ('wood','fence')]
    assert d['leaves']>=12 and d['leaves']==d['supported_leaves'] and not d['distance_7'],(row,key,d)
    assert not d['horizontal_rails'] and not d['floating_woody_blocks'],(row,key,d)
    assert all(x==0 and z==0 for x,y,z in wood)
    assert d['radius']<=(3 if key.startswith('village_') else 5) and d['height']-1-max(y for x,y,z in log)>=2
    assert all(not (q in ('true',True,1)) for n,pr in blocks.values() if n.endswith('_leaves') for q in [pr.get('persistent','false')])
    assert all(pr.get('axis','y')=='y' for n,pr in blocks.values() if category(n)=='wood')
    # Independently recompute the shortest six-neighbour distance. Require *each* recorded blockstate to match.
    de={p:0 for p in log};queue=collections.deque(log);leaves={p for p,(b,_) in blocks.items() if category(b)=='leaves'}
    lowest=min(y for x,y,z in leaves)
    assert 1<=lowest<=3,('lifted crown',row,key,lowest)
    bark=category(blocks[(0,0,0)][0])=='wood'
    if row in (6,7):assert bark==(row==6),('base material',row,key)
    main=min(y for x,y,z in log if all((x+dx,y,z+dz) in leaves for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))))
    assert main<=3 and (not bark or all((0,y,0) in log for y in range(main))),('grounded bark',row,key)
    if row!=4:
       assert all((x+dx,y,z+dz) in leaves for x,y,z in log if y>=main for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))),('exposed log inside crown',row,key)
    d['base_material']=blocks[(0,0,0)][0];d['base_bark']=bark;d['lowest_leaf']=lowest;d['main_crown_start']=main
    while queue:
       x,y,z=queue.popleft()
       for dx,dy,dz in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
          n=(x+dx,y+dy,z+dz)
          if n in leaves and n not in de:de[n]=de[x,y,z]+1;queue.append(n)
    assert all(int(blocks[p][1]['distance'])==de[p] for p in leaves),(row,key)
    result[f'{row}/{key}']=d
 assert len(baseline)==7 and len(t)==120 and len(result)==63 and len(spruces)==21
 summary={'native_success':len(t),'native_refused_expected':1,'new_specimens':len(result),'new_leaf_blocks':sum(v['leaves'] for v in result.values()),'no_side_wood':True,'exact_distance_all':True,'low_crown_all':True,'covered_leader_unobstructed':True,'both_bases_species':sum(result['6/'+k]['base_bark'] and not result['7/'+k]['base_bark'] for r,k in t if r==6),'natural_sample_barked':sum(v['base_bark'] for k,v in result.items() if k.split('/')[0] in ('0','1','2')),'natural_sample_n':36,'matched39_leaves':sum(v['leaves'] for k,v in result.items() if int(k.split('/')[0])<6),'legacy_spruce_native_unchanged':len(baseline),'spruce_matched_pairs':len(spruces),'spruce_matching_leaf_voxels':sum(v['matching_needle_voxels'] for v in spruces.values()),'mixed_bases_spruce_forms':7,'spruce_base_log_changes':sum(v['base_logs_changed'] for v in spruces.values()),'species':len(set(k.split('/')[1] for k in result))}
 print(json.dumps(summary));Path(sys.argv[3]).write_text(json.dumps({'summary':summary,'specimens':result,'spruces':spruces},indent=2)+'\n')
if __name__=='__main__':main()
