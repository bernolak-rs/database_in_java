package POIApp.model;

import java.io.*;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import Database.DynHashFile;

/**
 * PoiManager is a main model class used by application
 * Uses 2 instances of DynHashFile to manage POIs on disk
 * Manages operations on data
 */
public class PoiManager implements AutoCloseable {

    private final DynHashFile<GPSRecord> gpsFile;
    private final DynHashFile<IDRecord> idFile;

    private long nextId;

    /**
     * Creates PoiManager
     */
    private PoiManager(DynHashFile<GPSRecord> gpsFile, DynHashFile<IDRecord> idFile, long nextId) {
        this.gpsFile = gpsFile;
        this.idFile = idFile;
        this.nextId = nextId;
    }

    /**
     * AI DOKUMENTACIA 5.4
     * Creates a new GPS and ID dynamic hash files
     * with specified block capacities
     */
    public static PoiManager create(String gpsPath, String idPath,
                                    int gpsBlockCapacity, int idBlockCapacity) throws IOException {
        if (gpsBlockCapacity <= 0 || idBlockCapacity <= 0) {
            throw new IllegalArgumentException("Block capacities must be positive");
        }

        DynHashFile<GPSRecord> gpsFile = DynHashFile.create(
                gpsPath,
                gpsBlockCapacity,
                2 * Integer.SIZE,
                new GPSRecord()
        );

        try {
            DynHashFile<IDRecord> idFile = DynHashFile.create(
                    idPath,
                    idBlockCapacity,
                    Long.SIZE,
                    new IDRecord()
            );

            return new PoiManager(gpsFile, idFile, 1L);
        } catch (IOException | RuntimeException e) {
            closeOnFailure(e, gpsFile);
            throw e;
        }
    }

    /**
     * AI DOKUMENTACIA 5.4
     * Opens existing database
     */
    public static PoiManager open(String gpsPath, String idPath) throws IOException {
        DynHashFile<GPSRecord> gpsFile = null;
        DynHashFile<IDRecord> idFile = null;

        try {
            gpsFile = DynHashFile.open(gpsPath, new GPSRecord());
            idFile = DynHashFile.open(idPath, new IDRecord());

            long nextId = 1L;

            for (IDRecord record : idFile.getAllRecords()) {
                long id = record.getId();

                if (id == Long.MAX_VALUE) {
                    throw new IOException("No next ID available");
                }

                nextId = Math.max(nextId, id + 1);
            }

            return new PoiManager(gpsFile, idFile, nextId);
        } catch (IOException | RuntimeException e) {
            closeOnFailure(e, idFile, gpsFile);
            throw e;
        }
    }

    /**
     * AI DOKUMENTACIA 5.4
     * Closes resources after failed operation
     */
    private static void closeOnFailure(Exception cause, AutoCloseable... resources) {
        for (AutoCloseable resource : resources) {
            if (resource == null) {
                continue;
            }

            try {
                resource.close();
            } catch (Exception closeException) {
                cause.addSuppressed(closeException);
            }
        }
    }

    /**
     * AI DOKUMENTACIA 5.6
     * Finds all POIs matching parameters
     * @param lat latitude of a POI
     * @param lon longitude of a POI
     * @return List of POIs matching coordinates
     */
    public List<Poi> findAtPosition(double lat, double lon) throws IOException {
        if (lat < -90 || lat > 90) {
            throw new IllegalArgumentException("Latitude must be between -90 and 90");
        }

        if (lon < -180 || lon > 180) {
            throw new IllegalArgumentException("Longitude must be between -180 and 180");
        }

        int latitude = (int)Math.round(lat * 100_000d);
        int longitude = (int)Math.round(lon * 100_000d);

        GPSRecord record = this.gpsFile.find(
                new GPSRecord(latitude, longitude)
        );

        return record == null ? List.of() : record.getPois();
    }

    /**
     * Finds POI by ID
     * @return searched POI
     */
    public Poi findById(long id) throws IOException {
        IDRecord index = this.idFile.find(new IDRecord(id));

        if (index == null) {
            return null;
        }

        GPSRecord record = this.gpsFile.find(new GPSRecord(index.getLatitude(), index.getLongitude()));

        return record.find(id);
    }

