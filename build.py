#!/usr/bin/env python3
"""Build a local, signed APK. No source APKs, key files or passwords are distributed."""
import live_search
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from zipfile import ZipFile
from integrate import apply, inspect, require, write, BASE

HERE = Path(__file__).resolve().parent


def run(*argv, capture=False):
    result = subprocess.run([str(x) for x in argv], check=True, stdout=subprocess.PIPE if capture else None)
    if capture:
        return result.stdout.decode('utf-8',errors='replace')


def build(args, tmp):
    apk = args.apk.resolve(strict=True)
    jar = args.apktool.resolve(strict=True)
    root = tmp/'decoded'
    framework = tmp/'framework'
    run('java','-jar',jar,'d','-p',framework,apk,'-o',root)
    info = inspect(root)
    live_search.install(root, check=args.check)
    if args.check:
        return
    out = args.out.resolve()
    require(not out.exists() and out.suffix.lower()=='.apk','Choose a new output APK path')
    key = args.ks.resolve(strict=True)
    sdk = Path(os.environ.get('ANDROID_HOME',os.environ.get('ANDROID_SDK_ROOT','')))
    tools = args.tools or sdk/'build-tools'/'35.0.0'
    android = args.android or sdk/'platforms'/'android-35'/'android.jar'
    require(android.is_file() and tools.is_dir(),'Set ANDROID_HOME or provide --android and --tools')
    def tool(name):
        if os.name=='nt':
            name += '.bat' if name in ('d8','apksigner') else '.exe'
        return (tools/name).resolve(strict=True)
    host = apply(root,info,args)
    write(tmp/'Host.java',host)
    classes = tmp/'classes'
    classes.mkdir()
    dex = tmp/'dex'
    dex.mkdir()
    compiler = ['java','-jar',args.ecj,'-8'] if args.ecj else ['javac','-source','8','-target','8']
    run(*compiler,'-encoding','UTF-8','-proc:none','-classpath',android,'-d',classes,HERE/'Windows.java',tmp/'Host.java')
    run(tool('d8'),'--min-api','21','--lib',android,'--output',dex,*sorted(classes.rglob('*.class')))
    base = tmp/'base.apk'
    run('java','-jar',jar,'b','-p',framework,root,'-o',base)
    with ZipFile(base,'a') as archive:
        number = info['last']+2
        require(f'classes{number-1}.dex' in archive.namelist(),'Missing activity wrappers')
        filename = f'classes{number}.dex'
        require(filename not in archive.namelist(),'Unexpected DEX collision')
        archive.write(dex/'classes.dex',filename)
    aligned = tmp/'aligned.apk'
    signed = tmp/'signed.apk'
    run(tool('zipalign'),'-P','16','-f','4',base,aligned)
    params = []
    if args.alias:
        params += ['--ks-key-alias',args.alias]
    for flag,env in [('--ks-pass','SHELF_STORE_PASSWORD'),('--key-pass','SHELF_KEY_PASSWORD')]:
        if os.environ.get(env):
            params += [flag,'env:'+env]
    run(tool('apksigner'),'sign','--ks',key,*params,'--out',signed,aligned)
    run(tool('apksigner'),'verify','--print-certs',signed)
    run(tool('zipalign'),'-c','-P','16','4',signed)
    badging = run(tool('aapt'),'dump','badging',signed,capture=True)
    package = BASE+('.shelf' if args.side_by_side else '')
    require(f"package: name='{package}'" in badging,'Package validation failed')
    require('תמני אסלי' in badging.splitlines()[0] and
            any(line.startswith('application-label:') and 'תמני אסלי' in line for line in badging.splitlines()),
            'Credit validation failed')
    print(badging.splitlines()[0])
    with signed.open('rb') as src, out.open('xb') as dst:
        shutil.copyfileobj(src,dst)
    print(out,hashlib.sha256(out.read_bytes()).hexdigest())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk',type=Path)
    parser.add_argument('--check', action='store_true', help='Decode and inspect only')
    parser.add_argument('--apktool',type=Path,default=HERE/'apktool.jar')
    parser.add_argument('--tools',type=Path,help='Android build-tools 35 directory')
    parser.add_argument('--android',type=Path,help='Path to android.jar')
    parser.add_argument('--ecj',type=Path,help='Optional Eclipse compiler jar instead of javac')
    parser.add_argument('--ks',type=Path,help='Your own keystore')
    parser.add_argument('--alias')
    parser.add_argument('--side-by-side',action='store_true',help='Use the separate .shelf app ID')
    parser.add_argument('--icon',action='store_true',help='Add launcher badge 12')
    parser.add_argument('--version-code',type=int)
    parser.add_argument('--out',type=Path,default=Path('FileManager-Shelf.apk'))
    args=parser.parse_args()
    if not args.check and not args.ks:
        parser.error('Provide --ks or use --check')
    with tempfile.TemporaryDirectory(prefix='shelf-') as tmp:
        build(args,Path(tmp))


if __name__=='__main__':
    try:
        main()
    except (ValueError, OSError, subprocess.CalledProcessError) as exc:
        sys.exit('Build stopped: '+str(exc))
