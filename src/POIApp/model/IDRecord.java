package POIApp.model;

import Database.IRecord;

import java.nio.ByteBuffer;
import java.util.BitSet;
import java.util.Locale;
import java.util.Objects;

/**
 * Represents ID index that allows searching by ID and maps by GPS coordinates to GPSRecord
 * ID is used as a key
 */
public class IDRecord implements IRecord<IDRecord> {
    private long id;
    private int latitude;
    private int longitude;

    /**
     * Used for deserialization
     */
    public IDRecord() {}

    /**
     * Used for searching by key
     */
    public IDRecord(long id) {
        this.id = id;
    }

    public IDRecord(long id, int latitude, int longitude) {
        this.id = id;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public long getId() {
        return id;
    }

    public int getLatitude() {
        return latitude;
    }

    public int getLongitude() {
        return longitude;
    }

    /**
     * @return as a number of bytes used by IDRecord class
     */
    @Override
    public int getSize() {
        return Long.BYTES + 2 * Integer.BYTES;
    }

    /**
     * @return serializes IDRecord class into array of bytes
     */
    @Override
    public byte[] getBytes() {
        return ByteBuffer.allocate(this.getSize()).putLong(id).putInt(latitude).putInt(longitude).array();
    }

    /**
     * Deserializes array of bytes and initiates class attributes
     */
    @Override
    public void fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes);
        if (bytes.length != getSize()) {
            throw new IllegalArgumentException("Invalid record size");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        this.id = buffer.getLong();
        this.latitude = buffer.getInt();
        this.longitude = buffer.getInt();
    }

    @Override
    public IDRecord newRecord() {
        return new IDRecord();
    }

    /**
     * Returns binary representation of POI ID
     */
    @Override
    public BitSet getHash() {
        return BitSet.valueOf(new long[]{this.id});
    }

    /**
     * Compares ID keys
     */
    @Override
    public boolean keyEquals(IDRecord other) {
        return this.id == other.id;
    }

    @Override
    public String toString() {
        String lat = String.format(Locale.ROOT, "%.5f", this.getLatitude() / 100_000d);
        String lon = String.format(Locale.ROOT, "%.5f", this.getLongitude() / 100_000d);

        return "IDRecord{" +
                "id=" + id +
                ", latitude=" + lat +
                ", longitude=" + lon +
                '}';
    }
}
