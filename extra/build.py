from sync_sources import signatures, handler, protocols
from runtime_sources import runtime_sources, adapt, split_document_test
from platform_sources import platform_sources
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory
from dependencies import prepare
from zipfile import ZipFile
from shutil import copyfile

here = Path(__file__).resolve().parent
root = here.parent
prepare(here / "build/deps")
work = TemporaryDirectory(prefix="mui-extra-")
out = Path(work.name)
source = root / "src/main/java/com/cleanroommc/modularui/api/navigation/NavigationGeometry.java"
package = "package com.cleanroommc.modularui.api.navigation;"
text = source.read_text(encoding="utf8")
if text.count(package) != 1:
    raise ValueError("UF navigation package changed; review relocation")
shared = out / source.name
shared.write_text(text.replace(package, "package cc.sirrus.muiextra;"), encoding="utf8")
markup = [here / 'Wire.java', here / 'ConfigDraft.java', here / 'PanelXml.java']
import os
uf = root / 'src/main/java/com/cleanroommc/modularui'
config = root / 'src/main/java/cc/sirrus/modernconfig'
internal = root / 'build/modernconfig/modernconfig-deps.jar'
if not internal.exists():
    run([str(root / ('gradlew.bat' if os.name == 'nt' else 'gradlew')), 'relocateModernConfigDeps'], cwd=root, check=True)
for folder in ['api', 'core', 'schema']:
    markup.extend((config / folder).glob('*.java'))
markup.append(config / 'ui/widget/VirtualWindow.java')
for src in [*[uf / 'style' / ('Mui'+n+'.java') for n in ['Cascade','ComputedStyle','CssStylesheetParser','MediaEnvironment','MediaQuery','Selector','StyleRule']], *[uf / 'api/navigation' / ('Navigation'+n+'.java') for n in ['Action','ActionResult','Axis','Role','Info']]]:
    lines = src.read_text(encoding='utf8').splitlines()
    lines[0] = 'package cc.sirrus.muiextra;'
    generated = out / src.name
    body = '\n'.join(line for line in lines if not line.startswith(('import com.cleanroommc.modularui.', 'import org.jetbrains.annotations.')))
    generated.write_text(body.replace('@Nullable','').replace('@UnmodifiableView',''), encoding='utf8')
    markup.append(generated)
for target, release in [("1.7.10", "8"), ("1.20.1", "17")]:
    runtime = os.environ.get('MUI_JAVA' + release, 'java')
    run([runtime, '-version'], check=True)
    classes = out / target
    classes.mkdir()
    jar = out / f"mui-extra-core-{target}.jar"
    run(["javac", "--release", release, "-encoding", "UTF-8", "-d", classes, shared, here / "FocusGate.java"], check=True)
    copyfile(root / "LICENSE", classes / "LICENSE")
    run(["jar", "cf", jar, "-C", classes, "."], check=True)
    tests = out / (target + "-tests")
    tests.mkdir()
    run(["javac", "--release", release, "-cp", jar, "-d", tests, here / "GateTest.java"], check=True)
    from os import pathsep
    run([runtime, "-cp", str(jar) + pathsep + str(tests), "GateTest"], check=True)
    print("PASS", jar)
    legacy = release == "8"
    deps = here / "build/deps"
    mui = deps / ("xold.jar" if legacy else "xnew.jar")
    forge = deps / ("xfml.jar" if legacy else "modern.jar")
    prefix = "com.cleanroommc.modularui" if legacy else "brachy.modularui"
    entry = out / "ExtraMod.java"
    copyfile(here / ('legacy.java.in' if legacy else 'modern.java.in'), entry)
    api = signatures(out, release, deps/"netty.jar")
    platform = [] if legacy else [deps / 'dfu.jar', deps / 'bus.jar', deps / 'forge.jar']
    adapter = out / 'ExtraPanels.java'
    adapter.write_text((here / 'ExtraPanels.java.in').read_text().replace('MUI.', prefix + '.').replace('TEXT_API',prefix + '.api.drawable.' + ('IKey' if legacy else 'Text')).replace('PRESS_ARGS', 'mouse' if legacy else 'context, mouse'))
    run(['javac', '-proc:none', '--release', release, '-cp', pathsep.join(map(str,[mui,forge,api,deps/'annotations.jar',classes,internal,deps/'gson.jar',deps/'netty.jar',*platform])), '-d', classes, entry, adapter, handler(uf,out,prefix), *protocols(uf,out,prefix), *markup, *runtime_sources(uf, out, prefix), *platform_sources(uf, config, here, out, prefix)], check=True)
    with ZipFile(internal) as lib:
        for name in lib.namelist():
            if name.startswith('cc/sirrus/modernconfig/internal/') and name.endswith('.class'):
                lib.extract(name, classes)
    assets = classes / 'assets/modularuiextra'
    assets.mkdir(parents=True)
    copyfile(here / 'demo.css', assets / 'demo.css')
    copyfile(here / 'demo.xml', assets / 'demo.xml')
    if not legacy:
        (classes / 'pack.mcmeta').write_text('{"pack":{"pack_format":15,"description":"ModularUI Extra"}}')
        (classes / 'META-INF').mkdir()
        copyfile(here / 'mods.toml', classes / 'META-INF/mods.toml')
    artifact = here / 'build' / f'modularui-extra-0.1.0-{target}.jar'
    run(['jar','cf',artifact,'-C',classes,'.'],check=True)
    print(artifact)
    with ZipFile(artifact) as package_file:
        for name in package_file.namelist():
            if name.endswith('.class') and not name.startswith(('cc/sirrus/muiextra/', 'cc/sirrus/modernconfig/')):
                raise ValueError('Unexpected class: ' + name)
    runtime = os.environ.get('MUI_JAVA' + release, 'java')
    junit = deps / 'junit.jar'
    cp = pathsep.join(map(str, [artifact, deps/'gson.jar',deps/'netty.jar', junit, tests]))
    run(['javac', '--release', release, '-cp', cp, '-d', tests, here / 'PanelTest.java'], check=True)
    run([runtime,'-cp',cp, 'PanelTest'], check=True)
    print('PASS packaged XML', target)
    suites = [here / 'ExtraTest.java']
    for suite in ['MuiDocumentTest', 'MuiStoreTest', 'MuiEventBusTest','MarkupTest','MuiTextBackendTest','MuiSyncContractTest','DocumentSyncTest']:
        test = out / (suite+'.java')
        body = adapt(root/'src/test/java/com/cleanroommc/modularui'/test.name, prefix)
        if suite == 'DocumentSyncTest':
            body, _ = split_document_test(body)
        test.write_text(body, encoding='utf8')
        suites.append(test)
    cp += pathsep + str(mui) + pathsep + str(api)
    run(['javac','-encoding','UTF-8','--release',release,'-cp',cp,'-d',tests,*suites,root/'src/test/java/cc/sirrus/modernconfig/ModernConfigTest.java'],check=True)
    run([runtime,'-cp',cp,'org.junit.platform.console.ConsoleLauncher','execute','--disable-ansi-colors','--details=summary','--scan-class-path',str(tests)],check=True)
work.cleanup()


