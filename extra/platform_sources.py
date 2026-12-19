from navigation_sources import navigation
from pathlib import Path


def platform_sources(uf, config, here, out, prefix):
    generated = []
    def emit(name, body):
        path = out / (name + '.java')
        path.write_text(body, encoding='utf8')
        generated.append(path)
    from runtime_sources import adapt, split_document_test
    _, assertions = split_document_test(adapt(here.parent/'src/test/java/com/cleanroommc/modularui/DocumentSyncTest.java',prefix))
    emit('ClientProbe', (here / 'ClientProbe.java.in').read_text().replace('MUI.', prefix+'.').replace('PANEL_ASSERTIONS', assertions).replace('GET_INTS', 'glGetInteger' if prefix.startswith('com.') else 'glGetIntegerv'))
    emit('WorldProbe',(here/'WorldProbe.java.in').read_text().replace('LEGACY_VALUE',str(prefix.startswith('com.')).lower()))
    widgets = config / 'ui/widget'
    for name in ['FullRowWidget', 'PreferredHeight', 'SettingsSearch','OptionsGrid','SettingsLayout','DoubleValue','StringValue','ResponsiveFieldGrid']:
        body = (widgets / (name+'.java')).read_text(encoding='utf8').replace('com.cleanroommc.modularui.', prefix+'.')
        if name == 'SettingsSearch':
            body = body.replace('String needle = query.trim()', 'return matches(widget, query); }\n    public static boolean matches(IWidget widget, String filter) {\n        String needle = filter.trim()')
        if name == 'OptionsGrid':
            body = body.replace('private boolean filterBySearch;', '''private boolean filterBySearch;
    private String localQuery;
    public void search(String query) { localQuery = query; }
    private String query() { return localQuery == null ? SettingsSearch.query() : localQuery; }''').replace('SettingsSearch.query().trim()', 'query().trim()').replace('SettingsSearch.matches(child)', 'SettingsSearch.matches(child,query())')
        emit(name, body)
    emit('SectionDivider', (here / 'SectionDivider.java.in').read_text().replace('MUI.', prefix+'.'))
    legacy = prefix.startswith('com.')
    editor = (uf/'widgets/textfield/CodeEditorWidget.java').read_text(encoding='utf8')
    editor = editor.replace('package com.cleanroommc.modularui.widgets.textfield;', 'package cc.sirrus.muiextra;\nimport '+prefix+'.widgets.textfield.TextEditorWidget;').replace('com.cleanroommc.modularui.', prefix+'.')
    editor = editor.replace('import org.lwjgl.input.Keyboard;', '').replace('isEditable() && ', '')
    for key,code in zip(['HOME','END','RETURN','NUMPADENTER'],[199,207,28,156] if legacy else [268,269,257,335]):
        editor = editor.replace('Keyboard.KEY_'+key,str(code))
    if not legacy:
        editor = editor.replace('setScrollDataY(', 'setScrollY(').replace('getLastActualHeight()', 'getLastHeight()')
        editor = editor.replace('java.awt.Point',prefix+'.utils.Point').replace('char character, int keyCode','int keyCode, int scan, int modifiers').replace('onKeyPressed(character, keyCode)','onKeyPressed(keyCode, scan, modifiers)')
    emit('CodeEditorWidget',editor)
    from config_widgets import generate
    generate(widgets, prefix, emit)
    for name in ['TextButton','BoundSlider','LabeledTextField','ModernConfigScreen']:
        body = (here / (name+'.java.in')).read_text().replace('MUI.', prefix+'.')
        body = body.replace('PRESS_ARGS', 'mouse' if legacy else 'context, mouse')
        emit(name, body.replace('TEXT_API', prefix + '.api.drawable.' + ('IKey' if legacy else 'Text')))
    for name in ['CycleButton','ScrollablePane']:
        body = (widgets / (name+'.java')).read_text(encoding='utf8').replace('com.cleanroommc.modularui.api.navigation.', 'cc.sirrus.muiextra.').replace('com.cleanroommc.modularui.', prefix+'.')
        if not legacy:
            body = body.replace('onMousePressed(button ->', 'onMousePressed((context, button) ->')
        if name == 'ScrollablePane':
            body = body.replace('implements ILayoutWidget {', 'implements ILayoutWidget, cc.sirrus.muiextra.INavigationElement {\n    private NavigationInfo info;\n    public NavigationInfo getNavigationInfo() { return info; }')
            body = body.replace('navigationInfo(NavigationInfo.builder', 'info = NavigationInfo.builder').replace('.build());', '.build();')
        emit(name, body)
    grid = (widgets / 'OptionsGrid.java').read_text(encoding='utf8')
    methods = grid[grid.index('    private void applyVisibleWindow'):grid.index('    private List<List<IWidget>> computeRows')]
    emit('WindowedRows', (here / 'WindowedRows.java.in').read_text().replace('    // UF_WINDOW_METHODS', methods))
    for name in ['NavigationTargetHandle', 'NavigationTreeEntry', 'NavigationTreeView', 'INavigationElement', 'INavigationActionHandler']:
        folder = 'dom' if name == 'NodeHandle' else 'navigation'
        src = (uf / 'api' / folder / (name+'.java')).read_text(encoding='utf8')
        src = src.replace('com.cleanroommc.modularui.api.'+folder+';', 'cc.sirrus.muiextra;')
        src = src.replace('com.cleanroommc.modularui.api.dom.NodeHandle', 'cc.sirrus.muiextra.NodeHandle')
        src = src.replace('com.cleanroommc.modularui.api.widget.', prefix+'.api.widget.')
        src = src.replace('import org.jetbrains.annotations.Nullable;', '').replace('@Nullable ', '')
        src = src.replace('instanceof '+name+' other)) return false;', 'instanceof '+name+')) return false;\n        '+name+' other = ('+name+') obj;')
        emit(name, src)
    navigation(uf, here, prefix, emit)
    return generated
