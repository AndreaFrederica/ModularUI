from hashlib import sha256
from subprocess import run
from pathlib import Path

FILES = {
    'dfu.jar': ('https://libraries.minecraft.net/com/mojang/datafixerupper/6.0.8/datafixerupper-6.0.8.jar', '6e38e9fc5404be7e45189aa14ca6058bc85df20d6760a212b6d48e666abf0fef'),
    'annotations.jar': ('https://repo.maven.apache.org/maven2/org/jetbrains/annotations/23.0.0/annotations-23.0.0.jar', '7b0f19724082cbfcbc66e5abea2b9bc92cf08a1ea11e191933ed43801eb3cd05'),
    'netty.jar': ('https://repo.maven.apache.org/maven2/io/netty/netty-all/4.0.10.Final/netty-all-4.0.10.Final.jar', '96eaa32232b5a5b0f9afc121a0e1b2416e3dca50657b31e5431c0a04ae650552'),
    'junit.jar': ('https://repo.maven.apache.org/maven2/org/junit/platform/junit-platform-console-standalone/1.10.2/junit-platform-console-standalone-1.10.2.jar', 'a1de557821293ce903c213c694165fff532cf92081bac4238b9e05b35f04f43f'),
    'gson.jar': ('https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.8.0/gson-2.8.0.jar', 'c6221763bd79c4f1c3dc7f750b5f29a0bb38b367b81314c4f71896e340c40825'),
    'forge.jar': ('https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.3.0/forge-1.20.1-47.3.0-universal.jar', 'a3c07e6b33fe8a4b42fdb4841a37e3ffda62797366c7050c481d799d6d35831c'),
    'bus.jar': ('https://maven.minecraftforge.net/net/minecraftforge/eventbus/6.0.5/eventbus-6.0.5.jar', 'ae8bd4ea6b32509ace6dba904698b52e13d222625488c8291a05ab870e66c1dd'),
    'xold.jar': ('https://cdn.modrinth.com/data/Ecvd12QC/versions/TLVouEHq/modularui2-2.4.7-1.7.10.jar', '35bcd6d9d2b43d23ac7e9741a85d3e445c5f3d4c4a5de4df98a0d5c8fd0bd7ad'),
    'xnew.jar': ('https://cdn.modrinth.com/data/Ecvd12QC/versions/SLauVa1g/modularui-mc1.20.1-3.3.1.jar', '8d38e52bb37e5517a7c4c90c8a8eafa4870ea4e6aa4bd5df969581cb4c6d2f4c'),
    'xfml.jar': ('https://maven.minecraftforge.net/net/minecraftforge/forge/1.7.10-10.13.4.1614-1.7.10/forge-1.7.10-10.13.4.1614-1.7.10-universal.jar', '00d1ca02192c7efb87da95552ebf247021f1e1d642f86d0a03076314def11529'),
    'modern.jar': ('https://maven.minecraftforge.net/net/minecraftforge/javafmllanguage/1.20.1-47.3.0/javafmllanguage-1.20.1-47.3.0.jar', '61d2438d548b17a8049f20f2857032c5fca846f4e96c98b1aafcb2479471f1b4'),
}


def prepare(directory):
    directory.mkdir(parents=True, exist_ok=True)
    for name, (url, digest) in FILES.items():
        path = directory / name
        if not path.exists() or sha256(path.read_bytes()).hexdigest() != digest:
            temp = path.with_suffix('.part')
            run(['curl', '-fsSL', '--retry', '3', '--max-time', '120', url, '-o', temp], check=True)
            if sha256(temp.read_bytes()).hexdigest() != digest:
                raise ValueError('SHA256 mismatch: ' + name)
            temp.replace(path)
