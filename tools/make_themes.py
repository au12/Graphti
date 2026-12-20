#!/usr/bin/env python3
"""Writes Graphti's built-in themes to app/src/main/assets/themes/.

A theme is plain JSON (docs/themes.md). The built-ins are generated here so the
three layouts share one table of key functions and one set of colours.
Run from the repo root:  python3 tools/make_themes.py
"""
import json, pathlib

OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/themes"
W, H = 390.0, 844.0

# key id: (label, 2nd function, alpha function, style)
K = {
 'y=':('y=','stat plot','F1','graph'), 'window':('window','tblset','F2','graph'), 'zoom':('zoom','format','F3','graph'),
 'trace':('trace','calc','F4','graph'), 'graph':('graph','table','F5','graph'),
 '2nd':('2nd','','','second'), 'alpha':('alpha','A-lock','','alpha'), 'mode':('mode','quit','','fn'), 'del':('del','ins','','fn'),
 'xt':('X,T,θ,n','link','','fn'), 'stat':('stat','list','','fn'), 'math':('math','test','A','fn'), 'apps':('apps','angle','B','fn'),
 'prgm':('prgm','draw','C','fn'), 'vars':('vars','distr','','fn'), 'clear':('clear','','','fn'),
 'inv':('x⁻¹','matrix','D','fn'), 'sin':('sin','sin⁻¹','E','fn'), 'cos':('cos','cos⁻¹','F','fn'), 'tan':('tan','tan⁻¹','G','fn'),
 'pow':('^','π','H','fn'), 'sq':('x²','√','I','fn'), 'comma':(',','EE','J','fn'), 'lparen':('(','{','K','fn'), 'rparen':(')','}','L','fn'),
 'div':('÷','e','M','op'), 'log':('log','10ˣ','N','fn'), '7':('7','u','O','num'), '8':('8','v','P','num'), '9':('9','w','Q','num'),
 'mul':('×','[','R','op'), 'ln':('ln','eˣ','S','fn'), '4':('4','L4','T','num'), '5':('5','L5','U','num'), '6':('6','L6','V','num'),
 'sub':('−',']','W','op'), 'sto':('sto→','rcl','X','fn'), '1':('1','L1','Y','num'), '2':('2','L2','Z','num'), '3':('3','L3','θ','num'),
 'add':('+','mem','"','op'), 'on':('on','off','','fn'), '0':('0','catalog','␣','num'), 'dot':('.','i',':','num'),
 'neg':('(−)','ans','?','num'), 'enter':('enter','entry','solve','enter'),
 'up':('','','','arrow'), 'down':('','','','arrow'), 'left':('','','','arrow'), 'right':('','','','arrow'),
}
assert len(K) == 50

def styles(inside):
    big = 26 if inside else 21
    return {
     'fn':     {'top':'#474D58','bottom':'#373C45','text':'#EEF0F3','edge':'#15171A','radius':9,'textSize':19 if inside else 17},
     'num':    {'top':'#E6E3D8','bottom':'#CDCABE','text':'#1B1D21','edge':'#77746B','radius':9,'textSize':big,'light':True},
     'op':     {'top':'#40516F','bottom':'#33425C','text':'#EEF0F3','edge':'#15171A','radius':9,'textSize':big},
     'second': {'top':'#E6AD48','bottom':'#C88A2A','text':'#1B1D21','edge':'#7D5516','radius':9,'textSize':19 if inside else 17,'light':True},
     'enter':  {'top':'#E6AD48','bottom':'#C88A2A','text':'#1B1D21','edge':'#7D5516','radius':9,'textSize':19 if inside else 17,'light':True},
     'alpha':  {'top':'#6CC3BB','bottom':'#4A9F98','text':'#12201F','edge':'#24534F','radius':9,'textSize':19 if inside else 17,'light':True},
     'graph':  {'top':'#CDD0D6','bottom':'#AEB2BA','text':'#1B1D21','edge':'#5D6068','radius':15,'textSize':16,'light':True},
     'arrow':  {'top':'#00000000','bottom':'#00000000','text':'#EEF0F3','edge':'#00000000','radius':14,'textSize':20},
     'plate':  {'top':'#474D58','bottom':'#373C45','text':'#EEF0F3','edge':'#15171A','radius':24,'textSize':0},
    }

def base(id_, name, inside):
    return {
     'format': 1, 'id': id_, 'name': name, 'author': 'Graphti',
     'width': W, 'height': H,
     'body': {'top':'#2D3138','bottom':'#25282E','stipple':True},
     'lcd': {'x':10,'y':10,'w':370,'h':252,'bezel':'#121417','bezelRadius':12,'glass':'#B7C2A8','pixel':'#1F251B','inset':8},
     'legend': {'second':'#E9B55A','alpha':'#7FD0C8','size':12,'secondOnLight':'#6B4400','alphaOnLight':'#0A4A45'},
     'styles': styles(inside), 'plates': [], 'keys': [],
    }

def key(t, k, x, y, w, h, legend, cap=0, **extra):
    lab, sec, alp, style = K[k]
    d = {'key':k,'x':round(x,2),'y':round(y,2),'w':round(w,2),'h':round(h,2),'style':style,'label':lab,'second':sec,'alpha':alp,'legend':legend}
    if cap: d['capHeight'] = cap
    d.update(extra)
    t['keys'].append(d)

