package Database;

import java.util.BitSet;

public interface IRecord<T> {
    public int getSize();
    public byte[] getBytes();
    public void fromBytes(byte[] bytes);

    public T newRecord();
    public BitSet getHash();
    public boolean keyEquals(T other);

    public String toString();
}
