import cc.sirrus.muiextra.*;
public class GateTest {
    public static void main(String[] args) {
        if (!FocusGate.allows(new NavigationGeometry(0,0,8,8,7,0,8,8,true)) ||
            FocusGate.allows(new NavigationGeometry(0,0,8,8,8,0,8,8,true)) ||
            FocusGate.allows(new NavigationGeometry(0,0,8,8,0,0,8,8,false)))
            throw new AssertionError();
    }
}
