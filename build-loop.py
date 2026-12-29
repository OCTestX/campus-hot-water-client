import os, re, subprocess, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from fetch_deps import fetch

env = dict(os.environ, JAVA_HOME=os.path.expanduser('~/workspace/jdk'),
           ANDROID_HOME=os.path.expanduser('~/workspace/android-sdk'),
           GRADLE_OPTS='-Djava.net.preferIPv4Stack=true')
for round in range(300):
    r = subprocess.run([os.path.expanduser('~/workspace/gradle-8.7/bin/gradle'),
                        'assembleDebug', '--console=plain', '--offline',
                        '-Dorg.gradle.workers.max=1'],
                       capture_output=True, text=True, env=env,
                       cwd=os.path.dirname(os.path.abspath(__file__)))
    out = r.stdout + r.stderr
    if r.returncode == 0:
        print('BUILD SUCCESS'); break
    # 找缺失的 artifact: group:artifact:version
    missing = set(re.findall(r'No cached version of ([^ ]+) available', out))
    missing |= set(re.findall(r'Could not (?:find|resolve) ([^ \n]+)', out))
    for pid, ver in re.findall(r"Plugin \[id: '([^']+)', version: '([^']+)'", out):
        missing.add(f'{pid}:{pid}.gradle.plugin:{ver}')
    missing |= set(re.findall(r'Could not resolve ([a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+:[a-zA-Z0-9_.+-]+)', out))
    # 带 classifier: Could not find xxx.jar (g:a:v)
    for fname, gav in re.findall(r'Could not find ([^ ]+) \(([^)]+)\)', out):
        missing.add(gav + '|' + fname)
    fetched = 0
    for m in missing:
        m = m.strip().rstrip('.')
        fname = None
        if '|' in m:
            m, fname = m.split('|', 1)
        parts = m.split(':')
        if len(parts) < 3: continue
        g, a, v = parts[0], parts[1], parts[2]
        base = f"{g.replace('.','/')}/{a}/{v}/{a}-{v}"
        for ext in ['.pom', '.module', '.jar', '.aar']:
            if fetch(base + ext): fetched += 1
        if fname and fetch(f"{g.replace('.','/')}/{a}/{v}/{fname}"): fetched += 1
    print(f'round {round}: missing={len(missing)} fetched={fetched}')
    if fetched == 0:
        print(out[-3000:]); break
