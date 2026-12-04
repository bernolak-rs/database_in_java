package POIApp.model;

import Database.IRecord;

import java.nio.ByteBuffer;
import java.util.BitSet;
import java.util.Locale;
import java.util.Objects;

public class IDRecord implements IRecord<IDRecord> {
    private long id;
    private long latitude;
    private long longitude;

    public IDRecord() {}

    public IDRecord(long id) {
        this.id = id;
    }

    public IDRecord(long id, long latitude, long longitude) {
        this.id = id;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public long getId() {
        return id;
    }

    public long getLatitude() {
        return latitude;
    }

    public long getLongitude() {
        return longitude;
    }

    @Override
    public int getSize() {
        return 3 * Long.BYTES;
    }

    @Override
    public byte[] getBytes() {
        return ByteBuffer.allocate(this.getSize()).putLong(id).putLong(latitude).putLong(longitude).array();
    }

    @Override
    public void fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes);
        if (bytes.length != getSize()) {
            throw new IllegalArgumentException("Invalid record size");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        this.id = buffer.getLong();
        this.latitude = buffer.getLong();
        this.longitude = buffer.getLong();
    }

    @Override
    public IDRecord newRecord() {
        return new IDRecord();
    }

    @Override
    public BitSet getHash() {
        return BitSet.valueOf(new long[]{this.id});
    }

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
