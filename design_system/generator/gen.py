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
root.append(f"--data-rain-sky-bars:{d['data']['rain']['dark']}")
root.append(f"--widget-rain-on-sky:{d['widget']['rainOnSky']}")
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
cols+='<h3>Drawings: sun strip, visibility view and moon only</h3><div class="sws">'+''.join(swatch(f'--drawing-{kb(k)}',k,v) for k,v in d['drawings'].items())+''.join(swatch(f'--drawing-{kb(k)}-{m}',f'{k} {m}',v[m]) for k,v in d['moon'].items() for m in v)+'</div>'
gl=d['widget']['glance']
cols+='<h3>Huecast Glance signals</h3><div class="g3 gl">'+''.join(f'<div style="background:{t[0]};color:{t[1]}"><b>{s.capitalize()}, {m}</b><span style="color:{t[2]}">Supporting text</span><small style="color:{t[2]}">{" ".join(t)}</small></div>' for s,x in gl.items() for m,t in x.items())+'</div>'
w=d['widget']
sk=w['daySky']
cols+='<h3>Widget daytime skies</h3><div class="g3 gl">'+''.join(f'<div style="background:linear-gradient(135deg,{a},{b});color:{w["ink"]["sky"]}"><b>{k}</b><small>{a} {b}</small></div>' for k,(a,b) in sk.items())+'</div>'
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
js='const T='+json.dumps(dict(chart=d['chart'],sky=d['widget']['daySky']))+';\n'+open('widget.js').read()+open('page.js').read()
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
parts.append(obj('Level',[f'val {k} = {kc(v)}' for k,v in d['levels'].items()]))
parts.append(obj('Drawing',[f'val {k} = {kc(v)}' for k,v in d['drawings'].items()]))
parts.append(obj('Ramp',[f"val {k} = listOf({', '.join(map(kc,v))})" for k,v in d['ramps'].items()]))
def tone(t): return f"GlanceTone({', '.join(map(ki,t))})"
w_=[f'val {k}{m.capitalize()} = {ki(c)}' for k in('background','ink','inkSecondary') for m,c in wd[k].items()]
w_+=[f"val rainOnSky = {ki(wd['rainOnSky'])}",f"const val paddingHorizontal = {wd['padding']['horizontal']}",f"const val paddingVertical = {wd['padding']['vertical']}"]
w_+=[f"val {k}Sizes = listOf({', '.join(map(str,wd['type'][k]))})" for k in('temperature','headline')]
w_+=[f"const val {k}Size = {wd['type'][k]}" for k in('value','metric','small','axis')]
w_+=[f"val weatherIcons = listOf({', '.join(map(str,wd['weatherIcon']))})"]
w_+=['val daySky = mapOf(']+[f'    "{k}" to ({ki(a)} to {ki(b)}),' for k,(a,b) in wd['daySky'].items()]+[')']
w_+=['val glance = mapOf(']+[f'    "{k}" to ({tone(v["light"])} to {tone(v["dark"])}),' for k,v in wd['glance'].items()]+[')']
parts.append(obj('Widget',w_))
parts.append(obj('Space',[f'val {k} = {dp(v)}' for k,v in d['spacing'].items()]))
parts.append(obj('Radius',[f'val {k} = {dp(v)}' for k,v in d['radius'].items()]))
parts.append(obj('Size',[f"val hit = {dp(sz['hit'])}",f"val mark = {dp(sz['mark'])}"]+[f'val icon{k.capitalize()} = {dp(v)}' for k,v in sz['icon'].items()]+[f'val weatherIcon{k.capitalize()} = {dp(v)}' for k,v in sz['weatherIcon'].items()]+[f'val switch{k.capitalize()} = {dp(v)}' for k,v in sz['switch'].items()]+[f'val logo{k.capitalize()} = {dp(v)}' for k,v in sz['logo'].items()]))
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

/** Background, text and supporting text of a Huecast Glance signal. */
class GlanceTone(val back: Int, val text: Int, val soft: Int)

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
for s,x in gl.items():
    for m,t in x.items(): chk(f'glance {s} {m}',t[1],t[0],4.5);chk(f'glance soft {s} {m}',t[2],t[0],4.5)
for m in MODES:
    for k in('ink','inkSecondary'): chk(f'widget {k} {m}',w[k][m],w['background'][m],4.5)
for k,(a,b) in sk.items():
    for x in(a,b): chk('sky '+k,w['ink']['sky'],x,4.5);chk('rain icon on '+k,w['rainOnSky'],x,3)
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