def graph_row(t, y, x0, colw, gap):
    for i, k in enumerate(['y=','window','zoom','trace','graph']):
        key(t, k, x0 + i*(colw+gap), y, colw, 46, 'above', 30)

def rocker(t, x, y, w, h, radius):
    t['plates'].append({'x':round(x,2),'y':round(y,2),'w':round(w,2),'h':round(h,2),'radius':radius,'style':'plate'})
    x1, x2, x3 = round(x + w/3, 2), round(x + 2*w/3, 2), round(x + w, 2)
    ym = round(y + h/2, 2)
    key(t, 'left',  x,  y,  x1 - x,  h,          'none')
    key(t, 'right', x2, y,  x3 - x2, h,          'none')
    key(t, 'up',    x1, y,  x2 - x1, ym - y,     'none')
    key(t, 'down',  x1, ym, x2 - x1, y + h - ym, 'none')

def classic_five():
    t = base('classic-five', 'Classic five', inside=False)
    x0, cw, gap = 14.0, 66.0, 8.0
    col = lambda i: x0 + i*(cw+gap)
    graph_row(t, 268, x0, cw, gap)
    for i, k in enumerate(['2nd','alpha','xt']): key(t, k, col(i), 320, cw, 50, 'above', 36)
    for i, k in enumerate(['mode','del','clear']): key(t, k, col(i), 376, cw, 50, 'above', 36)
    rocker(t, col(3), 332, 2*cw+gap, 94, 22)
    rows = [['stat','math','apps','prgm','vars'], ['sin','cos','tan','pow','sq'], ['log','ln','inv','lparen','rparen'],
            ['7','8','9','div','sto'], ['4','5','6','mul','comma'], ['1','2','3','sub','neg'], ['on','0','dot','add','enter']]
    for r, row in enumerate(rows):
        for i, k in enumerate(row): key(t, k, col(i), 434 + r*58, cw, 54, 'above', 36)
    return t

def menu_row():
    t = base('menu-row', 'Menu row', inside=True)
    x0, gap = 10.0, 6.0
    cw = (370 - 5*gap)/6; rh = 59.0
    col = lambda i: x0 + i*(cw+gap); row = lambda r: 322 + r*(rh+gap)
    graph_row(t, 268, x0, (370 - 4*gap)/5, gap)
    for i, k in enumerate(['2nd','alpha','xt']): key(t, k, col(i), row(0), cw, rh, 'inside')
    for i, k in enumerate(['on','del','clear']): key(t, k, col(i), row(1), cw, rh, 'inside')
    rocker(t, col(3), row(0), 3*cw+2*gap, 2*rh+gap, 26)
    rows = [['mode','stat','math','apps','prgm','vars'], ['sin','cos','tan','pow','sq','inv'],
            ['log','7','8','9','div','lparen'], ['ln','4','5','6','mul','rparen'],
            ['sto','1','2','3','sub','enter'], ['comma','0','dot','neg','add']]
    for r, rw in enumerate(rows):
        for i, k in enumerate(rw):
            h = 2*rh+gap if k == 'enter' else rh
            key(t, k, col(i), row(2+r), cw, h, 'inside')
    return t

def big_pad():
    t = base('big-pad', 'Big pad', inside=True)
    x0, gap = 10.0, 6.0
    cw = (370 - 5*gap)/6; rh = 46.0
    col = lambda i: x0 + i*(cw+gap); row = lambda r: 322 + r*(rh+gap)
    graph_row(t, 268, x0, (370 - 4*gap)/5, gap)
    key(t, '2nd', col(0), row(0), 2*cw+gap, rh, 'inside'); key(t, 'del', col(2), row(0), cw, rh, 'inside', textSize=18)
    key(t, 'alpha', col(0), row(1), 2*cw+gap, rh, 'inside'); key(t, 'clear', col(2), row(1), cw, rh, 'inside', textSize=18)
    rocker(t, col(3), row(0), 3*cw+2*gap, 2*rh+gap, 24)
    for r, rw in enumerate([['mode','stat','math','apps','prgm','vars'], ['sin','cos','tan','pow','sq','inv'], ['log','ln','comma','xt','sto','on']]):
        for i, k in enumerate(rw): key(t, k, col(i), row(2+r), cw, rh, 'inside', textSize=18)
    pw = (370 - 4*gap)/5; ph = 59.0
    pcol = lambda i: x0 + i*(pw+gap); prow = lambda r: 584 + r*(ph+gap)
    for r, rw in enumerate([['7','8','9','div','lparen'], ['4','5','6','mul','rparen'], ['1','2','3','sub','enter'], ['0','dot','neg','add']]):
        for i, k in enumerate(rw):
            h = 2*ph+gap if k == 'enter' else ph
            extra = {'textSize': 30} if K[k][3] in ('num', 'op') else {}
            key(t, k, pcol(i), prow(r), pw, h, 'inside', **extra)
    return t

OUT.mkdir(parents=True, exist_ok=True)
for t in (classic_five(), menu_row(), big_pad()):
    assert sorted(k['key'] for k in t['keys']) == sorted(K), t['id']
    for k in t['keys']: assert k['x'] >= 0 and k['y'] >= 0 and k['x']+k['w'] <= W+.01 and k['y']+k['h'] <= H+.01, (t['id'], k)
    (OUT / f"{t['id']}.json").write_text(json.dumps(t, ensure_ascii=False, indent=1) + "\n")
    print(t['id'], len(t['keys']), 'keys')
