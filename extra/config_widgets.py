"""Adapt the UF picker and dropdown to each official MUI drawing API."""

def generate(widgets,prefix,emit):
    legacy = prefix.startswith('com.')
    def source(name):
        body = (widgets/(name+'.java')).read_text(encoding='utf8')
        body = '\n'.join(line for line in body.splitlines() if not line.startswith('import net.minecraft.') and 'import com.cleanroommc.modularui.utils.Platform;' not in line)
        body = body.replace('com.cleanroommc.modularui.api.navigation.', 'cc.sirrus.muiextra.').replace('com.cleanroommc.modularui.',prefix+'.')
        if not legacy:
            body = body.replace('onMousePressed(button ->','onMousePressed((context,button) ->')
        return body
    color=source('ColorPickerButton')
    if not legacy:
        color=color.replace('new ColorPickerDialog(name + "_picker", color -> {','new ColorPickerDialog(name + "_picker",getter.getAsInt(),alpha);\n                dialog.resultConsumer(color -> {').replace('}, getter.getAsInt(), alpha);','});')
        color=color.replace('dialog.setDraggable(true)\n                        .setCloseOnOutOfBoundsClick(true)','dialog')
    color=color[:color.index('        Gui.drawRect')] + '''        new Rectangle().color(0xFFE0E0E0).draw(context,x-1,y-1,size+2,size+2,widgetTheme.getTheme(false));
        new Rectangle().color(color).draw(context,x,y,size,size,widgetTheme.getTheme(false));
    }
}
'''
    emit('ColorPickerButton',color)
    menu=source('OptionDropdown').replace('getScreen().getScreenArea().h()', 'cc.sirrus.muiextra.NavigationBridge.area(getScreen()).h()')
    menu=menu.replace('extends ContextMenuButton<OptionDropdown> {','''extends ContextMenuButton<OptionDropdown> implements cc.sirrus.muiextra.INavigationElement {
    private NavigationInfo info;
    public NavigationInfo getNavigationInfo() { return info; }
    public IWidget optionsList() { return getMenu().getChildren().get(0); }''').replace('navigationInfo(NavigationInfo.builder','info = NavigationInfo.builder').replace('.build());','.build();')
    menu=menu[:menu.index('        Platform.setupDrawFont')] + '''        String text = info.getLabel() + "  v";
        if (!text.equals(previous)) {
            previous = text;
            try { caption = (MUI.api.drawable.IDrawable)Class.forName("TEXT_API").getMethod("str",String.class).invoke(null,text); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }
        caption.draw(context,0,0,getArea().w(),getArea().h(),theme.getTheme(false));
    }
    private String previous;
    private MUI.api.drawable.IDrawable caption;
}
'''
    emit('OptionDropdown',menu.replace('MUI.',prefix+'.').replace('TEXT_API',prefix+'.api.drawable.'+('IKey' if legacy else 'Text')))
