package POIApp.model;

import Database.IRecord;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.*;

/**
 * AI DOKUMENTACIA 5.3
 * Represents GPS index of the database
 * One GPS record can store up to 2 POI
 * Latitude and longiture are used as key
 */
public class GPSRecord implements IRecord<GPSRecord> {
    private int latitude;
    private int longitude;

    private boolean valid1;
    private boolean valid2;

    private Poi poi1;
    private Poi poi2;

    /**
     * Used for deserialization
     */
    public GPSRecord() {}

    public GPSRecord(int latitude, int longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public int getLatitude() {
        return latitude;
    }

    public int getLongitude() {
        return longitude;
    }

    /**
     * @return whether both POIs are valid
     */
    public boolean isFull() {
        return valid1 && valid2;
    }

    /**
     * @return whether both POIs are non valid
     */
    public boolean isEmpty() {
        return !valid1 && !valid2;
    }

    /**
     * @return number of valid POIs
     */
    public int getValidCount() {
        return (valid1 ? 1 : 0) + (valid2 ? 1 : 0);
    }

    /**
     * AI DOKUMENTACIA 5.6
     * @return List of valid POIs
     */
    public List<Poi> getPois() {
        List<Poi> result = new ArrayList<>(2);

        if (valid1) {
            result.add(poi1);
        }
        if (valid2) {
            result.add(poi2);
        }

        return result;
    }

    /**
     * @return number of bytes representing class GPSRecord
     */
    @Override
    public int getSize() {
        return 2 * Integer.BYTES + 2 * Byte.BYTES + 2 * Poi.getSize();
    }

    /**
     * AI DOKUMENTACIA 5.2
     * @return array of bytes representing GPS record
     * Invalid POI slots are filled with zero and valid are filled with one
     */
    @Override
    public byte[] getBytes() {
        ByteBuffer buffer = ByteBuffer.allocate(getSize());

        buffer.putInt(latitude);
        buffer.putInt(longitude);
        buffer.put((byte) (valid1 ? 1 : 0));
        buffer.put((byte) (valid2 ? 1 : 0));

        buffer.put(valid1 ? poi1.getBytes() : new byte[Poi.getSize()]);
        buffer.put(valid2 ? poi2.getBytes() : new byte[Poi.getSize()]);

        return buffer.array();
    }

    /**
     * AI DOKUMENTACIA 5.2
     * Deserializes GPS record from arrey of bytes
     * Only valis POIs are constructed
     */
    @Override
    public void fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes);

        if (bytes.length != getSize()) {
            throw new IllegalArgumentException("Invalid record size");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);

        this.latitude = buffer.getInt();
        this.longitude = buffer.getInt();
        this.valid1 = buffer.get() != 0;
        this.valid2 = buffer.get() != 0;

        byte[] poiBytes = new byte[Poi.getSize()];

        buffer.get(poiBytes);
        this.poi1 = valid1
                ? Poi.fromBytes(poiBytes, latitude, longitude)
                : null;

        buffer.get(poiBytes);
        this.poi2 = valid2
                ? Poi.fromBytes(poiBytes, latitude, longitude)
                : null;
    }

    /**
     * AI DOKUMENTACIA 5.2
     * Used for deserialization
     */
    @Override
    public GPSRecord newRecord() {
        return new GPSRecord();
    }

    /**
     * AI DOKUMENTACIA 5.2
     * @return hash made from coordinates
     * latitude and longitude bits are alternating to achieve better hashing
     */
    @Override
    public BitSet getHash() {
        BitSet hash = new BitSet(2 * Integer.SIZE);

        for (int i = 0; i < Integer.SIZE; i++) {
            hash.set(2 * i, ((latitude >>> i) & 1) != 0);
            hash.set(2 * i + 1, ((longitude >>> i) & 1) != 0);
        }

        return hash;
    }

    /**
     * @return true if GPS coordinates match
     */
    @Override
    public boolean keyEquals(GPSRecord other) {
        return this.latitude == other.latitude && this.longitude == other.longitude;
    }

    /**
     * Inserts a POI into the first available POI spot
     * @return whether it was inserted successfully
     */
    public boolean insert(Poi poi) {
        Objects.requireNonNull(poi);

        if (this.latitude != poi.getLatitude() || this.longitude != poi.getLongitude()) {
            return false;
        }

        if (find(poi.getId()) != null) {
            return false;
        }

        if (!valid1) {
            this.poi1 = poi;
            this.valid1 = true;
            return true;
        }

        if (!valid2) {
            this.poi2 = poi;
            this.valid2 = true;
            return true;
        }

        return false;
    }

    /**
     * Searches for POI with mathing ID on this coordinates
     * @return found POI
     */
    public Poi find(long id) {
        if (valid1 && poi1.getId() == id) {
            return poi1;
        }
        if (valid2 && poi2.getId() == id) {
            return poi2;
        }
        
        return null;
    }

    /**
     * Removes POI that matches ID on this GPS coordinates
     * @return deleted POI
     */
    public Poi delete(long id) {
        if (valid1 && poi1.getId() == id) {
            Poi deleted = this.poi1;
            this.poi1 = null;
            this.valid1 = false;

            return deleted;
        }
        if (valid2 && poi2.getId() == id) {
            Poi deleted = this.poi2;
            this.poi2 = null;
            this.valid2 = false;

            return deleted;
        }
        
        return null;
    }

    /**
     * AI DOKUMENTACIA 5.3
     * Updates name and description on POI, then sets updatedTime to current time
     * @return true if successful
     */
    public boolean update(long id, String name, String description) {
        Poi original = find(id);
        if (original == null) {
            return false;
        }

        Objects.requireNonNull(name);
        Objects.requireNonNull(description);

        Poi updated = new Poi(
                original.getId(),
                name,
                this.latitude,
                this.longitude,
                description,
                original.getCreatedTime(),
                LocalDateTime.now()
        );

        if (valid1 && poi1.getId() == id) {
            this.poi1 = updated;
        } else {
            this.poi2 = updated;
        }

        return true;
    }

    @Override
    public String toString() {
        String lat = String.format("%.5f", latitude / 100_000d);
        String lon = String.format("%.5f", longitude / 100_000d);

        return "GPSRecord{" +
                "latitude=" + lat +
                ", longitude=" + lon +
                ", valid1=" + valid1 +
                ", valid2=" + valid2 +
                ", poi1=" + poi1 +
                ", poi2=" + poi2 +
                '}';
    }

    /**
     * Builds string out of POIs at this coordinates
     * @return formated string where values are separated by semicolons for CSV
     */
     public String poisToString() {
        StringBuilder result = new StringBuilder();

        for (Poi poi : this.getPois()) {
            String lat = String.format(Locale.ROOT, "%.5f", poi.getLatitude() / 100_000d);
            String lon = String.format(Locale.ROOT, "%.5f", poi.getLongitude() / 100_000d);
            result.append(poi.getId()).append(';')
                    .append(poi.getName()).append(';')
                    .append(poi.getDescription()).append(';')
                    .append(lat).append(';')
                    .append(lon).append(';')
                    .append(poi.getCreatedTime()).append(';')
                    .append(poi.getUpdatedTime()).append(System.lineSeparator());
        }
        return result.toString();
    }
}
