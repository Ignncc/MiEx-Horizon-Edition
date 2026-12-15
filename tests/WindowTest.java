import javax.swing.*;
import nl.bramstout.mcworldexporter.horizon.*;

/** Display-dependent smoke test for CI, independent of the Minecraft installation. */
public final class WindowTest {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(()-> {
            HorizonTheme.start();
            JFrame owner = new JFrame();
            try {
                JDialog d=ModPanel.dialog(owner);
                d.setVisible(true);
                HorizonTheme.apply(false,true);
                if (!d.isShowing() || HorizonTheme.isBlue()) throw new AssertionError("Original theme");
                HorizonTheme.apply(true,true);
                if (!HorizonTheme.isBlue() || !d.getContentPane().getBackground().equals(HorizonTheme.PANEL))
                    throw new AssertionError("Midnight dialog");
                d.dispose();
            } finally { owner.dispose(); }
        });
    }
}
