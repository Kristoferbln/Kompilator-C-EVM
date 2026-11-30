package pl.uczelnia.cevmin;

/** Czytelny komunikat diagnostyczny zamiast stosu wyjątków. */
public final class CompilerException extends RuntimeException {
    public CompilerException(int line, String description) {
        super("Wiersz " + line + ": " + description);
    }
    public CompilerException(String description) {
        super(description);
    }
}
