package POIApp.model;

import Database.IRecord;
import com.sun.source.doctree.BlockTagTree;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.*;

/**
 * AI DOKUMENTACIA 5.3
 */
public class GPSRecord implements IRecord<GPSRecord> {
    private long latitude;
    private long longitude;

    private boolean valid1;
    private boolean valid2;

    private Poi poi1;
    private Poi poi2;

    public GPSRecord() {}

    public GPSRecord(long latitude, long longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public long getLatitude() {
        return latitude;
    }

    public long getLongitude() {
        return longitude;
    }

    public boolean isFull() {
        return valid1 && valid2;
    }

    public boolean isEmpty() {
        return !valid1 && !valid2;
    }

    public int getValidCount() {
        return (valid1 ? 1 : 0) + (valid2 ? 1 : 0);
    }

    /**
     * AI DOKUMENTACIA 5.6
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

    @Override
    public int getSize() {
        return 2 * Long.BYTES + 2 * Byte.BYTES + 2 * Poi.getSize();
    }

    /**
     * AI DOKUMENTACIA 5.2
     */
    @Override
    public byte[] getBytes() {
        ByteBuffer buffer = ByteBuffer.allocate(getSize());

        buffer.putLong(latitude);
        buffer.putLong(longitude);
        buffer.put((byte) (valid1 ? 1 : 0));
        buffer.put((byte) (valid2 ? 1 : 0));

        buffer.put(valid1 ? poi1.getBytes() : new byte[Poi.getSize()]);
        buffer.put(valid2 ? poi2.getBytes() : new byte[Poi.getSize()]);

        return buffer.array();
    }

    /**
     * AI DOKUMENTACIA 5.2
     */
    @Override
    public void fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes);

        if (bytes.length != getSize()) {
            throw new IllegalArgumentException("Invalid record size");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);

        this.latitude = buffer.getLong();
        this.longitude = buffer.getLong();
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
     */
    @Override
    public GPSRecord newRecord() {
        return new GPSRecord();
    }

    /**
     * AI DOKUMENTACIA 5.2
     */
    @Override
    public BitSet getHash() {
        BitSet hash = new BitSet(2 * Long.SIZE);

        for (int i = 0; i < Long.SIZE; i++) {
            hash.set(2 * i, ((latitude >>> i) & 1L) != 0);
            hash.set(2 * i + 1, ((longitude >>> i) & 1L) != 0);
        }

        return hash;
    }

    @Override
    public boolean keyEquals(GPSRecord other) {
        return this.latitude == other.latitude && this.longitude == other.longitude;
    }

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

    public Poi find(long id) {
        if (valid1 && poi1.getId() == id) {
            return poi1;
        }
        if (valid2 && poi2.getId() == id) {
            return poi2;
        }
        
        return null;
    }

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
     * @return formated string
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
