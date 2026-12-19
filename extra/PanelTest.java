import cc.sirrus.muiextra.PanelXml;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class PanelTest {
    public static void main(String[] args) throws Exception {
        cc.sirrus.muiextra.WindowedRows rows = new cc.sirrus.muiextra.WindowedRows();
        boolean[] visible = new boolean[10000];
        for (int i = 0; i < visible.length; ++i) {
            final int row = i;
            rows.add(i * 20, i * 20 + 19, value -> visible[row] = value);
        }
        for (int top : new int[]{0, 1, 400, 350, 160000, -500, 0}) {
            rows.updateVisibleWindow(top, top + 100);
            for (int i = 0; i < visible.length; ++i) {
                boolean expected = i * 20 + 19 >= top - 160 && i * 20 <= top + 260;
                if (expected != visible[i]) throw new AssertionError("row " + i + " at " + top);
            }
        }
        try (InputStream xml = PanelXml.class.getResourceAsStream("/assets/modularuiextra/demo.xml");
             InputStream css = PanelXml.class.getResourceAsStream("/assets/modularuiextra/demo.css")) {
            PanelXml styled = PanelXml.read(xml, cc.sirrus.muiextra.MuiCssStylesheetParser.parse(css));
            if (styled.gap != 5 || styled.padding != 9 || styled.colors.get(0) != 0xff21407a || styled.colors.get(1) != 0xff333333)
                throw new AssertionError(styled.colors + " gap=" + styled.gap);
        }
        try (InputStream in = PanelXml.class.getResourceAsStream("/assets/modularuiextra/demo.xml")) {
            PanelXml p = PanelXml.read(in);
            if (!p.closeButton || !p.id.equals("extra_demo") || p.width != 180 || p.height != 80 ||
                    !p.labels.equals(java.util.Arrays.asList("ModularUI Extra", "Shared XML panel"))) throw new AssertionError();
        }
        try {
            PanelXml.read(new ByteArrayInputStream("<!DOCTYPE panel><panel id='p' width='1' height='1'/>".getBytes(StandardCharsets.UTF_8)));
            throw new AssertionError("DTD accepted");
        } catch (cc.sirrus.muiextra.MuiMarkupException expected) {}
        for (String bad : new String[]{"<panel id='x' width='0' height='1'/>",
                "<panel id='x' width='1' height='1'><unknown/></panel>"}) {
            try {
                PanelXml.read(new ByteArrayInputStream(bad.getBytes(StandardCharsets.UTF_8)));
                throw new AssertionError(bad);
            } catch (IllegalArgumentException expected) {}
        }
    }
}
