package Database.Trie;

/**
 * AI DOKUMENTACIA 2.1
 */
public class ExternalNode extends TrieNode {
    private long address;
    private long recordCount;

    public ExternalNode(long address) {
        this.address = address;
        this.recordCount = 0;
    }

    public long getAddress() {
        return address;
    }

    public void setAddress(long address) {
        this.address = address;
    }

    public long getRecordCount() {
        return recordCount;
    }

    public void setRecordCount(long recordCount) {
        this.recordCount = recordCount;
    }
}
