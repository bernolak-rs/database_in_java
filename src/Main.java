import tester.DynHashTester;

public class Main {
    public static void main(String[] args) {
        DynHashTester tester = new DynHashTester(
                42L,
                100,
                10_000
        );

        try {
            tester.run();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}