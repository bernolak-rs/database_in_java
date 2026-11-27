import java.util.Random;
import java.util.Scanner;

import tester.DynHashTester;

/**
 * AI DOKUMENTACIA 3.4, 4.12
 */
public class TesterCLI {
    private long seed = 1L;
    private int checkEvery = 100;
    private int size = 10_000;
    private int seeds = 1;
    private int target = 0;
    private int amplitude = 10;
    private int operations = 10_000;

    public void start() {
        System.out.println("Tester Dynamickeho Hashovacieho Suboru");
        TesterCLI.printHelp();
        this.printSettings();

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("> ");
                System.out.flush();
                if (!scanner.hasNextLine()) {
                    return;
                }

                String line = scanner.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }

                try {
                    if (!this.handleCommand(line)) {
                        return;
                    }
                } catch (NumberFormatException error) {
                    System.out.println("Error: Zadaj cele cislo");
                } catch (IllegalArgumentException error) {
                    System.out.println("Error: " + error.getMessage());
                }
            }
        }
    }

    /**
     * AI DOKUMENTACIA 4.12
     */
     private boolean handleCommand(String line) {
        String[] parts = line.split("\\s+");
        String command = parts[0].toLowerCase();

        switch (command) {
            case "seed": {
                String value = TesterCLI.argument(parts).toLowerCase();
                this.seed = value.equals("random")
                        ? new Random().nextLong() : Long.parseLong(value);
                break;
            }
            case "size":
                this.size = TesterCLI.integerArgument(parts, 0);
                break;
            case "seeds":
                this.seeds = TesterCLI.integerArgument(parts, 1);
                break;
            case "check":
                this.checkEvery = TesterCLI.integerArgument(parts, 1);
                break;
            case "target":
                this.target = TesterCLI.integerArgument(parts, 0);
                break;
            case "amplitude":
                this.amplitude = TesterCLI.integerArgument(parts, 1);
                break;
            case "operations":
                this.operations = TesterCLI.integerArgument(parts, 0);
                break;
            case "run":
                this.runTests();
                return true;
            case "show":
                this.printSettings();
                return true;
            case "help":
            case "h":
            case "?":
                TesterCLI.printHelp();
                return true;
            case "exit":
            case "q":
            case "quit":
                return false;
            default:
                throw new IllegalArgumentException("Neznamy prikaz - Pouzi help pre vypisanie prikazov");
        }

        this.printSettings();
        return true;
    }

    private static String argument(String[] parts) {
        if (parts.length != 2) {
            throw new IllegalArgumentException("Pouzitie: " + parts[0] + " <hodnota>");
        }
        return parts[1];
    }

    private static int integerArgument(String[] parts, int minimum) {
        int value = Integer.parseInt(TesterCLI.argument(parts));
        if (value < minimum) {
            throw new IllegalArgumentException("Hodnota pre " + parts[0] + " musi byt aspon " + minimum);
        }
        return value;
    }

    /**
     * AI DOKUMENTACIA 4.12
     */
    private void printSettings() {
        System.out.println("seed=" + this.seed
                + ", size=" + this.size
                + ", check every=" + this.checkEvery
                + ", seeds=" + this.seeds
                + ", target=" + this.target
                + ", amplitude=" + this.amplitude
                + ", operations=" + this.operations
                );
    }

    /**
     * AI DOKUMENTACIA 4.12
     */
    private static void printHelp() {
        System.out.println("""
            run                 Spusti test s aktuálnymi nastaveniami
            seed N              Nastav počiatočný seed alebo vyber náhodný
            size N              Počet záznamov pred osciláciou (N >= 0)
            seeds N             Počet vykonaných testov (N >= 1)
            check N             Kontrola každých N operácií a na hraniciach oscilácie (N >= 1)
            target N            Počet záznamov, okolo ktorého oscilovať (N >= 0)
            amplitude N         Odchýlka od cieľa; dolná hranica je aspoň 0 (N >= 1)
            operations N        Počet insert/delete operácií oscilácie; 0 ju vypne
            show                Zobraz nastavenia
            help|h|?            Zobraz príkazy
            exit|q|quit         Ukonči tester
        """);
    }

    /**
     * AI DOKUMENTACIA 4.12
     */
    private void runTests() {
        this.printSettings();

        long testSeed = this.seed;

        for (int i = 0; i < this.seeds; i++) {
            DynHashTester tester = new DynHashTester(
                testSeed, 
                this.checkEvery, 
                this.size,
                this.target,
                this.amplitude,
                this.operations
            );

            try {
                tester.run();
            } catch (AssertionError | Exception e) {
                e.printStackTrace();
            }
            testSeed++;
        }
    }
}
