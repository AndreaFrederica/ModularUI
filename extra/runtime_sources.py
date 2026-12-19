"""Relocate UF's portable runtime without changing the UF build or its public API."""
import re


def adapt(src, prefix):
    text = src.read_text(encoding='utf8')
    text = re.sub(r'^package [^;]+;', 'package cc.sirrus.muiextra;', text)
    text = text.replace('com.cleanroommc.modularui.api.widget.IWidget', prefix+'.api.widget.IWidget')
    text = re.sub(r'^import (org.jetbrains.annotations|com.cleanroommc.modularui)\.(?!api.widget.IWidget).*?;\s*', '', text, flags=re.M)
    text = re.sub(r'@(ApiStatus.Internal|UnmodifiableView|Nullable|NotNull)\b', '', text)
    text = re.sub(r'if \(!\(obj instanceof (\w+) other\)\) return false;', r'if (!(obj instanceof \1)) return false; \1 other = (\1)obj;', text)
    text = re.sub(r'obj instanceof (\w+) other && this.value == other.value',r'obj instanceof \1 && this.value == ((\1)obj).value',text)
    text = text.replace('node instanceof MuiElement element && predicate.test(element)) return element;', 'node instanceof MuiElement && predicate.test((MuiElement)node)) return (MuiElement)node;')
    text = text.replace('node instanceof MuiElement element && element.matchesSimpleSelector(selector)) result.add(element);', 'node instanceof MuiElement && ((MuiElement)node).matchesSimpleSelector(selector)) result.add((MuiElement)node);')
    text = re.sub(r'ModularUI.LOGGER.error\("([^"\n]+)", (.*?), exception\);', r'java.util.logging.Logger.getLogger("modularuiextra").log(java.util.logging.Level.SEVERE, "\1" + \2, exception);', text)
    text = re.sub(r'ModularUI.LOGGER.warn\("No Java.*?attribute\);', 'java.util.logging.Logger.getLogger("modularuiextra").warning("No action registered for " + action + " on " + element.getTagName() + " " + attribute);', text, flags=re.S)
    text = text.replace('com.cleanroommc.modularui.api.text.MuiTextBackend','MuiTextBackend')
    if src.stem == 'MuiDocument':
        text = text.replace('    private final long documentId', '    final MuiEventDispatcher events = new MuiEventDispatcher(this);\n    private final long documentId')
    if src.stem == 'IEventTarget':
        i = text.index('        if (this instanceof IWidget')
        text = text[:i] + text[text.index('        return MuiEventDispatcher.dispatchDetached', i):]
    if src.stem == 'MuiEventDispatcher':
        i = text.index('    private final ModularScreen')
        j = text.index('    public static boolean dispatchDetached')
        text = text[:i] + '''    private final MuiDocument document;
    private final Map<Integer, WeakReference<IEventTarget>> pointerCaptures = new HashMap<>();
    public MuiEventDispatcher(MuiDocument document) { this.document = Objects.requireNonNull(document); }
    public static MuiEventDispatcher forTarget(IEventTarget target) {
        target = EventListenerRegistry.canonicalize(target);
        if (target instanceof MuiDocument) return ((MuiDocument)target).events;
        if (target instanceof MuiNode) return ((MuiNode)target).getOwnerDocument().events;
        throw new IllegalStateException("Pointer capture requires a mounted document");
    }
    public boolean dispatch(IEventTarget target, MuiEvent event) {
        return dispatchDetached(EventListenerRegistry.canonicalize(target), event);
    }
''' + text[j:]
        text = text[:text.index('        if (target instanceof IWidget widget)')] + '''        if (target instanceof MuiNode) {
            MuiNode node = (MuiNode)target;
            return node.isConnected() && node.getOwnerDocument() == document;
        }
        return target == document && document.isOpen();
    }
}
'''
    if src.stem == 'DocumentEndpointContext':
        text = text.replace('import net.minecraft.entity.player.EntityPlayer;', 'import '+prefix+'.value.sync.PanelSyncManager;').replace('EntityPlayer getPlayer()', 'Object getPlayer()')
    if 'import net.minecraft.network.PacketBuffer;' in text:
        text = text.replace('net.minecraft.network.PacketBuffer','io.netty.buffer.ByteBuf')
        text = text.replace('new PacketBuffer(Unpooled.buffer())','Unpooled.buffer()')
        text = text.replace('new PacketBuffer(Unpooled.copiedBuffer(source.readSlice(length)))','source.readSlice(length)')
        text = text.replace('PacketBuffer','ByteBuf')
        text = re.sub(r'(\w+)\.writeVarInt\(',r'Wire.write(\1, ',text)
        text = re.sub(r'(\w+)\.readVarInt\(\)',r'Wire.read(\1)',text)
    if src.stem in ('MuiValueCodec','DocumentFrameCodec','DocumentClientSession','DocumentSyncTest'):
        # Only release scratch buffers allocated here. Read slices belong to the caller.
        def guarded(match):
            return match[1]+'\n        try {\n'+''.join('    '+line for line in match[3].splitlines(True))+'        } finally { '+match[2]+'.release(); }\n'
        text = re.sub(r'(        ByteBuf (frame|encoded|buffer) = Unpooled.buffer\(\);)\n(.*?)(?=^    \})', guarded, text, flags=re.M|re.S)
    if src.stem in ('MuiSyncContractTest','DocumentSyncTest'):
        text = text.replace('Wire.write(unknown, 1).writeByte(127);','Wire.write(unknown, 1); unknown.writeByte(127);')
    if src.stem == 'DocumentSyncTest':
        text = text.replace('import net.minecraft.entity.player.EntityPlayer;', 'import '+prefix+'.value.sync.PanelSyncManager;\nimport '+prefix+'.value.sync.ModularSyncManager;')
        text = text.replace('EntityPlayer getPlayer()', 'Object getPlayer()').replace('manager.documentChannel(', 'DocumentSyncHandler.documentChannel(manager, ')
        text = text.replace('Wire.write(unknown, 1).writeByte(127);','Wire.write(unknown, 1); unknown.writeByte(127);')
        text = text.replace('com.cleanroommc.modularui.value.sync.document.', '').replace('com.cleanroommc.modularui.api.sync.document.', '')
    return text


