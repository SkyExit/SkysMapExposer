from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
import json, struct, zlib, random, math, time, sys, pathlib
from functools import lru_cache

root=pathlib.Path(__file__).parent
def png_chunk(key, data):
    return struct.pack('>I',len(data))+key+data+struct.pack('>I',zlib.crc32(key+data))
def tile(lod, x, z):
    # Synthetic flat map. A small road grid, river and scattered trees.
    n=501
    scale=5**(lod-1)
    rows=[]
    for j in range(n):
        plane=bytearray([0])
        b=(z*500+j)*scale
        for i in range(n):
            a=(x*500+i)*scale
            if abs(a - 170 * math.sin(b/120) - 320) < 35: colour=(61,95,176)
            elif abs(a%128-64)<4 or abs(b%128-64)<4: colour=(168,148,114)
            elif (a//12 * 44 + b//12 * 39)%31 < 4: colour=(66,113,45)
            else: colour=(112,159,68)
            plane.extend((*colour,255))
        rows.append(plane)
    data=b''.join(rows)+(b'\x00'+bytes([0,0,64,255])*n)*n
    return b'\x89PNG\r\n\x1a\n'+png_chunk(b'IHDR',struct.pack('>IIBBBBB',n,2*n,8,6,0,0,0))+png_chunk(b'IDAT',zlib.compress(data,2))+png_chunk(b'IEND',b'')
@lru_cache(maxsize=32)
def load(lod, x, z):
    return (root/('tile-%d-%d-%d.png'%(lod,x%4,z%4))).read_bytes()
def markers(count):
    rng=random.Random(42)
    sets={n: {'label':n,'markers':{}} for n in ('Shops','Farms','Bases','Stations')}
    for i in range(count):
        name=list(sets)[i%4]
        x,z=rng.randint(-2500,2500),rng.randint(-2500,2500)
        if i<5: x,z=[(130,20),(-280,120),(-150,-150),(200,-250),(360,180)][i]
        sets[name]['markers'][str(i)]={'type':'poi','label':name+' '+str(i),'position':dict(x=x,y=64,z=z),'detail':'Local test marker'}
    if (root/'markers-on').exists():
        def point(x,z): return dict(x=x,z=z)
        def poi(name,x,z,icon): return dict(type='poi',label=name,position=dict(x=x,y=64,z=z),icon='api/bm-editor/'+icon)
        sets['1']={'label':'SPAWN','markers':{'local':poi('Brunnen',-65,25,'poi-icon/ff5500.svg')}}
        sets['2']={'label':'Bases','markers':{'base':dict(type='shape',label='Testgebiet',shape=[point(-110,-80),point(-30,-80),point(-30,-45),point(-70,-45),point(-70,-10),point(-110,-10)],lineColor=dict(r=255,g=160,b=50,a=1),fillColor=dict(r=255,g=160,b=50,a=0.6),lineWidth=3)}}
        sets['3']={'label':'Train','markers':{'train-track-u1':dict(type='line',label='U1',line=[point(-150,0),point(-70,40),point(0,40),point(90,-45),point(150,-45)],lineColor=dict(r=0,g=165,b=250,a=1),lineWidth=4),'north':poi('Nord',90,-45,'station-icon/00a5fa-ff5500.svg'),'central':poi('Mitte',0,40,'station-icon/00a5fa.svg')}}
        if (root/'posted.json').exists():
            data=json.loads((root/'posted.json').read_text())
            sets[data['setId']]['markers']['posted']=data['marker']
    return json.dumps(sets).encode()
class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        path=self.path.split('?')[0]
        body=None
        kind='application/json'
        if path=='/api/bm-editor/status' and (root/'plugin-on').exists():
            body=json.dumps(dict(ok=True,version='1.3.0',defaultMap='world',maps=[dict(id='world',name='Overworld')],defaultSets=dict(poi=dict(id='1',label='SPAWN'),shape=dict(id='2',label='Bases'),train=dict(id='3',label='Train')),integration=dict(maxRegionArea=12000000,capabilities=['public-train']))).encode()
        elif path=='/api/bm-editor/public/train' and (root/'plugin-on').exists():
            body=json.dumps(dict(ok=True,lines=[dict(id='u1',name='U1',color='#00a5fa',loop=False,stationCount=2)])).encode()
        elif path=='/settings.json': body=json.dumps({'maps':['world']}).encode()
        elif path=='/maps/world/settings.json': body=json.dumps({'name':'Local test','lowres':{'tileSize':[500,500],'lodFactor':5,'lodCount':3},'startPos':[0,0]}).encode()
        elif path=='/maps/world/live/markers.json': body=markers(int((root/'marker-count.txt').read_text()))
        elif path=='/maps/world/live/players.json': body=b'{"players":[{"name":"Alex","uuid":"7dd752a4-aadf-44d0-9c14-8ace16fd2e28","position":{"x":200,"y":64,"z":-80}}]}'
        elif path.startswith('/maps/world/tiles/') and path.endswith('.png'):
            l,coord=path[18:-4].split('/',1)
            x,z=coord.replace('/','').split('z')
            l,x,z=int(l),int(x[1:]),int(z)
            if 1<=l<=3 and max(abs(x),abs(z))<=(7 if l==1 else 2):
                body=load(l,x,z)
                kind='image/png'
        self.send_response(200 if body else 404)
        self.send_header('Content-Type',kind)
        self.send_header('Content-Length',str(len(body or b'')))
        self.end_headers()
        if body: self.wfile.write(body)
    def do_POST(self):
        data=json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        status=403
        resp={'ok':False,'message':'Local fixture only'}
        if (root/'plugin-on').exists():
            if self.path=='/api/bm-editor/login':
                status=200
                resp=dict(ok=True,session='local-test-session',username='BetaTester',defaultColor='#ff5500',role='player')
            elif self.path=='/api/bm-editor/upsert' and self.headers.get('Authorization')=='Bearer local-test-session':
                if data.get('mapId')=='world' and data.get('setId') in ('1','2','3') and data.get('marker',{}).get('label'):
                    (root/'posted.json').write_text(json.dumps(data))
                    status=200
                    resp=dict(ok=True,markerId='posted')
        body=json.dumps(resp).encode()
        self.send_response(status)
        self.send_header('Content-Type','application/json')
        self.send_header('Content-Length',str(len(body)))
        self.end_headers()
        self.wfile.write(body)
    def log_message(self, fmt,*args):
        print(time.strftime('%H:%M:%S'),fmt%args,flush=True)
if __name__=='__main__':
    if 'make' in sys.argv:
        for lod in (1,2,3):
            for x in range(4):
                for z in range(4):
                    (root/('tile-%d-%d-%d.png'%(lod,x,z))).write_bytes(tile(lod,x,z))
    else:
        ThreadingHTTPServer(('127.0.0.1',18191),Handler).serve_forever()
