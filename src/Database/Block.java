package Database;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Objects;

public class Block<T extends IRecord<T>> {
    private int validCount;
    private T[] records;
    private int capacity;
    private int recordSize;
    private T prototype;

    public Block(int capacity, T prototype) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity cannot be non positive");
        }

        this.capacity = capacity;
        this.validCount = 0;
        this.records = (T[]) new IRecord[capacity];
        this.prototype = Objects.requireNonNull(prototype);
        this.recordSize = prototype.getSize();
    }

    public int getValidCount() {
        return validCount;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isFull() {
        return validCount == capacity;
    }

    public boolean isEmpty() {
        return validCount == 0;
    }

    public int getSize() {
        return Math.addExact(
            Integer.BYTES,
            Math.multiplyExact(capacity, recordSize)
        );
    }

    public T getRecord(int index) {
        Objects.checkIndex(index, validCount);
        return records[index];
    }

    public T[] getRecords() {
        return records;
    }

    public boolean insert(T record) {
        Objects.requireNonNull(record);
        if (this.find(record) != null)
            return false;

        if (this.isFull())
            return false;

        this.records[this.validCount++] = record;
        return true; 
    }

    public T find(T key) {
        Objects.requireNonNull(key);

        for (int i = 0; i < this.validCount; i++) {
            if (this.records[i].keyEquals(key)) {
                return this.records[i];
            }
        }

        return null;
    }

    public byte[] getBytes() {
        ByteBuffer buffer = ByteBuffer.allocate(this.getSize());

        buffer.putInt(validCount);

        for (int i = 0; i < validCount; i++) {
            byte[] recordBytes = records[i].getBytes();

            if (recordBytes.length != recordSize) {
                throw new IllegalStateException("Expected: " + recordSize + " , received: " + recordBytes.length);
            }
            buffer.put(recordBytes);
        }
        return buffer.array();
    }

    public void fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes);

        if (bytes.length != getSize()) {
            throw new IllegalArgumentException("Invalid block size");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);

        int loadedCount = buffer.getInt();

        if (loadedCount < 0 || loadedCount > capacity) {
            throw new IllegalArgumentException("Invalid record count");
        }

        for (int i = 0; i < loadedCount; i++) {
            byte[] recordBytes = new byte[recordSize];
            buffer.get(recordBytes);

            T record = prototype.newRecord();
            record.fromBytes(recordBytes);

            records[i] = record;
        }

        Arrays.fill(records, loadedCount, capacity, null);
    
        this.validCount = loadedCount;
    }
}
