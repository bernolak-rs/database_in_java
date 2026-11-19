package Database;

import Database.Trie.ExternalNode;
import Database.Trie.InternalNode;
import Database.Trie.TrieNode;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.BitSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;


public class DynHashFile<T extends IRecord<T>> {
    private static final long NO_ADDRESS = -1L;

    private TrieNode trieRoot;
    private RandomAccessFile file;
    private int blockCapacity;
    private final int hashBitCount;
    private int blockSize;
    private T prototype;

    public DynHashFile(String filePath, int blockCapacity, int hashBitCount, T prototype) throws IOException {
        Objects.requireNonNull(filePath, "File path cannot be null");
        Objects.requireNonNull(prototype, "Prototype cannot be null");

        if (blockCapacity <= 0) {
            throw new IllegalArgumentException(
                "Block capacity must be positive"
            );

        }
        if (hashBitCount <= 0) {
            throw new IllegalArgumentException("Hash bit count must be positive");
        }

        this.blockCapacity = blockCapacity;
        this.hashBitCount = hashBitCount;
        this.prototype = prototype;
        this.blockSize = new Block<>(blockCapacity, prototype).getSize();
        this.trieRoot = new ExternalNode(NO_ADDRESS);

        this.file = new RandomAccessFile(filePath, "rw");
    }

    public boolean insert(T record) throws IOException {
        Objects.requireNonNull(record);

        BitSet hash = record.getHash();

        TrieNode node = trieRoot;
        InternalNode parent = null;
        int depth = 0;

        while (true) {
            if (node instanceof InternalNode internal) {
                parent = internal;
                node = hash.get(depth) ? internal.getRight() : internal.getLeft();
                depth++;
                continue;
            }

            ExternalNode leaf = (ExternalNode) node;

            Block<T> block = leaf.getAddress() == NO_ADDRESS ? new Block<>(blockCapacity, prototype) : readBlock(leaf.getAddress());

            if (block.find(record) != null) {
                return false;
            }

            if (!block.isFull()) {
                block.insert(record);

                long address = leaf.getAddress();

                if (address == NO_ADDRESS) {
                    address = this.allocateBlock();
                }

                writeBlock(address, block);

                leaf.setAddress(address);
                leaf.setRecordCount(block.getValidCount());
                return true;
            }
            
            if (depth >= hashBitCount) {
                throw new IllegalStateException("Hash bits are full");
            }

            InternalNode replacement = splitBlock(leaf, block, depth);

            if (parent == null) {
                trieRoot = replacement;
            } else if (parent.getLeft() == leaf) {
                parent.setLeft(replacement);
            } else {
                parent.setRight(replacement);
            }
            node = replacement;
        }
    }

    public T find(T key) throws IOException {
        Objects.requireNonNull(key);

        BitSet hash = key.getHash();
        ExternalNode leaf = findExternalNode(hash);

        if (leaf.getAddress() == NO_ADDRESS) {
            return null;
        }

        Block<T> block = readBlock(leaf.getAddress());
        return block.find(key);
    }

    private ExternalNode findExternalNode(BitSet hash) {
        TrieNode node = trieRoot;
        int depth = 0;

        while (node instanceof InternalNode internal) {
            if (depth >= hashBitCount) {
                throw new IllegalStateException("Ran out of hash bit count");
            }
            node = hash.get(depth) ? internal.getRight() : internal.getLeft();
            depth++;
        }
        return (ExternalNode) node;
    }

    private Block<T> readBlock(long address) throws IOException {
        if (address < 0 || address % blockSize != 0) {
            throw new IllegalArgumentException(
                "Invalid block address: " + address
            );
        }

        byte[] bytes = new byte[blockSize];

        file.seek(address);
        file.readFully(bytes);

        Block<T> block = new Block<>(blockCapacity, prototype);
        block.fromBytes(bytes);

        return block;
    }

    private void writeBlock(long address, Block<T> block) throws IOException {
        Objects.requireNonNull(block);

        if (address < 0) {
            throw new IllegalStateException("Invalid address");
        }

        file.seek(address);
        file.write(block.getBytes());
    }

    private long allocateBlock() throws IOException {
        long address = file.length();
        file.setLength(address + blockSize);
        return address;
    }

    private InternalNode splitBlock(ExternalNode leaf, Block<T> original, int depth) throws IOException {
        if (leaf.getAddress() == NO_ADDRESS) {
            throw new IllegalStateException("Cannot split unallocated block");
        }

        if (!original.isFull()) {
            throw new IllegalStateException("Only full blocks can be split");
        }

        Block<T> leftBlock = new Block<>(blockCapacity, prototype);
        Block<T> rightBlock = new Block<>(blockCapacity, prototype);

        for (T record : original.getRecords()) {
            if (record.getHash().get(depth)) {
                rightBlock.insert(record);
            } else {
                leftBlock.insert(record);
            }
        }
        long leftAddress = NO_ADDRESS;
        long rightAddress = NO_ADDRESS;

        if (!leftBlock.isEmpty()) {
            leftAddress = leaf.getAddress();
        }

        if (!rightBlock.isEmpty()) {
            rightAddress = leftBlock.isEmpty() ? leaf.getAddress() : allocateBlock();
        }

        if (leftAddress != NO_ADDRESS) {
            writeBlock(leftAddress, leftBlock);
        }

        if (rightAddress != NO_ADDRESS) {
            writeBlock(rightAddress, rightBlock);
        }

        ExternalNode leftLeaf = new ExternalNode(leftAddress);
        leftLeaf.setRecordCount(leftBlock.getValidCount());

        ExternalNode rightLeaf = new ExternalNode(rightAddress);
        rightLeaf.setRecordCount(rightBlock.getValidCount());

        return new InternalNode(leftLeaf, rightLeaf);
    }

    public void close() throws IOException {
        this.file.close();
    }

    public List<T> getAllRecords() throws IOException {
        List<T> records = new LinkedList<>();

        for (long address = 0; address < this.file.length(); address += blockSize) {
            Block<T> block = readBlock(address);

            for (int i = 0; i < block.getValidCount(); i++) {
                records.add(block.getRecord(i));
            }
        }
        return records;
    }

    public String getAllRecordJSON() throws IOException {
        StringBuilder sb = new StringBuilder();
        long fileSize = file.length();

        sb.append("""
            {
                "blockCapacity": %d,
                "blockSize": %d,
                "fileSize": %d,
                "blocks": [
            """.formatted(blockCapacity, blockSize, fileSize));

        for (long address = 0; address < fileSize; address += blockSize) {
            Block<T> block = readBlock(address);

            if (address > 0) {
                sb.append(",\n");
            }

            sb.append("""
                {
                    "address": %d,
                    "validCount": %d,
                    "records": [
                """.formatted(address, block.getValidCount()));

            for (int i = 0; i < block.getValidCount(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }

                appendJsonString(sb, block.getRecord(i).toString());
            }

            sb.append("]\n}");
        }

        sb.append("\n  ]\n}");

        return sb.toString();
    }

    private static void appendJsonString(StringBuilder sb, String value) {
        if (value == null) {
            sb.append("null");
            return;
        }

        sb.append('"');

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");

                default -> {
                    if (c < 0x20 || Character.isSurrogate(c)) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }

        sb.append('"');
    }
}
