package tester;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import Database.DynHashFile;

/**
 * AI DOKUMENTACIA 3.2
 */
public class DynHashTester {
    
    private final Random random;
    private final int checkEvery;
    private final int size;
    private final List<TestRecord> expected = new ArrayList<>();

    public DynHashTester(long seed, int checkEvery, int size) {
        if (checkEvery <= 0) {
            throw new IllegalArgumentException("Check interval must be positive");
        }
        if (size < 0) {
            throw new IllegalArgumentException("Size cannot be negative");
        }

        this.random = new Random(seed);
        this.checkEvery = checkEvery;
        this.size = size;
    }

    public void run() throws IOException {
        expected.clear();
        Path directory = Files.createTempDirectory("dyn-hash-test-");
        Path path = directory.resolve("data.bin");

        try {
            DynHashFile<TestRecord> data = DynHashFile.create(
                path.toString(), 3, Integer.SIZE, new TestRecord()
            );
            try {
                try {
                    testInsert(data);
                    System.out.println("Insert test passed: " + expected.size() + " records");

                    testFind(data);
                    System.out.println("Find test passed: " + expected.size() + " records");

                    testDuplicateKeys(data);
                    System.out.println("Passed insert on duplicate keys test");

                    testFindNonExist(data);
                    System.out.println("Passed find on non existent records test");

                } catch (AssertionError | IOException e) {
                    System.err.println(e);

                    try {
                        data.printAllData(new PrintWriter(System.out));
                    } catch (IOException dataDumpError) {
                        e.addSuppressed(dataDumpError);
                    }
                    throw e;
                }
            } finally {
                data.close();
            }
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private void testInsert(DynHashFile<TestRecord> data) throws IOException {
        Set<Integer> usedIds = new HashSet<>();

        for (int i = 0; i < size; i++) {
            int id;
            do {
                id = random.nextInt();
            } while (!usedIds.add(id));

            TestRecord record = new TestRecord(id, random.nextInt());
            if (!data.insert(record)) {
                throw new AssertionError("Insert failed at index " + i + ": " + record);
            }
            expected.add(record);

            if (expected.size() % checkEvery == 0) {
                check(data);
                testFind(data);
            }
        }

        if (size == 0 || size % checkEvery != 0) {
            check(data);
        }
    }

    public void check(DynHashFile<TestRecord> data) throws IOException {
        List<TestRecord> actual = data.getAllRecords();
        if (actual.size() != expected.size()) {
            throw new AssertionError(
                "Record count mismatch: expected " + expected.size() + ", received " + actual.size()
            );
        }

        Map<Integer, TestRecord> remaining = new HashMap<>();
        for (TestRecord record : expected) {
            remaining.put(record.getId(), record);
        }

        for (TestRecord record : actual) {
            TestRecord expectedRecord = remaining.remove(record.getId());
            if (expectedRecord == null) {
                throw new AssertionError("Unexpected or duplicate record: " + record);
            }
            checkRecord(expectedRecord, record);
        }

        if (!remaining.isEmpty()) {
            throw new AssertionError("Missing records: " + remaining.values());
        }
    }

    public void testFind(DynHashFile<TestRecord> data) throws IOException {
        for (TestRecord record : expected) {
            TestRecord found = data.find(new TestRecord(record.getId(), 0));
            if (found == null) {
                throw new AssertionError("Find failed for record: " + record);
            }
            checkRecord(record, found);
        }
    }

    private void checkRecord(TestRecord expectedRecord, TestRecord actualRecord) {
        if (!expectedRecord.keyEquals(actualRecord)
            || expectedRecord.getValue() != actualRecord.getValue()) {
            throw new AssertionError(
                "Record mismatch: expected " + expectedRecord + ", received " + actualRecord
            );
        }
    }

    private void testDuplicateKeys(DynHashFile<TestRecord> data) throws IOException {
        for (TestRecord record : this.expected) {
            TestRecord dupRecord = new TestRecord(record.getId(), record.getValue() + 1);

            if (data.insert(dupRecord)) {
                throw new AssertionError("Duplicate insert passed: " + dupRecord.toString());
            }

            TestRecord found = data.find(new TestRecord(record.getId(), 0));

            if (found == null) {
                throw new AssertionError("Original record not found: " + record.toString());
            }

            checkRecord(record, found);
        }
    }

    private void testFindNonExist(DynHashFile<TestRecord> data) throws IOException {
        Set<Integer> usedIDs = new HashSet<>();

        for (TestRecord record : this.expected) {
            usedIDs.add(record.getId());
        }

        for (int i = 0; i < size; i++) {
            if (!usedIDs.contains(i)) {
                if (data.find(new TestRecord(i, 0)) != null) {
                    throw new AssertionError("Found record for non existent key: " + i);
                }
            }
        }
    }
}
