package cc.sirrus.muiextra;

/** Geometry gate only; the adapter must also check enabled state and role. */
public final class FocusGate {
    private FocusGate() {}
    public static boolean allows(NavigationGeometry bounds) {
        return bounds.isTopPanelInteractive() && bounds.isVisible();
    }
}