def split_document_test(text):
    # Execute the game-only manager assertions in ClientProbe with real Minecraft classes.
    start = text.index('        PanelSyncManager manager = new PanelSyncManager(')
    end = text.index('\n    }',start)
    limits = text.index('        DocumentSyncLimits limits = ',text.index('void pendingCommandLimitAndPanelHelper'))
    game = text[limits:text.index('\n',limits)] + '\n' + text[start:end]
    if game.count('assertSame(') != 2:
        raise ValueError('Review upstream panel handler assertions')
    return text[:start]+text[end:], game


def runtime_sources(uf, out, prefix):
    files = []
    for folder in ['api/debug','api/text','api/dom','api/component','api/state','api/event','api/bus','api/markup','screen/event','markup']:
        files.extend(sorted((uf / folder).glob('*.java')))
    files.extend([uf/'style/MuiStylesheetParser.java',uf/'style/MuiStylePropertyRegistry.java',uf/'api/value/sync/ValueSubscription.java'])
    files.extend(uf/'api/sync'/name for name in ['MuiProtocolPlan.java','MuiProtocolEntry.java'])
    files.extend(uf/'api/sync'/name for name in ['DocumentSyncLimits.java','MuiValueCodec.java'])
    for folder in ['api/sync/document','value/sync/document']:
        files.extend(src for src in sorted((uf/folder).glob('*.java')) if src.stem != 'DocumentSyncHandler')
    result = []
    for src in files:
        dest = out / src.name
        dest.write_text(adapt(src, prefix), encoding='utf8')
        result.append(dest)
    return result

