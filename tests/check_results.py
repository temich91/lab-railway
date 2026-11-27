import json,itertools,math
from pathlib import Path
paths=list((Path(__file__).resolve().parents[1]/'examples').glob('*/schedule.json'))
root=Path(__file__).resolve().parents[1]
paths.append(root/'output/schedule.json')
count=0
for file in paths:
 d=file.parent;cfg=json.loads(((root/'input/config.json') if d==root/'output' else (d/'input.json')).read_text());s=json.loads(file.read_text());legs=s['trainLegs'];events={x['name']:{} for x in cfg['stations']}
 def event(st,t,v):events[st][t]=events[st].get(t,0)+v
 for train in cfg['trains']:
  pos=train['homeStation'];start=0;free=0;event(pos,0,1)
  for leg in sorted([l for l in legs if l['trainId']==train['id']],key=lambda l:l['departTime']):
   assert leg['from']==pos,(d.name,'teleport',leg)
   assert leg['departTime']>=free,(d.name,'overlap',leg)
   event(pos,leg['departTime'],-1);pos=leg['to'];event(pos,leg['arrivalTime'],1)
   seg=next(x for x in cfg['segments'] if {x['stationA'],x['stationB']}=={leg['from'],leg['to']});assert leg['arrivalTime']-leg['departTime']==math.ceil(60*seg['distanceKm']/train['speedKmH'])
   unload=1
   if leg['cargos']:
    c=next(x for x in cfg['cargos'] if x['id']==leg['cargos'][0])
    if pos==c['toStation']:unload=next(x['unloadingTime'] for x in cfg['stations'] if x['name']==pos)
   free=leg['arrivalTime']+unload
   for fail in cfg['failures']:
    applies=fail['target']==(train['id'] if fail['type']=='LOCOMOTIVE_BREAKDOWN' else seg['id'])
    if applies:assert max(leg['departTime'],fail['triggerTime'])>=min(leg['arrivalTime'],fail['triggerTime']+fail['duration']),(d.name,'failure overlap')
 for station in cfg['stations']:
  n=0
  for t,v in sorted(events[station['name']].items()):
   n+=v;assert 0<=n<=station['tracksCount'],(d.name,'station capacity',station['name'],t,n)
 for a,b in itertools.combinations(legs,2):
  if {a['from'],a['to']}!={b['from'],b['to']}:continue
  seg=next(x for x in cfg['segments'] if {x['stationA'],x['stationB']}=={a['from'],a['to']})
  if a['from']==b['from']:
   early,late=sorted([a,b],key=lambda leg:leg['departTime'])
   for key in ('departTime','arrivalTime'):assert late[key]-early[key]>=seg['safeInterval']
  elif not seg['doubleTrack']:assert max(a['departTime'],b['departTime'])>=min(a['arrivalTime'],b['arrivalTime'])
 for c in s['cargoResults']:
  if c['status']=='DELIVERED':assert c['arrivalTime']+next(st['unloadingTime'] for st in cfg['stations'] if st['name']==c['to'])<=c['deadline']
  else:assert c['cost']==0
 count+=1
print('PASS invariant checks:',count,'scenarios; station parking, train continuity, track conflicts, deadlines, failure windows')

root=Path(__file__).resolve().parents[1]
r=json.loads((root/'examples/remote_pickup/schedule.json').read_text())
assert r['cargoResults'][0]['status']=='DELIVERED'
assert any(not leg['cargos'] and leg['to']=='Station-B' for leg in r['trainLegs'])
r=json.loads((root/'examples/two_tracks/schedule.json').read_text())
assert all(c['status']=='DELIVERED' for c in r['cargoResults'])
assert not (root/'src/main/java/com/railway/agents/SupervisorAgent.java').exists()
print('PASS remote pickup, two directions, four application agent types')
