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
 * AI DOKUMENTACIA 3.2, 4.12
 */
public class DynHashTester {
    
    private final Random random;
    private final int checkEvery;
    private final int size;
    private final int target;
    private final int amplitude;
    private final int operationsCount;
    private final List<TestRecord> expected = new ArrayList<>();

    public DynHashTester(long seed, int checkEvery, int size) {
        this(seed, checkEvery, size, 0, 10, 10_000);
    }

    public DynHashTester(long seed, int checkEvery, int size,
                         int target, int amplitude, int operationsCount) {
        if (checkEvery <= 0) {
            throw new IllegalArgumentException("Check interval must be positive");
        }
        if (size < 0) {
            throw new IllegalArgumentException("Size cannot be negative");
        }
        if (target < 0) {
            throw new IllegalArgumentException("Target cannot be negative");
        }
        if (amplitude <= 0) {
            throw new IllegalArgumentException("Amplitude must be positive");
        }
        if ((long) target + amplitude > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Target + amplitude exceeds the maximum record count");
        }
        if (operationsCount < 0) {
            throw new IllegalArgumentException("Operations count cannot be negative");
        }

        this.random = new Random(seed);
        this.checkEvery = checkEvery;
        this.size = size;
        this.target = target;
        this.amplitude = amplitude;
        this.operationsCount = operationsCount;
    }

    /**
     * AI DOKUMENTACIA 4.12
     */
    public void run() throws IOException {
        expected.clear();
        Path directory = Files.createTempDirectory("dyn-hash-test-");
        Path path = directory.resolve("data.bin");

        try {
            try (DynHashFile<TestRecord> data = DynHashFile.create(
                    path.toString(), 
                    3, 
                    Integer.SIZE, 
                    new TestRecord())) {
                try {
                    testInsert(data);
                    System.out.println("Insert test passed: " + expected.size() + " records");

                    testFind(data);
                    System.out.println("Find test passed: " + expected.size() + " records");

                    testDuplicateKeys(data);
                    System.out.println("Passed insert on duplicate keys test");

                    testFindNonExist(data);
                    System.out.println("Passed find on non existent records test");

                    if (operationsCount > 0) {
                        testOscillation(data, target, amplitude, operationsCount);
                        System.out.println("Oscillation test passed: target=" + target
                            + ", range=" + Math.max(0, target - amplitude) + ".." + (target + amplitude)
                            + ", operations=" + operationsCount + ", records=" + expected.size());
                    }

                } catch (AssertionError | IOException e) {
                    System.err.println(e);

                    try {
                        data.printAllData(new PrintWriter(System.out));
                    } catch (IOException dataDumpError) {
                        e.addSuppressed(dataDumpError);
                    }
                    throw e;
                }
            }

            testReopen(path);
            testReopen(path);
            System.out.println("Reopen tests passed");
        } finally {
            Files.deleteIfExists(path);
            Files.deleteIfExists(directory.resolve("data.bin.meta"));
            Files.deleteIfExists(directory);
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

    /**
     * AI DOKUMENTACIA 4.12
     */
    private void testOscillation(DynHashFile<TestRecord> data, int target, int amplitude, int operationsCount) throws IOException {
        int lowerBound = Math.max(0, target - amplitude);
        int upperBound = target + amplitude;
        Set<Integer> usedIds = new HashSet<>();
        for (TestRecord record : expected) {
            usedIds.add(record.getId());
        }

        int preparationCount = 0;
        while (expected.size() != target) {
            if (expected.size() < target) {
                insertRandom(data, usedIds);
            } else {
                deleteRandom(data, usedIds);
            }
            if (++preparationCount % checkEvery == 0) {
                check(data);
                testFind(data);
            }
        }
        check(data);
        testFind(data);

        boolean inserting = true;
        for (int i = 0; i < operationsCount; i++) {
            if (expected.size() >= upperBound) {
                inserting = false;
            } else if (expected.size() <= lowerBound) {
                inserting = true;
            }

            if (inserting) {
                insertRandom(data, usedIds);
            } else {
                deleteRandom(data, usedIds);
            }

            if ((i + 1) % checkEvery == 0
                    || expected.size() == lowerBound || expected.size() == upperBound) {
                check(data);
                testFind(data);
            }
        }
        check(data);
        testFind(data);
    }

    /**
     * AI DOKUMENTACIA 4.12
     */
    private void insertRandom(DynHashFile<TestRecord> data, Set<Integer> usedIds) throws IOException {
        int id;
        do {
            id = random.nextInt();
        } while (usedIds.contains(id));

        TestRecord record = new TestRecord(id, random.nextInt());
        if (!data.insert(record)) {
            throw new AssertionError("Oscillation insert failed: " + record);
        }
        usedIds.add(id);
        expected.add(record);
    }

    /**
     * AI DOKUMENTACIA 4.1
     */
    private void deleteRandom(DynHashFile<TestRecord> data, Set<Integer> usedIds) throws IOException {
        int index = random.nextInt(expected.size());
        TestRecord record = expected.get(index);
        TestRecord key = new TestRecord(record.getId(), 0);
        TestRecord deleted = data.delete(key);
        if (deleted == null) {
            throw new AssertionError("Oscillation delete failed: " + record);
        }
        checkRecord(record, deleted);

        expected.set(index, expected.get(expected.size() - 1));
        expected.remove(expected.size() - 1);
        usedIds.remove(record.getId());

        if (data.find(key) != null) {
            throw new AssertionError("Deleted record is still present: " + record);
        }
        if (data.delete(key) != null) {
            throw new AssertionError("Repeated delete returned a record: " + record);
        }
    }

    private void testReopen(Path path) throws IOException {
        try (DynHashFile<TestRecord> data = DynHashFile.open(path.toString(), new TestRecord())) {
            check(data);
            testFind(data);
            testFindNonExist(data);
            if (operationsCount > 0) {
                testOscillation(data, target, amplitude, operationsCount);
            }
        }
    }
}
