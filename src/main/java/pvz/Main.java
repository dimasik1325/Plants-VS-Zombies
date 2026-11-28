package pvz;

import pvz.core.Constants;
import pvz.core.GameProfile;
import pvz.ui.GamePanel;
import pvz.ui.HeadlessVerifier;
import pvz.ui.SpriteRenderer;
import pvz.ui.WebPortalServer;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Image;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        if (args.length >= 2 && "--self-test".equals(args[0])) {
            System.setProperty("java.awt.headless", "true");
            try {
                HeadlessVerifier.runVerificationAndScreenshots(new File(args[1]));
                System.exit(0);
            } catch (Throwable t) {
                t.printStackTrace();
                System.exit(1);
            }
            return;
        }

        if (args.length >= 3 && "--web-portal".equals(args[0])) {
            System.setProperty("java.awt.headless", "true");
            try {
                int port = Integer.parseInt(args[1]);
                new WebPortalServer(port, new File(args[2])).start();
            } catch (Throwable t) {
                t.printStackTrace();
                System.exit(1);
            }
            return;
        }

        System.setProperty("sun.java2d.opengl", "false");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }

            GameProfile profile = new GameProfile();
            JFrame frame = new JFrame(Constants.GAME_TITLE);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            List<Image> icons = new ArrayList<>();
            for (int sz : new int[]{16, 32, 48, 64, 128}) {
                icons.add(SpriteRenderer.createAppIcon(sz));
            }
            frame.setIconImages(icons);

            GamePanel panel = new GamePanel(profile);
            frame.setContentPane(panel);
            frame.pack();
            frame.setMinimumSize(new java.awt.Dimension(920, 580));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

            panel.requestFocusInWindow();
            panel.startLoop();
        });
    }
}
