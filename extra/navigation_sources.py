import re


def navigation(uf, here, prefix, emit):
    emit('NavigationBridge', (here/'NavigationBridge.java.in').read_text().replace('MUI.', prefix+'.'))
    for source in (uf/'screen/navigation').glob('ModularNavigation*.java'):
        body = source.read_text(encoding='utf8').replace('package com.cleanroommc.modularui.screen.navigation;', 'package cc.sirrus.muiextra;')
        body = re.sub(r'^import com.cleanroommc.modularui.(api.navigation|api.event|screen.event)\..*?;\n', '', body, flags=re.M)
        body = body.replace('com.cleanroommc.modularui.api.navigation.', '').replace('com.cleanroommc.modularui.', prefix+'.')
        body = body.replace('screen.getPanelManager()', 'NavigationBridge.panels(screen)').replace('screen.getContext()', 'NavigationBridge.context(screen)')
        body = re.sub(r'screen.getScreenWrapper\(\).getGuiScreen\(\).(width|height)', r'NavigationBridge.area(screen).\1', body)
        body = re.sub(r'(widget|target).getNavigationInfo\(\)', r'NavigationBridge.info(\1)', body)
        body = re.sub(r'^.*markNavigation(Structure|Geometry)Dirty\(\);\n', '', body, flags=re.M)
        body = body.replace('widget.areAncestorsEnabled()', '(widget instanceof ModularPanel || widget.areAncestorsEnabled())')
        body = body.replace('!target.areAncestorsEnabled()', '(!(target instanceof ModularPanel) && !target.areAncestorsEnabled())')
        body = body.replace('LocatedWidget located = LocatedWidget.of(widget);\n        TransformationMatrix matrix = located.getTransformationMatrix();', 'TransformationMatrix matrix = NavigationBridge.widgetMatrix(widget);')
        if source.stem == 'ModularNavigationAccess':
            body = body.replace('List<ModularPanel> openPanels', 'List<? extends ModularPanel> openPanels')
            body = body.replace('widget.getNodeHandle()', 'NavigationBridge.handle(widget)')
            body = body.replace('screen.getDocumentController().resolveWidget(target.getNodeHandle())','NavigationBridge.resolve(screen,target.getNodeHandle())')
            i = body.index('        return new NavigationTreeView(')
            body = body[:i] + '        return NavigationBridge.view(screen, roots, entries,\n' + body[body.index('                activePanel ==',i):]
        if source.stem == 'ModularNavigationDispatcher':
            i = body.index('        if (screen.getInputDispatchMode()')
            body = body[:i] + '''        if (target instanceof IEventTarget && !((IEventTarget)target).dispatchEvent(new ActionEvent(action))) return NavigationActionResult.HANDLED;
        if (!target.isValid()) return NavigationActionResult.STALE;
        if (target instanceof AbstractScrollWidget && (action == NavigationAction.SCROLL_UP || action == NavigationAction.SCROLL_DOWN)) {
            AbstractScrollWidget<?,?> scroll = (AbstractScrollWidget<?,?>)target;
            if (scroll.getScrollArea().getScrollY() == null) return NavigationActionResult.IGNORED;
            return scroll.getScrollArea().getScrollY().scrollBy(scroll.getScrollArea(), action == NavigationAction.SCROLL_UP ? -24 : 24)
                    ? NavigationActionResult.CHANGED : NavigationActionResult.HANDLED;
        }
''' + body[body.index('        if (target instanceof INavigationActionHandler)', i):]
            body = body.replace('import java.util.Objects;', 'import java.util.Objects;\nimport '+prefix+'.widget.AbstractScrollWidget;')
        if prefix.startswith('brachy.'):
            body = body.replace('.onMouseRelease(button)', '.onMouseReleased(button)')
        emit(source.stem, body)
