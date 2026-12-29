import os, subprocess
from concurrent.futures import ThreadPoolExecutor
LOCAL = os.path.expanduser('~/workspace/maven-local')
REPOS = ['https://dl.google.com/dl/android/maven2',
         'https://repo.maven.apache.org/maven2',
         'https://plugins.gradle.org/m2']
def fetch(path):
    dest = os.path.join(LOCAL, path)
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        return True
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    for repo in REPOS:
        r = subprocess.run(['curl','-sfL','--max-time','30','-o',dest,f'{repo}/{path}'],
                           capture_output=True)
        if r.returncode == 0 and os.path.exists(dest) and os.path.getsize(dest) > 0:
            return True
    if os.path.exists(dest): os.remove(dest)
    return False
def fetch_many(paths):
    with ThreadPoolExecutor(max_workers=16) as ex:
        return list(ex.map(fetch, paths))
