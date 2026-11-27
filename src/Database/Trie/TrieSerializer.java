package Database.Trie;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.LinkedList;

/**
 * AI DOKUMENTACIA 4.10
 */
public final class TrieSerializer {
    private TrieSerializer() {}

    /**
     * AI DOKUMENTACIA 4.13
     */ 
    public static void write(DataOutput output, TrieNode node) throws IOException {
        LinkedList<TrieNode> stack = new LinkedList<>();
        stack.addFirst(node);

        while (!stack.isEmpty()) {
            TrieNode current = stack.removeFirst();            
            
            if (current instanceof InternalNode internal) {
                output.writeByte(0);
                stack.addFirst(internal.getRight());
                stack.addFirst(internal.getLeft());
            } else {
                ExternalNode leaf = (ExternalNode) current;

                output.writeByte(1);
                output.writeLong(leaf.getAddress());
                output.writeLong(leaf.getRecordCount());
            }
        }
    }

    /**
     * AI DOKUMENTACIA 4.13
     */ 
    public static TrieNode read(DataInput input) throws IOException {
        class ReadFrame {
            private TrieNode left;
        }

        LinkedList<ReadFrame> stack = new LinkedList<>();

        while (true) {
            TrieNode current;

            switch (input.readByte()) {
                case 0 -> {
                    stack.addFirst(new ReadFrame());
                    continue;
                }

                case 1  -> {
                    ExternalNode leaf = new ExternalNode(input.readLong());
                    leaf.setRecordCount(input.readLong());
                    current = leaf;
                }

                default -> throw new IOException("Unknown trie node type");
            }

            while (!stack.isEmpty()) {
                ReadFrame frame = stack.peekFirst();

                if (frame.left == null) {
                    frame.left = current;
                    break;
                }

                stack.removeFirst();
                current = new InternalNode(null, frame.left, current);
            }

            if (stack.isEmpty()) {
                return current;
            }
        }
    }
}