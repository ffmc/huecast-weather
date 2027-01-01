import yaml,re,os,sys
os.chdir(os.path.dirname(os.path.abspath(__file__)))
R='../'
src=open(R+'design.md').read()
d=yaml.safe_load(src.split('---\n')[1])
kb=lambda s:re.sub(r'([A-Z])',lambda m:'-'+m[1].lower(),s)
MODES=['light','dark']
def modevars(m):
    o=[f'--color-{kb(k)}:{v[m]}' for k,v in d['colors'].items()]+[f'--data-{kb(k)}:{v[m]}' for k,v in d['data'].items()]
    return ';'.join(o)
root=[f'--level-{kb(k)}:{v}' for k,v in d['levels'].items()]
root+=[f'--drawing-{kb(k)}:{v}' for k,v in d['drawings'].items()]
root+=[f'--drawing-{kb(k)}-{m}:{v[m]}' for k,v in d['moon'].items() for m in v]
for k,v in d['ramps'].items(): root+=[f'--ramp-{k}-{i+1}:{c}' for i,c in enumerate(v)]
for k in('ink','inkSecondary','background'):
    for s,c in d['widget'][k].items(): root.append(f'--widget-{kb(k)}-{kb(s)}:{c}')
root.append(f"--data-rain-dark:{d['data']['rain']['dark']}")
for k,v in d['typography']['scale'].items():
    n=kb(k); root+=[f"--type-{n}:{v['weight']} {v['size']}px/{v['lineHeight']}px Huecast Inter,Inter,sans-serif".replace('Huecast Inter','"Huecast Inter"'),f"--type-{n}-tracking:{v['letterSpacing']}em"]
root+=[f'--space-{k}:{v}px' for k,v in d['spacing'].items()]+[f'--radius-{k}:{v}px' for k,v in d['radius'].items()]
sz=d['size'];root+=[f"--size-hit:{sz['hit']}px",f"--size-mark:{sz['mark']}px"]+[f"--size-icon-{k}:{v}px" for k,v in sz['icon'].items()]+[f"--switch-{k}:{v}px" for k,v in sz['switch'].items()]
root+=[f"--motion-{k}:{v['ms']}ms {v['easing']}" for k,v in d['motion'].items()]
import json
def swatch(var,name,vals): 
    return f'<div class="sw-c"><i style="background:var({var})"></i><b>{name}</b><span>{vals}</span></div>'
