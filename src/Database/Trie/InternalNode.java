package Database.Trie;

/**
 * AI DOKUMENTACIA 2.1
 */
public class InternalNode extends TrieNode {
    private TrieNode left;
    private TrieNode right;

    public InternalNode(TrieNode left, TrieNode right) {
        this.left = left;
        this.right = right;
    }

    public TrieNode getLeft() {
        return left;
    }

    public TrieNode getRight() {
        return right;
    }

    public void setLeft(TrieNode node) {
        this.left = node;
    }

    public void setRight(TrieNode node) {
        this.right = node;
    }
}
