package POIApp.controller;

import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;

import POIApp.model.Poi;
import POIApp.model.PoiManager;
import POIApp.view.GeneratePOIForm;
import POIApp.view.MainWindow;
import POIApp.view.PrintDB;
import POIApp.view.AddPOIForm;

import javax.swing.*;

/**
 * Controller managing communication between model(PoiManager) and view(Windows and Forms)
 */
public class PoiController {
    private final MainWindow view;
    private final PoiManager poiManager;
    private List<Poi> displayedPois;

    /**
     * Creates PoiController
     * @param view
     * @param poiManager
     */
    public PoiController(MainWindow view, PoiManager poiManager) {
        this.view = view;
        this.poiManager = poiManager;

        this.registerListeners();

        this.changeFieldsAccess();
        this.displayedPois = new ArrayList<>();
    }

    /**
     * Registers listeners for buttons and comboboxes
     */
    private void registerListeners() {
        this.view.getSearchButton().addActionListener(e -> searchPois());
        this.view.getDeleteButton().addActionListener(e -> deleteSelected());
        this.view.getAddButton().addActionListener(e -> openAddForm());
        this.view.getEditButton().addActionListener(e -> openEditForm());
        this.view.getOpenJButton().addActionListener(e -> openCsv());
        this.view.getSaveJButton().addActionListener(e -> saveCsv());
        this.view.getSearchModeComboBox().addActionListener(e -> changeFieldsAccess());
        this.view.getShowGPSDataButton().addActionListener(e -> showGPSData());
        this.view.getShowIDDataButton().addActionListener(e -> showIDData());
    }


    /**
     * Disables fields that are not supposed to be used for different search modes
     */
    private void changeFieldsAccess() {
        String selected = (String) view.getSearchModeComboBox().getSelectedItem();

        switch (selected) {
            case "GPS":
                this.view.setSearchFields(true, true, false);
                break;

            case "ID":
                this.view.setSearchFields(false, false, true);
                break;
        }
    }

    /**
     * Searches and displays results for each mode
     */
    private void searchPois() {
        try {
            String selected = (String) this.view.getSearchModeComboBox().getSelectedItem();

            switch (selected) {
                case "GPS":
                    double lat = Double.parseDouble(view.getLatitude());
                    double lon = Double.parseDouble(view.getLongitude());

                    displayResults(this.poiManager.findAtPosition(lat, lon));
                    break;
                case "ID":
                    long id = Long.parseLong(this.view.getId());
                    Poi poi = this.poiManager.findById(id);

                    if (poi == null) {
                        displayResults(List.of());
                    } else {
                        displayResults(List.of(poi));
                    }
                    break;
                default:
                    throw new IllegalArgumentException("Invalid search mode");
            }
        } catch (Exception e) {
            this.view.showError(e.getMessage());
        }
    }

    /**
     * Displays results in GUI
     * @param results
     */
    public void displayResults(List<Poi> results) {
        this.view.clearTable();

        this.displayedPois = new ArrayList<>(results);

        for (var poi : results) {
            view.addTableRow(new Object[] {
                    poi.getId(),
                    poi.getName(),
                    String.format(Locale.ROOT, "%.5f",
                            poi.getLatitude() / 100_000d),
                    String.format(Locale.ROOT, "%.5f",
                            poi.getLongitude() / 100_000d),
                    poi.getCreatedTime(),
                    poi.getUpdatedTime(),
                    poi.getDescription(),
            });
        }
        this.view.setStatusJLabel("POI count: " + results.size());
    }

    /**
     * Deletes selected POI from POI manager
     */
    public void deleteSelected() {
        int row = this.view.getSelectedRow();

        if (row < 0) {
            this.view.showError("Select POI to delete first");
            return;
        }

        Poi poi = this.displayedPois.get(row);

        try {
            boolean deleted = this.poiManager.deletePoi(poi.getId());
            if (!deleted) {
                this.view.showError("Delete wasn't successful");
                return;
            }
            this.displayedPois.remove(row);
            displayResults(this.displayedPois);
        } catch (IOException e) {
            view.showError(e.getMessage());
        }
    }

    /**
     * AI DOKUMENTACIA 4.7
     * 
     * Opens form to add new POI
     */
    public void openAddForm() {
        JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(view.getMainPanel());
        AddPOIForm form = new AddPOIForm(owner);

        form.setTitle("Add POI");
        form.setModal(true);

        form.getClearButton().addActionListener(e -> form.clearFields());
        form.getGenerateButton().addActionListener(e -> this.openGenerateForm(form));

        form.getAddButton().addActionListener(e -> {
            try {
                String name = form.getPoiName();
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("Enter POI name");
                }

                double lat = Double.parseDouble(form.getLatitude());
                double lon = Double.parseDouble(form.getLongitude());

                if (!Double.isFinite(lat) || lat < -90 || lat > 90) {
                    throw new IllegalArgumentException(
                            "Latitude must be between -90 and 90");
                }

                if (!Double.isFinite(lon) || lon < -180 || lon > 180) {
                    throw new IllegalArgumentException(
                            "Longitude must be between -180 and 180");
                }

                boolean added = poiManager.addPoi(
                        name,
                        form.getDescription(),
                        lat,
                        lon
                );

                if (!added) {
                    JOptionPane.showMessageDialog(form, "Could not add POI");
                    return;
                }

                form.dispose();
                this.displayResults(List.of());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(form, "Enter valid coordinates");
            } catch (IllegalArgumentException | IOException ex) {
                JOptionPane.showMessageDialog(form, ex.getMessage());
            }
        });

