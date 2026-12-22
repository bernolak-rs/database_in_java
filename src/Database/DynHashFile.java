package Database;

import Database.Metadata.Metadata;
import Database.Metadata.MetadataManager;
import Database.Trie.ExternalNode;
import Database.Trie.InternalNode;
import Database.Trie.TrieNode;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.Writer;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Dynamic hash file implementation with binary trie that manages blocks.
 * Database is persistant due to metadata and trie being stored in file on db close
 * 
 * @param <T> fixed size record type stored in database
 * 
 * AI DOKUMENTACIA 2.1, 2.3. 2.6, 4.8
 */
public class DynHashFile<T extends IRecord<T>> implements AutoCloseable {
    private static final long NO_ADDRESS = -1L;

    private TrieNode trieRoot;
    private final RandomAccessFile file;
    private final int blockCapacity;
    private final int hashBitCount;
    private final int blockSize;
    private final T prototype;
    private final BitSet freeBlocks;

    private final MetadataManager metadataManager;
    private boolean closed;

    /**
     * Constructs dynamic hash file from supplied Trie and free blocks
     * 
     * AI DOKUMENTACIA 2.7
     */
    private DynHashFile(String filePath, int blockCapacity, int hashBitCount, T prototype, TrieNode trieRoot, BitSet freeBlocks) throws IOException {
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

        this.trieRoot = trieRoot;
        this.freeBlocks = freeBlocks;
        this.metadataManager = new MetadataManager(Path.of(filePath + ".meta"));

        this.file = new RandomAccessFile(filePath, "rw");
    }

    /**
     * Creates new database
     *
     * AI DOKUMENTACIA 4.11
     */
    public static <T extends IRecord<T>> DynHashFile<T> create(
            String filePath, 
            int blockCapacity, 
            int hashBitCount, 
            T prototype
    ) throws IOException {
        Path dataPath = Path.of(filePath);
        Path metadataPath = Path.of(filePath + ".meta");

        if (Files.exists(dataPath) || Files.exists(metadataPath)) {
            throw new FileAlreadyExistsException("Database already exists: " + filePath);
        }

        return new DynHashFile<>(
                filePath,
                blockCapacity,
                hashBitCount,
                prototype,
                new ExternalNode(NO_ADDRESS),
                new BitSet()
        );
    }

    /**
     * Opens and restores database from metadata
     *
     * AI DOKUMENTACIA 4.11
     */
    public static <T extends IRecord<T>> DynHashFile<T> open(
            String filePath,
            T prototype
    ) throws IOException {
        Metadata metadata = new MetadataManager(Path.of(filePath + ".meta")).load();

        long fileLength = Files.size(Path.of(filePath));

        if (fileLength != metadata.fileLength()) {
            throw new IOException("Data file length does not match metadata");
        }

        int blockSize = new Block<>(metadata.blockCapacity(), prototype).getSize();

        if (blockSize != metadata.blockSize()) {
            throw new IOException("Record size does not match metadata");
        }

        return new DynHashFile<>(
                filePath,
                metadata.blockCapacity(),
                metadata.hashBitCount(),
                prototype,
                metadata.trieRoot(),
                metadata.freeBlocks()
        );
    }

    /**
     * Inserts a record, splitting full blocks until space it finds free space
     * @return true if inserted, false if the key already exists
     * 
     * AI DOKUMENTACIA 2.8
     */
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

    /**
     * Removes a record and returns it
     * Merges siblings if possible and deallocates free trailing blocks
     * @return removed record or null if key wasnt found
     * 
     * AI DOKUMENTACIA 4.2, 4.3
     */
    public T delete(T key) throws IOException {
        Objects.requireNonNull(key);

        ExternalNode leaf = this.findExternalNode(key.getHash());

        if (leaf.getAddress() == NO_ADDRESS) {
            return null;
        }

        Block<T> block = this.readBlock(leaf.getAddress());
        T deleted = block.delete(key);

        if (deleted == null) {
            return null;
        }

        if (block.isEmpty()) {
            freeBlock(leaf.getAddress());
            leaf.setAddress(NO_ADDRESS);
        }

        leaf.setRecordCount(block.getValidCount());

        this.mergeBlocks(leaf, block);

        if (leaf.getAddress() != NO_ADDRESS) {
            writeBlock(leaf.getAddress(), block);
        }

        this.trimFreeBlocks();

        return deleted;
    }

