package POIApp;


import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;

import POIApp.controller.PoiController;
import POIApp.model.PoiManager;
import POIApp.view.MainWindow;

public class Main {
    private static final String GPS_PATH = "data/gps.bin";
    private static final String ID_PATH = "data/id.bin";

    /**
     * AI DOKUMENTACIA 5.13
     * @param args
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            PoiManager manager;
            try {
                manager = createManager();
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, e);
                return;
            }
            
            MainWindow view = new MainWindow();
            JFrame frame = new JFrame("POI Manager");

            frame.setContentPane(view.getMainPanel());
            frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            frame.setSize(1280, 720);
            frame.setLocationRelativeTo(null);

            new PoiController(view, manager);

            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    frame.setEnabled(false);
                    int exitCode = 0;

                    try {
                        manager.close();
                    } catch (Exception ex) {
                        exitCode = 1;
                        JOptionPane.showMessageDialog(
                                frame,
                                "Chyba pri zatváraní databázy: " + ex.getMessage(),
                                "Chyba",
                                JOptionPane.ERROR_MESSAGE
                        );
                    }

                    frame.dispose();
                    System.exit(exitCode);
                }
            });

            frame.setVisible(true);
        });
    }

    /**
     * AI DOKUMENTACIA 5.11, 5.12
     * @return
     * @throws IOException
     */
    private static PoiManager createManager() throws IOException {
        Path gpsPath = Path.of(GPS_PATH);
        Path idPath = Path.of(ID_PATH);

        Files.createDirectories(gpsPath.getParent());
        Files.createDirectories(idPath.getParent());

        boolean gpsExists = Files.exists(gpsPath);
        boolean idExists = Files.exists(idPath);

        boolean gpsMetaExists = Files.exists(Path.of(GPS_PATH + ".meta"));
        boolean idMetaExists = Files.exists(Path.of(ID_PATH + ".meta"));

        if (gpsExists && idExists && gpsMetaExists && idMetaExists) {
            return PoiManager.open(GPS_PATH, ID_PATH);
        }

        if (gpsExists || idExists || gpsMetaExists || idMetaExists) {
            throw new IOException("Incomplete database files");
        }

        int gpsBlockCapacity = getBlockCapacity("Enter GPS block capacity:");
        int idBlockCapacity = getBlockCapacity("Enter ID block capacity:");

        return PoiManager.create(
                GPS_PATH,
                ID_PATH,
                gpsBlockCapacity,
                idBlockCapacity
        );
    }

    private static int getBlockCapacity(String message) {
        while(true) {
            String inputBlockCapacity = JOptionPane.showInputDialog(null, message, "5");

            if (inputBlockCapacity == null) {
                continue;
            }

            try {
                int intCapacity = Integer.parseInt(inputBlockCapacity.trim());

                if (intCapacity > 0) {
                    return intCapacity;
                }
            } catch (NumberFormatException e) {   
            }
            JOptionPane.showMessageDialog(null, "Block capacity must be positive whole number");
        }
    }
}
