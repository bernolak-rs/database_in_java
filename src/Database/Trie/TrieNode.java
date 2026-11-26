package Database.Trie;

/**
 * AI DOKUMENTACIA 2.1
 */
public abstract class TrieNode {
    private InternalNode parent;

    public InternalNode getParent() {
        return parent;
    }

    public void setParent(InternalNode parent) {
        this.parent = parent;
    }
}