    /**
     * Finds a record and returns it
     * Searches through trie for address and sequentially looks for a record in block
     * @return record T
     * 
     * AI DOKUMENTACIA 2.9, 2.10
     */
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

    /**
     * Updates record without changing the key
     * @return whether update passed successfully
     *
     * AI DOKUMENTACIA 5.7, 5.8
     */
    public boolean update(T record) throws IOException {
        Objects.requireNonNull(record);

        BitSet hash = record.getHash();
        ExternalNode leaf = findExternalNode(hash);

        if (leaf.getAddress() == NO_ADDRESS) {
            return false;
        }

        Block<T> block = readBlock(leaf.getAddress());

        if (!block.update(record)) {
            return false;
        }

        this.writeBlock(leaf.getAddress(), block);
        return true;
    }

    /**
     * Traverses trie and finds external node containing address
     * @return node with address
     * 
     * AI DOKUMENTACIA 2.10
     */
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

    /**
     * Reads and deserializes block at given address offset
     * @return block at the address
     * 
     * AI DOKUMENTACIA 2.10
     */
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

    /**
     * Serializes block and writes it at the given address offset
     */
    private void writeBlock(long address, Block<T> block) throws IOException {
        Objects.requireNonNull(block);

        if (address < 0) {
            throw new IllegalStateException("Invalid address");
        }

        file.seek(address);
        file.write(block.getBytes());
    }

    /**
     * Either return lowest free block address or extends file 
     * and returns new address
     * 
     *  AI DOKUMENTACIA 4.1
     * @return byte offset of the allocated block
     * @throws IOException
     */
    private long allocateBlock() throws IOException {
        int index = freeBlocks.nextSetBit(0);

        if (index >= 0) {
            freeBlocks.clear(index);
            return (long) index * blockSize;
        }

        long address = file.length();
        file.setLength(address + blockSize);
        return address;
    }

    /**
     * Deallocates free blocks at the end of a file
     * 
     * AI DOKUMENTACIA 4.5
     */
    private void trimFreeBlocks() throws IOException {
        int blockCount = Math.toIntExact(file.length() / blockSize);
        int newBlockCount = blockCount;

        while (newBlockCount > 0
                && freeBlocks.get(newBlockCount - 1)) {
            newBlockCount--;
        }

        if (newBlockCount == blockCount) {
            return;
        }

        long newLength = (long) newBlockCount * blockSize;
        file.setLength(newLength);

        freeBlocks.clear(newBlockCount, blockCount);
    }

    /**
     * Marks block as available for future use
     * 
     * AI DOKUMENTACIA 4.1
     */
    private void freeBlock(long address) throws IOException {
        if (address < 0 
                || address % blockSize != 0 
                || address >= file.length()) {
            throw new IllegalArgumentException("Invalid block address: " + address);
        }

        int index = Math.toIntExact(address / blockSize);

        if (freeBlocks.get(index)) {
            throw new IllegalStateException("Block is already free");
        }
        freeBlocks.set(index);
    }

    /**
     * Splits full block using next hash bit and creates two children - leafs
     * 
     * AI DOKUMENTACIA 2.11
     */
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

