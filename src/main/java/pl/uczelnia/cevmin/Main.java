package pl.uczelnia.cevmin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Przykład: java -jar target/kompilator-c-evm-1.0.0.jar examples/01_arytmetyka.c --run */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        if (args.length == 0 || (args.length == 1 && args[0].equals("--help"))) {
            printHelp();
            return;
        }
        try {
            Path input = null;
            Path outputPrefix = null;
            boolean run = false;
            for (int i = 0; i < args.length; i++) {
                String argument = args[i];
                if (argument.equals("--run")) {
                    run = true;
                } else if (argument.equals("-o")) {
                    if (i + 1 == args.length) throw new CompilerException("Po -o trzeba podać prefiks ścieżki.");
                    outputPrefix = Path.of(args[++i]);
                } else if (!argument.startsWith("-") && input == null) {
                    input = Path.of(argument);
                } else {
                    throw new CompilerException("Nieznany argument: " + argument);
                }
            }
            if (input == null) throw new CompilerException("Nie podano pliku C. Zobacz --help.");
            if (!Files.isRegularFile(input)) throw new CompilerException("Nie znaleziono pliku: " + input);
            if (outputPrefix == null) {
                String filename = input.getFileName().toString();
                String basename = filename.endsWith(".c") ? filename.substring(0, filename.length() - 2) : filename;
                outputPrefix = Path.of("output", basename);
            }
            String source = Files.readString(input, StandardCharsets.UTF_8);
            var result = new Compiler().compile(source);
            Path hex = Path.of(outputPrefix + ".hex");
            Path asm = Path.of(outputPrefix + ".asm");
            Path bin = Path.of(outputPrefix + ".bin");
            if (hex.getParent() != null) Files.createDirectories(hex.getParent());
            Files.writeString(hex, result.hex(), StandardCharsets.UTF_8);
            Files.writeString(asm, result.assembly(), StandardCharsets.UTF_8);
            Files.write(bin, result.bytecode());
            System.out.println("SUKCES: kompilacja zakończona poprawnie.");
            System.out.println("Plik HEX: " + hex.toAbsolutePath());
            System.out.println("Plik ASM: " + asm.toAbsolutePath());
            System.out.println("Plik BIN: " + bin.toAbsolutePath());
            System.out.println("Rozmiar bytecode: " + result.bytecode().length + " bajtów.");
            if (run) System.out.println("Wynik wykonania EVM (main): " + MiniEvm.execute(result.bytecode()));
        } catch (CompilerException | IOException | ArithmeticException e) {
            System.err.println("BLAD: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void printHelp() {
        System.out.println("Kompilator uproszczonego C do Ethereum Virtual Machine (EVM)");
        System.out.println("Użycie: java -jar target/kompilator-c-evm-1.0.0.jar PLIK.c [-o PREFIX] [--run]");
        System.out.println("  PLIK.c  plik źródłowy w obsługiwanym podzbiorze C");
        System.out.println("  -o       prefiks wyniku, domyślnie output/NAZWA");
        System.out.println("  --run    wykonaj wynik w mini-symulatorze EVM i wypisz wartość int main()");
        System.out.println("Wyniki: PREFIX.hex (0x...), PREFIX.asm (instrukcje), PREFIX.bin (surowe bajty).");
    }
}