def sect(id,t,b,intro=''): return f'<section id="{id}"><h2>{t}</h2>{f"<p class=intro>{intro}</p>" if intro else ""}{b}</section>'
def tri(v): return ''.join(f'<em data-m="{m}">{v[m]}</em>' for m in MODES)
cols='<h3>Interface</h3><div class="sws">'+''.join(swatch(f'--color-{kb(k)}',k,tri(v)) for k,v in d['colors'].items())+'</div>'
cols+='<h3>Text on its surfaces</h3><div class="g3">'+''.join(f'<div class="ts" style="background:var(--color-{kb(b)})"><p style="color:var(--color-text-primary)">Rain from 14:00 on {b}</p><p style="color:var(--color-text-secondary)">Supporting text on {b}</p></div>' for b in('background','surface','surfaceRaised'))+'</div>'
cols+='<h3>Data: one colour per measure</h3><div class="sws">'+''.join(swatch(f'--data-{k}',k,tri(v)) for k,v in d['data'].items())+'</div>'
cols+='<h3>Levels: good to extreme</h3><div class="sws">'+''.join(swatch(f'--level-{kb(k)}',k,v) for k,v in d['levels'].items())+'</div>'
cols+='<h3>Ramps: meters only</h3>'+''.join(f'<div class="ramp"><b>{k}</b>'+''.join(f'<i style="background:var(--ramp-{k}-{i+1})"><span>{c}</span></i>' for i,c in enumerate(v))+'</div>' for k,v in d['ramps'].items())
def bar(name,items): return f'<div class="ramp"><b>{name}</b>'+''.join(f'<i style="background:{c}"><span>{t}</span></i>' for t,c in items)+'</div>'
cols+='<h3>Rain and wind steps</h3>'+''.join(bar(k,[(f'{n} {x}',d['ramps'][k][i]) for i,(n,x) in enumerate(v.items())]) for k,v in d['steps'].items() if k in d['ramps'])
cols+='<h3>Levels, colour-blind friendly</h3>'+bar('colorBlind',list(d['levelsColorBlind'].items()))
cols+='<h3>Temperature</h3>'+''.join(bar(k,[(f'{t}°',c) for t,c in v]) for k,v in d['temperature'].items())
cols+='<h3>Sky blocks</h3>'+''.join(bar(m,[(k,d['board'][k][m]) for k in('night','cloud','overcast','storm','snow')]) for m in MODES)
cols+='<h3>Drawings: sun strip, visibility view and moon only</h3><div class="sws">'+''.join(swatch(f'--drawing-{kb(k)}',k,v) for k,v in d['drawings'].items())+''.join(swatch(f'--drawing-{kb(k)}-{m}',f'{k} {m}',v[m]) for k,v in d['moon'].items() for m in v)+'</div>'
w=d['widget']
cols+='<h3>Plain widgets</h3><div class="g3 gl">'+''.join(f'<div style="background:{w["background"][m]};color:{w["ink"][m]}"><b>{m}: ink {w["ink"][m]}</b><span style="color:{w["inkSecondary"][m]}">inkSecondary {w["inkSecondary"][m]}</span></div>' for m in MODES)+'</div>'
samp=dict(hero='13°',display='22 km/h',value='82%',titleLg='16°',title='Settings',heading='Overcast until 14:00',bodyLg='Search for a city',body='Official warnings for your location',label='Metric',small='European centre, global, 10 days',smallStrong='Today',section='NEXT 24 HOURS',axis='Moderate')
typ=''.join(f'<div class="ty"><div><b>{k}</b><span>{v["size"]}/{v["lineHeight"]} · {v["weight"]} · {v["letterSpacing"]}em</span></div><p style="font:var(--type-{kb(k)});letter-spacing:var(--type-{kb(k)}-tracking)">{samp[k]}</p></div>' for k,v in d['typography']['scale'].items())
spc=''.join(f'<div class="sp"><b>{k}</b><span>{v}</span><i style="width:var(--space-{k})"></i></div>' for k,v in d['spacing'].items())
rad='<div class="g3">'+''.join(f'<div class="rd" style="border-radius:var(--radius-{k})"><b>{k}</b> {v if v<900 else "pill"}</div>' for k,v in d['radius'].items())+'</div>'
elev='<div class="g3"><div class="card"><b class="lb">flat</b><p class="sm">'+d['elevation']['flat']+'</p></div><div class="card" style="box-shadow:0 8px 20px #0006"><b class="lb">lifted</b><p class="sm">'+d['elevation']['lifted']+'</p></div></div>'
mot='<table><tr><th>Token</th><th>Time</th><th>Used for</th></tr>'+''.join(f"<tr><td>{k}</td><td>{v['ms']} ms, {v['easing']}</td><td>{u}</td></tr>" for (k,v),u in zip(d['motion'].items(),['Switches, segments, ticks','Moving between screens, sheets','Sky changing between places']))+'</table>'
cht='<table><tr><th>Token</th><th>Value</th></tr>'+''.join(f'<tr><td>{k}</td><td>{v}</td></tr>' for k,v in d['chart'].items())+'</table>'
body=open('body.html').read()
def lst(a,b): return ''.join(f'<li>{x.replace("`","")}</li>' for x in re.findall(r'^- (.*)',src.split(a)[1].split(b)[0],re.M))
body=body.replace('{{DO}}',lst('**Do**',"**Don't**")).replace('{{DONT}}',lst("**Don't**",'\0'))
for k,v in dict(COLORS=cols,TYPE=typ,SPACE=spc,RADIUS=rad,ELEV=elev,MOTION=mot,CHARTTOK=cht,NAME=d['name'],DESC=d['description']).items(): body=body.replace('{{'+k+'}}',v)
css=open('style.css').read()
js='const T='+json.dumps(dict(chart=d['chart'],bg=d['widget']['background']['dark'],rain=d['data']['rain']['dark']))+';\n'+open('page.js').read()
html=f'''<!DOCTYPE html>
<html lang="en" data-theme="dark"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Huecast Design System</title>
<!-- Generated from design.md. Edit design.md and regenerate this file; do not edit it by hand. -->
<style>
:root{{{';'.join(root)}}}
:root,[data-theme="light"]{{{modevars('light')}}}
[data-theme="dark"]{{{modevars('dark')}}}
{css}</style></head><body>{body}<script>
{js}</script></body></html>'''
assert '{{' not in body
open(R+'design.html','w').write(html)
T=d['typography']['scale']
def kc(h): return f'Color(0xFF{h[1:]})'
def ki(h): return f'0xFF{h[1:]}.toInt()'
def dp(v): return f'{v}.dp'
def obj(name,rows,ind=4):
    p=' '*ind
    return f'{p}object {name} {{\n'+'\n'.join(p+'    '+r for r in rows)+f'\n{p}}}\n'
