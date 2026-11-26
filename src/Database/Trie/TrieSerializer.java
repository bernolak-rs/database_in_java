package Database.Trie;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

public final class TrieSerializer {
    private TrieSerializer() {}

    public static void write(DataOutput output, TrieNode node)
            throws IOException {
        if (node instanceof InternalNode internal) {
            output.writeByte(0);
            write(output, internal.getLeft());
            write(output, internal.getRight());
        } else {
            ExternalNode leaf = (ExternalNode) node;

            output.writeByte(1);
            output.writeLong(leaf.getAddress());
            output.writeLong(leaf.getRecordCount());
        }
    }

    public static TrieNode read(DataInput input) throws IOException {
        return switch (input.readByte()) {
            case 0 -> new InternalNode(
                    null,
                    read(input),
                    read(input)
            );

            case 1 -> {
                ExternalNode leaf = new ExternalNode(input.readLong());
                leaf.setRecordCount(input.readLong());
                yield leaf;
            }

            default -> throw new IOException("Unknown trie node type");
        };
    }
}