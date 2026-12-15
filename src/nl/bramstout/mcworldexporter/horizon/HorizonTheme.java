package nl.bramstout.mcworldexporter.horizon;

import java.awt.*;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.*;
import javax.swing.plaf.metal.*;
import javax.swing.plaf.basic.BasicButtonUI;

public final class HorizonTheme {
    public static final String BLUE = "Midnight Blue", ORIGINAL = "Original MiEx";
    public static final ColorUIResource BACK = color(0x0C1424), PANEL = color(0x131F33),
        FIELD = color(0x18273E), SELECT = color(0x233D61), EDGE = color(0x293B56),
        ACCENT = color(0x3266BA), LIGHT = color(0x83B4FF), TEXT = color(0xE2EAFF),
        MUTED = color(0xA3B5CE), SUCCESS = color(0x78C5A5);
    private static ColorUIResource color(int rgb) { return new ColorUIResource(rgb); }
    private static final MetalTheme ORIGINAL_METAL = MetalLookAndFeel.getCurrentTheme();
    private static boolean blue;
    private HorizonTheme() {}
    public static boolean isBlue() { return blue; }
    public static Color color(Color dark, Color original) { return blue ? dark : original; }

    private static Preferences preferences() {
        return Preferences.userRoot().node("nl/bramstout/miex/horizon");
    }
    public static void start() {
        boolean useBlue = true;
        try { useBlue = !ORIGINAL.equals(preferences().get("theme",BLUE)); }
        catch (SecurityException ex) { System.err.println("Cannot read theme preference."); }
        apply(useBlue, false);
    }
    public static void apply(boolean useBlue, boolean remember) {
        try {
            MetalLookAndFeel.setCurrentTheme(useBlue ? new Midnight() : ORIGINAL_METAL);
            if (useBlue) UIManager.setLookAndFeel(new MetalLookAndFeel());
            else UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            blue = useBlue;
            if (remember) {
                for (Window window : Window.getWindows()) {
                    if (window instanceof JFrame || window instanceof JDialog) {
                        SwingUtilities.updateComponentTreeUI(window);
                        window.validate();
                        window.repaint();
                    }
                }
                preferences().put("theme", blue ? BLUE : ORIGINAL);
            }
        } catch (Exception ex) {
            System.err.println("Could not apply or save the MiEx theme: " + ex);
        }
    }

    private static final class Midnight extends DefaultMetalTheme {
        public String getName() { return BLUE; }
        protected ColorUIResource getPrimary1() { return EDGE; }
        protected ColorUIResource getPrimary2() { return ACCENT; }
        protected ColorUIResource getPrimary3() { return SELECT; }
        protected ColorUIResource getSecondary1() { return MUTED; }
        protected ColorUIResource getSecondary2() { return EDGE; }
        protected ColorUIResource getSecondary3() { return PANEL; }
        protected ColorUIResource getWhite() { return FIELD; }
        protected ColorUIResource getBlack() { return TEXT; }
        public ColorUIResource getFocusColor() { return LIGHT; }
        public ColorUIResource getTextHighlightColor() { return SELECT; }
        public ColorUIResource getHighlightedTextColor() { return TEXT; }
        public ColorUIResource getControlDisabled() { return MUTED; }
        public ColorUIResource getWindowBackground() { return BACK; }
        public FontUIResource getControlTextFont() { return new FontUIResource("Dialog", Font.PLAIN,12); }
        public FontUIResource getUserTextFont() { return getControlTextFont(); }
        public FontUIResource getMenuTextFont() { return getControlTextFont(); }
        public void addCustomEntriesToTable(UIDefaults d) {
            super.addCustomEntriesToTable(d);
            for (String c : "TextField PasswordField FormattedTextField TextArea TextPane EditorPane List Table Tree ComboBox Spinner ToggleButton Button".split(" ")) {
                d.put(c+".background", FIELD);
                d.put(c+".foreground", TEXT);
                d.put(c+".caretForeground", LIGHT);
                d.put(c+".inactiveForeground", MUTED);
                d.put(c+".selectionBackground", SELECT);
                d.put(c+".selectionForeground", TEXT);
            }
            for (String c : "Menu MenuItem CheckBoxMenuItem RadioButtonMenuItem PopupMenu MenuBar".split(" ")) {
                d.put(c+".background", PANEL);
                d.put(c+".foreground", TEXT);
                d.put(c+".selectionBackground", SELECT);
                d.put(c+".selectionForeground", TEXT);
            }
            var outline = new Rounded();
            d.putDefaults(new Object[] {
                "ButtonUI", BlueButtonUI.class.getName(), "Button.border",outline,
                "Button.disabledText",MUTED, "ToggleButton.select",SELECT,
                "Label.disabledForeground", MUTED, "Label.foreground", TEXT,
                "CheckBox.foreground", TEXT, "RadioButton.foreground", TEXT,
                "TitledBorder.titleColor",LIGHT, "Separator.foreground",EDGE,
                "Panel.background",PANEL, "Viewport.background",BACK,
                "TableHeader.background",PANEL,"TableHeader.foreground",MUTED,
                "Table.gridColor",EDGE,"Table.focusCellHighlightBorder",outline,
                "OptionPane.messageForeground", TEXT, "ToolTip.background", FIELD,
                "ToolTip.foreground", TEXT, "ScrollBar.thumb", SELECT, "ScrollBar.track",BACK,
                "ScrollBar.width",13,"ProgressBar.background",FIELD,"ProgressBar.foreground",ACCENT,
                "ProgressBar.selectionBackground",TEXT,"ProgressBar.selectionForeground",TEXT,
                "TextField.border",outline, "FormattedTextField.border",outline,
                "ScrollPane.border",new BorderUIResource.LineBorderUIResource(EDGE),
                "TabbedPane.selected",SELECT,"TabbedPane.contentAreaColor",PANEL,
                "SplitPane.dividerSize",6, "ComboBox.buttonBackground",FIELD
            });
        }
    }

    private static final class Rounded extends AbstractBorder implements UIResource {
        public Insets getBorderInsets(Component c, Insets i) { i.set(3,6,3,6); return i; }
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            var p = (Graphics2D)g.create();
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            p.setColor(c.hasFocus() ? LIGHT : EDGE);
            p.drawRoundRect(x,y,w-1,h-1,8,8);
            p.dispose();
        }
    }
    public static final class BlueButtonUI extends BasicButtonUI {
        public static ComponentUI createUI(JComponent c) { return new BlueButtonUI(); }
        protected void installDefaults(AbstractButton b) {
            super.installDefaults(b);
            LookAndFeel.installProperty(b, "opaque", false);
            LookAndFeel.installProperty(b, "rolloverEnabled", true);
        }
        public void update(Graphics g, JComponent c) {
            var b = (AbstractButton)c;
            if (b.isContentAreaFilled()) {
                var p = (Graphics2D)g.create();
                p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                boolean primary = Boolean.TRUE.equals(b.getClientProperty("horizon.primary"));
                p.setColor(!b.isEnabled() ? PANEL : b.getModel().isPressed() ? EDGE :
                    b.getModel().isRollover() ? SELECT : primary ? ACCENT : b.getBackground());
                p.fillRoundRect(0,0,b.getWidth(),b.getHeight(),8,8);
                p.dispose();
            }
            paint(g,c);
        }
    }
}
