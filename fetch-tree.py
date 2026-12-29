# 从已有 POM 出发，解析依赖传递闭包，批量 curl 到本地仓库
import os, re, sys, xml.etree.ElementTree as ET
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from fetch_deps import fetch, fetch_many, LOCAL

NS = {'m': 'http://maven.apache.org/POM/4.0.0'}
seen = set()
queue = []
# 种子：本地已有全部 pom
for root, _, files in os.walk(LOCAL):
    for f in files:
        if f.endswith('.pom'):
            queue.append(os.path.join(root, f))

def gav_from_path(p):
    parts = os.path.relpath(p, LOCAL).split(os.sep)
    return '.'.join(parts[:-3]), parts[-3], parts[-2]

count = 0
while queue:
    pom = queue.pop()
    try:
        tree = ET.parse(pom)
    except Exception:
        continue
    root = tree.getroot()
    props = {}
    pe = root.find('m:properties', NS)
    if pe is not None:
        for c in pe:
            props[c.tag.split('}')[1]] = c.text or ''
    # parent pom
    parent = root.find('m:parent', NS)
    deps = []
    if parent is not None:
        g = parent.findtext('m:groupId', '', NS); a = parent.findtext('m:artifactId', '', NS)
        v = parent.findtext('m:version', '', NS)
        if g and a and v: deps.append((g, a, v, 'pom'))
    for d in root.findall('.//m:dependencies/m:dependency', NS):
        g = d.findtext('m:groupId', '', NS); a = d.findtext('m:artifactId', '', NS)
        v = d.findtext('m:version', '', NS); t = d.findtext('m:type', 'jar', NS)
        scope = d.findtext('m:scope', 'compile', NS)
        if scope in ('test', 'provided'): continue
        if v.startswith('${'):
            v = props.get(v[2:-1], '')
        if g.startswith('${'):
            g = props.get(g[2:-1], '')
        if a.startswith('${'):
            a = props.get(a[2:-1], '')
        if g and a and v and '[' not in v:
            deps.append((g, a, v, t))
    todo = []
    for g, a, v, t in deps:
        key = (g, a, v)
        if key in seen: continue
        seen.add(key)
        base = f"{g.replace('.','/')}/{a}/{v}/{a}-{v}"
        todo.append(base)
    if todo:
        paths = []
        for base in todo:
            paths += [base+'.pom', base+'.module', base+'.jar', base+'.aar']
        fetch_many(paths)
        for base in todo:
            if os.path.exists(os.path.join(LOCAL, base+'.pom')):
                queue.append(os.path.join(LOCAL, base+'.pom'))
                count += 1
        print('poms:', count, 'queue:', len(queue), flush=True)
print('done, total poms:', count)