        return new InternalNode(leaf.getParent(), leftLeaf, rightLeaf);
    }

    /**
     * Merges sibling leaves if merging condition is met
     * AI DOKUMENTACIA 4.2
     */
    private void mergeBlocks(ExternalNode leaf, Block<T> block) throws IOException {
        final double mergeCondition = 0.5d;

        while (leaf.getParent() != null) {
            InternalNode parent = leaf.getParent();

            TrieNode siblingNode = parent.getLeft() == leaf ? parent.getRight() : parent.getLeft();

            if (!(siblingNode instanceof ExternalNode sibling)) {
                break;
            }

            long combinedCount = block.getValidCount() + sibling.getRecordCount();
            boolean hasEmptyLeaf = block.isEmpty() || sibling.getRecordCount() == 0;

            if (!hasEmptyLeaf && combinedCount > blockCapacity * mergeCondition) {
                break;
            }

            long leafAddress = leaf.getAddress();
            long siblingAddress = sibling.getAddress();

            if (siblingAddress != NO_ADDRESS) {
                Block<T> siblingBlock = readBlock(siblingAddress);

                for (int i = 0; i < siblingBlock.getValidCount(); i++) {
                    if (!block.insert(siblingBlock.getRecord(i))) {
                        throw new IllegalStateException("Insert failed on merge");
                    }
                }
            }
            
            long mergedAddress;

            if (leafAddress == NO_ADDRESS) {
                mergedAddress = siblingAddress;
            } else if (siblingAddress == NO_ADDRESS) {
                mergedAddress = leafAddress;
            } else {
                mergedAddress = Math.min(leafAddress, siblingAddress);
            }

            InternalNode grandparent = parent.getParent();

            leaf.setAddress(mergedAddress);
            leaf.setRecordCount(block.getValidCount());

            if (grandparent == null) {
                trieRoot = leaf;
                leaf.setParent(null);
            } else {
                grandparent.replaceChild(parent, leaf);
            }

            if (leafAddress != NO_ADDRESS && leafAddress != mergedAddress) {
                freeBlock(leafAddress);
            }

            if (siblingAddress != NO_ADDRESS && siblingAddress != mergedAddress) {
                freeBlock(siblingAddress);
            }
        }
    }

    /**
     * Saves metadata and closes data file
     */
    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }

        try (RandomAccessFile resource = file) {
            saveMetadata();
        } finally {
            closed = true;
        }
    }

    /**
     * Syncs data to disk and saves metadata to disk 
     */
    private void saveMetadata() throws IOException {
        file.getFD().sync();

        metadataManager.save(new Metadata(
                blockCapacity,
                blockSize,
                hashBitCount,
                file.length(),
                freeBlocks,
                trieRoot
        ));
    }

    /**
     * Returns all valid records
     * 
     * AI DOKUMENTACIA 4.1
     */
    public List<T> getAllRecords() throws IOException {
        List<T> records = new LinkedList<>();

        long fileLength = this.file.length();

        for (long address = 0; address < fileLength; address += blockSize) {
            int index = Math.toIntExact(address / blockSize);

            if (freeBlocks.get(index)) {
                continue;
            }
            
            Block<T> block = readBlock(address);

            for (int i = 0; i < block.getValidCount(); i++) {
                records.add(block.getRecord(i));
            }
        }
        return records;
    }

    /**
     * Writes sequential diagnostic data dump for testing
     * 
     * AI DOKUMENTACIA 3.1, 4.4
     */
    public void printAllData(Writer writer) throws IOException {
        Objects.requireNonNull(writer);

        String nl = System.lineSeparator();
        long fileLength = file.length();
        long totalRecords = 0;

        writer.write("=== DynHashFile ===" + nl);
        writer.write("Velkost suboru: " + fileLength + " B" + nl);
        writer.write("Velkost bloku: " + blockSize + " B" + nl);
        writer.write("Kapacita bloku: " + blockCapacity + nl);

        for (long address = 0; address < fileLength; address += blockSize) {
            int index = Math.toIntExact(address / blockSize);

            writer.write(nl + "Blok na adrese " + address + nl);

            if (freeBlocks.get(index)) {
                writer.write("<volny blok>" + nl);
                continue;
            }

            Block<T> block = readBlock(address);
            totalRecords += block.getValidCount();

            writer.write(block.toString());
        }

        writer.write(nl + "Pocet zaznamov spolu: " + totalRecords + nl);
        writer.flush();
    }

    /**
     * Uses writer to write and format DB entries into CSV
     */
    public void writeToCsv(Writer writer, Function<T, String> recordToString) throws IOException {
        Objects.requireNonNull(writer);

        long fileLength = file.length();
        for (long address = 0; address < fileLength; address += blockSize) {
            int index = Math.toIntExact(address / blockSize);

            if (freeBlocks.get(index)) {
                continue;
            }

            Block<T> block = readBlock(address);

            for (int i = 0; i < block.getValidCount(); i++) {
                writer.write(recordToString.apply(block.getRecord(i)));
            }
        }
        writer.flush();
    }
}
