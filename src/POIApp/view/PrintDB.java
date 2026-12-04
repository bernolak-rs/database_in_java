package POIApp.view;

import javax.swing.*;

public class PrintDB extends JDialog {
    private JPanel panel1;
    private JLabel fileName;
    private JTextArea textArea;

    public PrintDB(String name, String data) {
        this.setTitle(name);
        this.setContentPane(panel1);
        this.setModal(true);
        this.setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        this.setSize(800, 600);
        this.fileName.setText(name);
        this.textArea.setText(data);

    }
}
