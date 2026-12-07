package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.navigation.INavigationActionHandler;
import com.cleanroommc.modularui.api.navigation.NavigationAction;
import com.cleanroommc.modularui.api.navigation.NavigationActionResult;
import com.cleanroommc.modularui.api.navigation.NavigationInfo;
import com.cleanroommc.modularui.api.navigation.NavigationRole;

import java.util.function.Supplier;

/** Reusable cycle button for settings screens. */
public class CycleButton extends TextButton implements INavigationActionHandler {
    private final Runnable cycle;

    public CycleButton(Supplier<String> label, Runnable cycle) {
        super(label, true);
        this.cycle = cycle;
        navigationInfo(NavigationInfo.builder(NavigationRole.CYCLE)
                .label(label)
                .actions(NavigationAction.ACTIVATE, NavigationAction.INCREMENT)
                .build());
        onMousePressed(button -> {
            cycle.run();
            return true;
        });
    }

    @Override
    public NavigationActionResult onNavigationAction(NavigationAction action) {
        if (action != NavigationAction.ACTIVATE && action != NavigationAction.INCREMENT) {
            return NavigationActionResult.IGNORED;
        }
        cycle.run();
        return NavigationActionResult.CHANGED;
    }
}