    /**
     * AI DOKUMENTACIA 5.7
     * Creates POI and auto assigns ID, then inserts it into DB
     * @return true if insertion was completed successfully otherwise false
     */
     private boolean addPoi(String name, String desc, double lat, double lon, LocalDateTime created, LocalDateTime updated) throws IOException {
        if (lat < -90 || lat > 90) {
            throw new IllegalArgumentException("Invalid latitude");
        }

        if (lon < -180 || lon > 180) {
            throw new IllegalArgumentException("Invalid longitude");
        }

        if (nextId <= 0 || nextId == Long.MAX_VALUE) {
            throw new IllegalStateException("No next ID available");
        }

        Poi poi = new Poi(
                this.nextId,
                name,
                (int)Math.round(lat * 100_000d),
                (int)Math.round(lon * 100_000d),
                desc,
                created,
                updated
        );

        return this.addPoi(poi);
    }

    /**
     * Creates new POI with current timestamps
     * @return whether POI was added successfully
     */
    public boolean addPoi(String name, String desc, double lat, double lon) throws IOException {
        return this.addPoi(name, desc, lat, lon, LocalDateTime.now(), LocalDateTime.now());
    }

    /**
     * AI DOKUMENTACIA 5.7
     * Inserts POI into GPS and ID files
     * @return whether POI was added successfully
     */
    private boolean addPoi(Poi poi) throws IOException {
        long id = poi.getId();
        int latitude = poi.getLatitude();
        int longitude = poi.getLongitude();

        if (id <= 0 || id == Long.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid POI ID");
        }

        GPSRecord record = gpsFile.find(
                new GPSRecord(latitude, longitude)
        );

        boolean newPosition = record == null;

        if (newPosition) {
            record = new GPSRecord(latitude, longitude);
        }

        if (!record.insert(poi)) {
            return false;
        }

        IDRecord index = new IDRecord(id, latitude, longitude);

        if (!idFile.insert(index)) {
            return false;
        }

        try {
            boolean saved = newPosition
                    ? gpsFile.insert(record)
                    : gpsFile.update(record);

            if (!saved) {
                throw new IllegalStateException("Could not save GPSRecord");
            }

        } catch (IOException | RuntimeException e) {
            try {
                if (idFile.delete(index) == null) {
                    throw new IOException("Could not roll back inserted IDRecord");
                }
            } catch (IOException | RuntimeException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            throw e;
        }

        this.nextId = Math.max(this.nextId, id + 1);

        return true;
    }

    /**
     * AI DOKUMENTACIA 5.9
     * Updates already existing POI
     * @return true if update was completed successfully otherwise false
     */
    public boolean updatePoi(long id, String newName, String newDesc, double lat, double lon) throws IOException {
        if (lat < -90 || lat > 90) {
            throw new IllegalArgumentException("Latitude must be between -90 and 90");
        }
        if (lon < -180 || lon > 180) {
            throw new IllegalArgumentException("Longitude must be between -180 and 180");
        }
        
        int latitude = (int)Math.round(lat * 100_000d);
        int longitude = (int)Math.round(lon * 100_000d);
    
        GPSRecord record = this.gpsFile.find(new GPSRecord(latitude, longitude));

        if (record == null) {
            return false;
        }

        if (!record.update(id, newName, newDesc)) {
            return false;
        }

        return this.gpsFile.update(record);
    }

    /**
     * AI DOKUMENTACIA 5.10
     * Removes POI from GPS and ID files.
     * @return whether POI was deleted successfully
     */
    public boolean deletePoi(long id) throws IOException {
        IDRecord index = idFile.find(new IDRecord(id));
        if (index == null) {
            return false;
        }

        GPSRecord record = this.gpsFile.find(new GPSRecord(index.getLatitude(), index.getLongitude()));

        if (record == null || record.delete(id) == null) {
            throw new IllegalStateException("POI index is inconsistent");
        }

        if (this.idFile.delete(index) == null) {
            throw new IllegalStateException("Could not delete IDRecord");
        }

        try {
            boolean saved = record.isEmpty() ? gpsFile.delete(record) != null : gpsFile.update(record);

            if (!saved) {
                throw new IllegalStateException("Could not save GPSRecord");
            }
        } catch (IOException | RuntimeException e) {
            try {
                if (!this.idFile.insert(index)) {
                    throw new IOException("Could not restore IDRecord");
                }
            } catch (IOException | RuntimeException rollbackException) {
                e.addSuppressed(rollbackException);
            }
            throw e;
        }

        return true;
    }

    /**
     * Writes data to CSV file
     * @param path to CSV file
     * @throws IOException
     */
    public void saveToCsv(String path) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(path))) {
            writer.write("id;name;description;lat;lon;created_at;updated_at");
            writer.newLine();

            this.gpsFile.writeToCsv(writer, GPSRecord::poisToString);
        }
    }

    /**
     * Loads data from CSV and loads them into DB
     * @param path of loaded CSV
     * @throws IOException
     */
    public void loadFromCsv(String path) throws IOException {
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            reader.readLine();
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                try {
                    Poi poi = getPoi(line);

                    if (!this.addPoi(poi)) {
                        throw new IllegalArgumentException("Couldnt add POI from CSV: " + poi.toString());
                    }
                } catch (Exception e) {
                    throw new IOException("Couldnt load from CSV: " + e.getMessage(), e);
                }
            }
        }
    }

    /**
     * Creates POI according to line from CSV
     * @param line from CSV
     * @return POI with values from CSV line
     * @throws IOException
     */
    private static Poi getPoi(String line) throws IOException {
        String[] values = line.split(";", -1);

        return switch (values.length) {
            case 3 -> new Poi(
                        Long.parseLong(values[0]),
                        "",
                        (int)Math.round(Double.parseDouble(values[1]) * 100_000d),
                        (int)Math.round(Double.parseDouble(values[2]) * 100_000d),
                        "",
                        LocalDateTime.now(),
                        LocalDateTime.now()
            );

            case 7 -> new Poi(
                    Long.parseLong(values[0]),
                    values[1],
                    (int)Math.round(Double.parseDouble(values[3]) * 100_000d),
                    (int)Math.round(Double.parseDouble(values[4]) * 100_000d),
                    values[2],
                    LocalDateTime.parse(values[5]),
                    LocalDateTime.parse(values[6])
            );

            case 8 -> new Poi(
                    Long.parseLong(values[0]),
                    values[1],
                    (int)Math.round(Double.parseDouble(values[3]) * 100_000d),
                    (int)Math.round(Double.parseDouble(values[4]) * 100_000d),
                    values[2],
                    LocalDateTime.parse(values[6]),
                    LocalDateTime.parse(values[7])
            );
            default -> throw new IllegalArgumentException("Incorrect number of columns: " + values.length);
        };
    }

    /**
     * Generates random POIs according to parameters
     * @param seed for generation
     * @param count number of points to be generated
     * @param minLat minimal latitude of possible POIs
     * @param maxLat maximal latitude of possible POIs
     * @param minLon minimal longitude of possible POIs
     * @param maxLon maximal longitude of possible POIs
     */
    public void generatePois(long seed, long count, double minLat,
                             double maxLat, double minLon, double maxLon) throws IOException {
        Random random = new Random(seed);

        for (long i = 0; i < count; i++) {
            double lat = random.nextDouble(minLat, maxLat);
            double lon = random.nextDouble(minLon, maxLon);

            boolean addedPoi = this.addPoi(
                    "", "", lat, lon
            );
            if (!addedPoi)
                throw new IllegalArgumentException("Couldnt add POI");
        }
    }

    /**
     * AI DOKUMENTACIA 5.5
     * Closes both files and saves their metadata
     */
    @Override
    public void close() throws Exception {
        try (DynHashFile<IDRecord> resource = idFile) {
            gpsFile.close();
        }
    }

    /**
     * Print for testing and to check correctness of a DB structure
     * @param writer
     * @throws IOException
     */
    public void printGPSData(Writer writer) throws IOException {
        this.gpsFile.printAllData(writer);
    }

    /**
     * Print for testing and to check correctness of a DB structure
     * @param writer
     * @throws IOException
     */
    public void printIDData(Writer writer) throws IOException {
        this.idFile.printAllData(writer);
    }
}