        form.setVisible(true);
    }

    /**
     *
     * Opens generate form to generate random POIs
     * @param owner
     */
    private void openGenerateForm(AddPOIForm owner) {
        GeneratePOIForm form = new GeneratePOIForm(owner);

        form.setTitle("Generate POI");
        form.setModal(true);

        form.getClearButton().addActionListener(e -> form.clearFields());

        form.getGenerateButton().addActionListener(e -> {
            try {
                this.poiManager.generatePois(
                        Long.parseLong(form.getSeedTextField()),
                        Integer.parseInt(form.getCountJTextField()),
                        Double.parseDouble(form.getMinLatJTextField()),
                        Double.parseDouble(form.getMaxLatJTextField()),
                        Double.parseDouble(form.getMinLonJTextField()),
                        Double.parseDouble(form.getMaxLonJTextField())

                );
                form.dispose();
                owner.dispose();

            } catch (IllegalArgumentException | IOException error) {
                this.view.showError(error.getMessage());
            }
        });
        form.setVisible(true);
    }

    /**
     *
     * Opens edit form to edit existing POI
     */
    public void openEditForm() {
        int row = view.getSelectedRow();

        if (row < 0) {
            view.showError("Select POI to edit first");
            return;
        }

        int modelRow = view.getPoiTable().convertRowIndexToModel(row);
        Poi poi = displayedPois.get(modelRow);

        JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(view.getMainPanel());
        AddPOIForm form = new AddPOIForm(owner);

        form.setEditMode();
        form.setValues(
                poi.getName(),
                poi.getDescription(),
                poi.getLatitude() / 100_000d,
                poi.getLongitude() / 100_000d
        );
        form.setModal(true);

        form.getClearButton().addActionListener(e -> form.clearFields());

        form.getAddButton().addActionListener(e -> {
            try {
                String name = form.getPoiName();
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("Enter POI name");
                }

                double lat = Double.parseDouble(form.getLatitude());
                double lon = Double.parseDouble(form.getLongitude());

                if (!Double.isFinite(lat) || lat < -90 || lat > 90) {
                    throw new IllegalArgumentException(
                            "Latitude must be between -90 and 90");
                }

                if (!Double.isFinite(lon) || lon < -180 || lon > 180) {
                    throw new IllegalArgumentException(
                            "Longitude must be between -180 and 180");
                }

                boolean updated = poiManager.updatePoi(
                        poi.getId(),
                        name,
                        form.getDescription(),
                        lat,
                        lon
                );

                if (!updated) {
                    JOptionPane.showMessageDialog(form, "Could not update POI");
                    return;
                }

                form.dispose();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(form, "Enter valid coordinates");
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(form, ex.getMessage());
            } catch (IOException ex) {
                this.view.showError(ex.getMessage());
            }
        });

        form.setVisible(true);
    }

    /**
     * Opens file chooser to select CSV file to load into a tree
     */
    public void openCsv() {
        JFileChooser chooser = new JFileChooser();

        if (chooser.showOpenDialog(view.getMainPanel()) == JFileChooser.APPROVE_OPTION) {
            try {
                poiManager.loadFromCsv(chooser.getSelectedFile().getAbsolutePath());
            } catch (Exception e) {
                view.showError(e.getMessage());
            }
        }
    }

    /**
     * Opens file chooser to save current POI into a CSV file
     */
    public void saveCsv() {
        JFileChooser chooser = new JFileChooser();

        if (chooser.showSaveDialog(view.getMainPanel()) == JFileChooser.APPROVE_OPTION) {
            try {
                poiManager.saveToCsv(chooser.getSelectedFile().getAbsolutePath());
            } catch (Exception e) {
                view.showError(e.getMessage());
            }
        }
    }

    private void showIDData() {
        try {
            StringWriter writer = new StringWriter();

            this.poiManager.printIDData(writer);

            PrintDB printDB = new PrintDB("ID File", writer.toString());

            printDB.setVisible(true);
        } catch (IOException e) {
            this.view.showError(e.getMessage());
        }
    }

    private void showGPSData() {
        try {
            StringWriter writer = new StringWriter();

            this.poiManager.printGPSData(writer);

            PrintDB printDB = new PrintDB("GPS File", writer.toString());

            printDB.setVisible(true);
        } catch (IOException e) {
            this.view.showError(e.getMessage());
        }
    }
}
