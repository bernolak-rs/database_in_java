package tester;

import Database.IRecord;

import java.nio.ByteBuffer;
import java.util.BitSet;
import java.util.Objects;

/**
 * AI DOKUMENTACIA 3.2
 */
public class TestRecord implements IRecord<TestRecord> {

    private int id;
    private int value;

    public TestRecord() {}

    public TestRecord(int id, int value) {
        this.id = id;
        this.value = value;
    }

    public int getId() {
        return id;
    }

    public int getValue() {
        return value;
    }

    @Override
    public int getSize() {
        return 2 * Integer.BYTES;
    }

    @Override
    public byte[] getBytes() {
        return ByteBuffer.allocate(getSize())
            .putInt(id)
            .putInt(value)
            .array();
    }

    @Override
    public void fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes);
        if (bytes.length != getSize()) {
            throw new IllegalArgumentException("Invalid record size");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        this.id = buffer.getInt();
        this.value = buffer.getInt();
    }

    @Override
    public TestRecord newRecord() {
        return new TestRecord();
    }

    @Override
    public BitSet getHash() {
        return BitSet.valueOf(new long[] {Integer.toUnsignedLong(id)});
    }

    @Override
    public boolean keyEquals(TestRecord other) {
        return other != null && this.id == other.id;
    }

    @Override
    public String toString() {
        return "TestRecord{id=" + id + ", value=" + value + "}";
    }
}
