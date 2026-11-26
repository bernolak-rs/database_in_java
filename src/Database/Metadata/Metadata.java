package Database.Metadata;

import Database.Trie.TrieNode;

import java.util.BitSet;

public record Metadata(
        int blockCapacity,
        int blockSize,
        int hashBitCount,
        long fileLength,
        BitSet freeBlocks,
        TrieNode trieRoot
) {}
