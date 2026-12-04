package POIApp.view;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/**
 *
 */
public class MainWindow {
    private JPanel mainPanel;
    private JTextField latitudeField;
    private JTextField longitudeField;
    private JButton searchButton;
    private JTable poiTable;
    private JButton addButton;
    private JButton editButton;
    private JButton deleteButton;
    private JButton showAllButton;
    private JPanel resultsButtonJPanel;
    private JPanel resultsJPanel;
    private JPanel searchJPanel;
    private JPanel headJPanel;
    private JLabel structureJLabel;
    private JLabel titleJLabel;
    private JComboBox<String> searchModeComboBox;
    private JLabel searchModeJLabel;
    private JButton openJButton;
    private JButton saveJButton;
    private JLabel statusJLabel;
    private JTextField idField;
    private JButton showIDDataButton;
    private JButton showGPSDataButton;

    private DefaultTableModel resultsTable;

    public MainWindow() {
        String[] tableColumns = {
                "ID",
                "Name",
                "Latitude",
                "Longitude",
                "Created At",
                "Updated At",
                "Description",
        };

        this.resultsTable = new DefaultTableModel(tableColumns, 0);

        poiTable.setModel(this.resultsTable);
        poiTable.setDefaultEditor(Object.class, null);


        String[] searchOpts = {"GPS", "ID"};
        searchModeComboBox.setModel(new DefaultComboBoxModel<>(searchOpts));
    }

    /**
     * Getters
     */
    public JPanel getMainPanel() {
        return mainPanel;
    }

    public String getLatitude() {
        return latitudeField.getText().trim();
    }

    public String getLongitude() {
        return longitudeField.getText().trim();
    }

    public String getId() {
        return idField.getText().trim();
    }

    public JButton getSearchButton() {
        return searchButton;
    }

    public JTable getPoiTable() {
        return poiTable;
    }

    public JButton getAddButton() {
        return addButton;
    }

    public JButton getEditButton() {
        return editButton;
    }

    public JButton getDeleteButton() {
        return deleteButton;
    }

    public JButton getShowAllButton() {
        return showAllButton;
    }

    public JComboBox<?> getSearchModeComboBox() {
        return searchModeComboBox;
    }

    public JButton getOpenJButton() {
        return openJButton;
    }

    public JButton getSaveJButton() {
        return saveJButton;
    }

    public String getName() {
        return idField.getText().trim();
    }

    public int getSelectedRow() {
        return this.poiTable.getSelectedRow();
    }

    public void clearTable() {
        this.resultsTable.setRowCount(0);
    }

    public void addTableRow(Object[] row) {
        this.resultsTable.addRow(row);
    }

    public void setStatusJLabel(String status) {
        this.statusJLabel.setText(status);
    }

    public JButton getShowIDDataButton() {
        return showIDDataButton;
    }

    public JButton getShowGPSDataButton() {
        return showGPSDataButton;
    }

    /**
     * Shows Error message
     * @param message specif error that occurred on operation
     */
    public void showError(String message) {
        JOptionPane.showMessageDialog(this.mainPanel, message);
    }

    /**
     * Blocks unwanted fields based on search mode
     */
    public void setSearchFields(boolean lat, boolean lon, boolean id) {
        this.latitudeField.setEnabled(lat);
        this.longitudeField.setEnabled(lon);
        this.idField.setEnabled(id);
    }
}
