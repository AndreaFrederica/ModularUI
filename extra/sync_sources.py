"""Only packet/player type signatures are needed to compile against MUI. Never package these."""
from subprocess import run


def signatures(out, release, netty):
    legacy = release == '8'
    packet = 'PacketBuffer' if legacy else 'FriendlyByteBuf'
    player = 'net.minecraft.entity.player.EntityPlayer' if legacy else 'net.minecraft.world.entity.player.Player'
    folder = out / ('signatures'+release)
    folder.mkdir()
    sources = []
    for name, base in [('net.minecraft.network.'+packet, ' extends io.netty.buffer.ByteBuf'),(player,'')]:
        package, cls = name.rsplit('.',1)
        src = folder/(cls+'.java')
        src.write_text(f'package {package}; public abstract class {cls}{base} {{}}')
        sources.append(src)
    run(['javac','--release',release,'-cp',netty,'-d',folder,*sources],check=True)
    return folder


def handler(uf, out, prefix):
    src = uf/'value/sync/document/DocumentSyncHandler.java'
    text = src.read_text(encoding='utf8')
    text = '\n'.join(line for line in text.splitlines() if not line.startswith(('import net.minecraftforge.', 'import com.cleanroommc.modularui.api.sync.')) and not line.strip().startswith('@SideOnly'))
    text = text.replace('package com.cleanroommc.modularui.value.sync.document;', 'package cc.sirrus.muiextra;')
    text = text.replace('com.cleanroommc.modularui.value.sync.',prefix+'.value.sync.')
    if prefix.startswith('brachy'):
        text = text.replace('net.minecraft.entity.player.EntityPlayer','net.minecraft.world.entity.player.Player').replace('EntityPlayer','Player').replace('PacketBuffer','FriendlyByteBuf').replace(' throws IOException','')
    text = text.replace('extends SyncHandler {','''extends SyncHandler<DocumentSyncHandler> {
    public static DocumentSyncHandler documentChannel(PanelSyncManager manager, String key,
            DocumentEndpointCatalog catalog, DocumentSyncLimits limits) {
        return manager.getOrCreateSyncHandler(key, 0, DocumentSyncHandler.class,
                () -> manager.isClient() ? client(limits) : server(catalog,limits));
    }
''')
    dest = out/src.name
    dest.write_text(text, encoding='utf8')
    return dest


def protocols(uf,out,prefix):
    files=[]
    for src in sorted((uf/'api/sync').glob('Mui*.java')):
        if src.stem in ('MuiProtocolEntry','MuiProtocolPlan','MuiValueCodec'):
            continue
        body = src.read_text(encoding='utf8').replace('package com.cleanroommc.modularui.api.sync;', 'package cc.sirrus.muiextra;')
        body = '\n'.join(line for line in body.splitlines() if not line.startswith('import org.jetbrains.') and not line.endswith('.screen.ModularContainer;'))
        body = body.replace('@Nullable ', '').replace('@UnmodifiableView ','').replace('com.cleanroommc.modularui.',prefix+'.')
        if prefix.startswith('brachy'):
            body = body.replace('ItemSlotSH','ItemSlotSyncHandler')
        if src.stem == 'MuiProtocolInstallation':
            body = body.replace('ModularContainer container','java.util.List<?> slots').replace('container.inventorySlots','slots')
        if src.stem == 'MuiProtocolTemplate':
            body = body.replace('    private final MuiProtocolPlan plan;', '''    private static final java.util.Map<UISettings,Boolean> installed = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private final MuiProtocolPlan plan;''').replace('settings.getProtocolInstallation() != null','installed.putIfAbsent(settings,Boolean.TRUE) != null').replace('        settings.installProtocol(installation);','')
        dest = out/src.name
        dest.write_text(body,encoding='utf8')
        files.append(dest)
    return files
