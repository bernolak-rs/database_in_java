package Database.Trie;

import java.util.Objects;

/**
 * AI DOKUMENTACIA 2.1
 */
public class InternalNode extends TrieNode {
    private TrieNode left;
    private TrieNode right;

    public InternalNode(InternalNode parent, TrieNode left, TrieNode right) {
        this.setParent(parent);
        this.setLeft(left);
        this.setRight(right);
    }

    public TrieNode getLeft() {
        return left;
    }

    public TrieNode getRight() {
        return right;
    }

    public void setLeft(TrieNode node) {
        this.left = Objects.requireNonNull(node);
        this.left.setParent(this);
    }

    public void setRight(TrieNode node) {
        this.right = Objects.requireNonNull(node);
        this.right.setParent(this);
    }

    public void replaceChild(TrieNode oldChild, TrieNode newChild) {
        Objects.requireNonNull(oldChild);
        Objects.requireNonNull(newChild);
        
        if (oldChild == this.left) {
            this.setLeft(newChild);
        } else if (oldChild == this.right) {
            this.setRight(newChild);
        } else {
            throw new IllegalArgumentException("Old node is not a child");
        }
    }
}