def fl(v): return f'{v}f'
sz=d['size'];wd=d['widget'];ch=d['chart']
parts=[]
for m in MODES:
    parts.append(obj(m.capitalize(),[f'val {k} = {kc(v[m])}' for k,v in {**d['colors'],**d['data'],**d['moon']}.items()]))
parts.append(obj('Level',[f"val {n} = Levels({', '.join(f'{k} = {kc(v)}' for k,v in d[s].items())})" for n,s in(('standard','levels'),('colorBlind','levelsColorBlind'))]))
parts.append(obj('Drawing',[f'val {k} = {kc(v)}' for k,v in d['drawings'].items()]))
parts.append(obj('Steps',[f"val {k} = listOf({', '.join(f'{chr(34)}{n}{chr(34)} to {float(x)}' for n,x in v.items())})" for k,v in d['steps'].items()]))
for k in d['steps'].keys()&d['ramps'].keys(): assert len(d['steps'][k])==len(d['ramps'][k]),f'{k}: one step per ramp colour'
parts.append(obj('Temperature',[f"val {k} = listOf({', '.join(f'{float(t)} to 0xFF{c[1:]}' for t,c in v)})" for k,v in d['temperature'].items()]))
parts.append(obj('Ramp',[f"val {k} = listOf({', '.join(map(kc,v))})" for k,v in d['ramps'].items()]))
w_=[f'val {k}{m.capitalize()} = {ki(c)}' for k in('background','ink','inkSecondary') for m,c in wd[k].items()]
w_+=[f"const val paddingHorizontal = {wd['padding']['horizontal']}",f"const val paddingVertical = {wd['padding']['vertical']}"]
w_+=[f"val {n}Sizes = listOf({', '.join(map(str,wd['type'][n]))})" for n in ('temperature','glanceTemperature','glanceSentence')]
w_+=[f"const val {k}Size = {wd['type'][k]}" for k in('headline','value','metric','small','axis')]
parts.append(obj('Widget',w_))
board=d['board']
parts.append(obj('Board',[f'val {k}{m.capitalize()} = {ki(c)}' for k in('night','cloud','overcast','storm','quiet','snow','snowEdge') for m,c in board[k].items()]+[f"const val {k} = {fl(board[k])}" for k in('corner','track','word','blockCorner')]+[*[f"const val shade{m.capitalize()} = {fl(x)}" for m,x in board['shade'].items()],*[f"const val {k}{m.capitalize()} = {fl(x)}" for k in('shadeEnd','faint') for m,x in board[k].items()]]))
parts.append(obj('Space',[f'val {k} = {dp(v)}' for k,v in d['spacing'].items()]))
parts.append(obj('Radius',[f'val {k} = {dp(v)}' for k,v in d['radius'].items()]))
parts.append(obj('Size',[f"val hit = {dp(sz['hit'])}",f"val mark = {dp(sz['mark'])}",f"val sign = {dp(sz['sign'])}"]+[f'val icon{k.capitalize()} = {dp(v)}' for k,v in sz['icon'].items()]+[f'val switch{k.capitalize()} = {dp(v)}' for k,v in sz['switch'].items()]+[f'val logo{k.capitalize()} = {dp(v)}' for k,v in sz['logo'].items()]))
parts.append(obj('Motion',[f"const val {k} = {v['ms']}" for k,v in d['motion'].items()]))
parts.append(obj('Chart',[f"const val dashOn = {fl(ch['dash'][0])}",f"const val dashOff = {fl(ch['dash'][1])}"]+[f'const val {k} = {fl(v)}' for k,v in ch.items() if k!='dash']))
styles='\n'.join(f"    val {k} = style({v['size']}, {v['lineHeight']}, {v['weight']}, {v['letterSpacing']:.2f})" for k,v in T.items())
kt=f"""// Generated from design_system/design.md by design_system/generator/gen.py. Do not edit by hand.
package app.huecast.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** One colour for each level, from good to extreme. */
class Levels(val good: Color, val fair: Color, val moderate: Color, val high: Color, val veryHigh: Color, val extreme: Color, val unknown: Color)

object Tokens {{
    const val typeCount = {len(T)}

{chr(10).join(parts)}}}

object HuecastType {{
    private fun style(size: Int, line: Int, weight: Int, tracking: Double) = TextStyle(
        fontFamily = Inter, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = tracking.em,
    )

{styles}
}}
"""
open('../../app/src/main/java/app/huecast/ui/theme/Tokens.kt','w').write(kt)
def l(h):
 v=[int(h[i:i+2],16)/255 for i in(1,3,5)];v=[x/12.92 if x<=.04045 else((x+.055)/1.055)**2.4 for x in v];return .2126*v[0]+.7152*v[1]+.0722*v[2]
