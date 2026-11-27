package Database.Metadata;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.Objects;

import Database.Trie.TrieNode;
import Database.Trie.TrieSerializer;

/**
 * AI DOKUMENTACIA 4.9, 4.10
 */
public class MetadataManager {
    private static final int METADATA_MAGIC = 0x44484631;
    private static final int VERSION = 1;

    private final Path metadataPath;

    public MetadataManager(Path metadataPath) {
        this.metadataPath = Objects.requireNonNull(metadataPath);
    }

    /**
     * AI DOKUMENTACIA 4.10
     */
    public void save(Metadata metadata) throws IOException {
        try (DataOutputStream output = new DataOutputStream(
                new BufferedOutputStream(
                        Files.newOutputStream(metadataPath)))) {

            output.writeInt(METADATA_MAGIC);
            output.writeInt(VERSION);

            output.writeInt(metadata.blockCapacity());
            output.writeInt(metadata.blockSize());
            output.writeInt(metadata.hashBitCount());
            output.writeLong(metadata.fileLength());

            byte[] freeBlocks = metadata.freeBlocks().toByteArray();
            output.writeInt(freeBlocks.length);
            output.write(freeBlocks);

            TrieSerializer.write(output, metadata.trieRoot());
        }
    }

    /**
     * AI DOKUMENTACIA 4.10
     */
    public Metadata load() throws IOException {
        try (DataInputStream input = new DataInputStream(
                new BufferedInputStream(
                        Files.newInputStream(metadataPath)))) {

            if (input.readInt() != METADATA_MAGIC) {
                throw new IOException("Invalid metadata file");
            }

            if (input.readInt() != VERSION) {
                throw new IOException("Unsupported metadata version");
            }

            int blockCapacity = input.readInt();
            int blockSize = input.readInt();
            int hashBitCount = input.readInt();
            long fileLength = input.readLong();

            byte[] freeBytes = new byte[input.readInt()];
            input.readFully(freeBytes);

            BitSet freeBlocks = BitSet.valueOf(freeBytes);
            TrieNode trieRoot = TrieSerializer.read(input);

            return new Metadata(
                    blockCapacity,
                    blockSize,
                    hashBitCount,
                    fileLength,
                    freeBlocks,
                    trieRoot
            );
        }
    }
}