def c(a,b):
 x,y=sorted((l(a),l(b)),reverse=True);return (x+.05)/(y+.05)
C=d['colors'];bad=0
def chk(n,a,b,mn):
    global bad
    r=c(a,b)
    if r<mn: bad+=1;print('FAIL',n,round(r,2),'<',mn)
for m in MODES:
    for t in('textPrimary','textSecondary'):
        for b in('background','surface','surfaceRaised'): chk(f'{m} {t} on {b}',C[t][m],C[b][m],4.5)
    chk(f'{m} seg',C['textPrimary'][m],C['segment'][m],4.5); chk(f'{m} onSun',C['onSun'][m],C['sun'][m],4.5); chk(f'{m} onDanger',C['onDanger'][m],C['danger'][m],4.5)
    chk(f'{m} button',C['surface'][m],C['textPrimary'][m],4.5)
    for k,v in d['data'].items(): chk(f'{m} data {k}',v[m],C['surface'][m],4.5)
for m in MODES:
    for k in('ink','inkSecondary'): chk(f'widget {k} {m}',w[k][m],w['background'][m],4.5)
print('contrast failures',bad)
def refs(o):
    if isinstance(o,dict):
        for v in o.values(): yield from refs(v)
    elif isinstance(o,str): yield from re.findall(r'\{([^}]+)\}',o)
for r in refs(d['components']):
    p=d if r.split('.')[0]!='typography' else {'typography':d['typography']['scale']}
    for k in r.split('.'): p=p[k]
print('all references resolve; headings unique:',len(h:=re.findall(r'^## .*',src,re.M))==len(set(h)))
sys.exit(1 if bad else 0)
