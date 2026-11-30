package pl.uczelnia.cevmin;

import org.junit.jupiter.api.Test;
import java.math.BigInteger;
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** Testy integracyjne: plik C -> bytecode -> wykonanie w mini EVM. */
public class CompilerTest {
    private static BigInteger result(String input) {
        return MiniEvm.execute(new Compiler().compile(input).bytecode());
    }
    private static void assertResult(long expected, String input) {
        assertEquals(BigInteger.valueOf(expected), result(input));
    }
    private static void assertError(String fragment, String input) {
        var ex = assertThrows(CompilerException.class, () -> new Compiler().compile(input));
        assertTrue(ex.getMessage().toLowerCase().contains(fragment.toLowerCase()), ex.getMessage());
    }

    @Test void arithmeticPrecedence() {
        assertResult(14, "int main() { return 2 + 3 * 4; }");
        assertResult(20, "int main() { return (2 + 3) * 4; }");
        assertResult(4, "int main() { return 13 - 3 * 3; }");
        assertResult(3, "int main() { return 10 / 3; }");
        assertResult(1, "int main() { return 10 % 3; }");
    }

    @Test void signedOperations() {
        assertResult(-7, "int main() { return -21 / 3; }");
        assertResult(-1, "int main() { return -10 % 3; }");
        assertResult(1, "int main() { if (-2 < 0) return 1; else return 0; }");
        assertResult(-3, "int main() { return -(1 + 2); }");
        assertResult(-6, "int main() { return 2 * -3; }");
    }

    @Test void declarationsAssignmentsScopes() {
        assertResult(9, "int main() { int x; x = 9; return x; }");
        assertResult(5, "int main() { int x = 5; { int x = 77; } return x; }");
        assertResult(7, "int main() { bool t = true; if (t) { int a = 7; return a; } else return 0; }");
    }

    @Test void conditionsAndLoops() {
        assertResult(15, "int main() { int n = 0; int i = 1; while (i <= 5) { n = n + i; i = i + 1; } return n; }");
        assertResult(13, "int main() { if (true && !false) return 13; else return 0; }");
        assertResult(8, "int main() { if (false) return 1; else if (true) return 8; else return 9; }");
        assertResult(0, "int main() { int i = 10; while (i < 0) { i = i - 1; } return 0; }");
    }

    @Test void booleanShortCircuit() {
        assertResult(42, "int main() { int x = 0; if (true || 10 / x > 1) return 42; return 0; }");
        assertResult(8, "int main() { if (false && false) return 1; else return 8; }");
    }

    @Test void functionsArgumentsForwardCalls() {
        String source = """
                int twice(int a) { return plus(a, a); }
                int plus(int x, int y) { return x + y; }
                int main() { return twice(10) + twice(5); }
                """;
        assertResult(30, source);
        assertResult(16, "int inc(int n) { return n + 1; } int main() { return inc(inc(14)); }");
        assertResult(4, "bool bigger(int a, int b) { return a > b; } int main() { if (bigger(3, 2)) return 4; else return 0; }");
    }

    @Test void compileArtifacts() {
        var artifact = new Compiler().compile("int main() { return 42; }");
        assertTrue(artifact.hex().startsWith("0x"));
        assertTrue(artifact.assembly().contains("JUMPDEST"));
        assertEquals(artifact.bytecode().length * 2 + 3, artifact.hex().length());
    }

    @Test void detectUndeclaredVariable() {
        assertError("niezadeklarowanej", "int main() { return x; }");
    }
    @Test void detectDuplicateVariable() {
        assertError("ponowna deklaracja", "int main() { int x = 1; int x = 2; return x; }");
    }
    @Test void detectWrongTypes() {
        assertError("typ", "int main() { int x = true; return 0; }");
        assertError("warunek if", "int main() { if (1) return 1; return 0; }");
        assertError("wymaga dwóch", "int main() { if (true + 1 > 0) return 1; return 0; }");
        assertError("musi zwracać", "bool f() { return 2; } int main() { return 0; }");
    }
    @Test void detectWrongFunctionCall() {
        assertError("oczekuje", "int f(int a) { return a; } int main() { return f(); }");
        assertError("niezdefiniowanej", "int main() { return xyz(1); }");
        assertError("argument 1", "int f(bool b) { if (b) return 1; return 0; } int main() { return f(1); }");
    }
    @Test void detectMissingReturn() {
        assertError("każdej możliwej", "int main() { if (true) return 2; }");
    }
    @Test void detectRecursion() {
        assertError("rekurencję", "int f(int x) { if (x == 0) return 0; return f(x - 1); } int main() { return f(4); }");
        assertError("rekurencję", "int f() { return g(); } int g() { return f(); } int main() { return f(); }");
    }
    @Test void detectSyntax() {
        assertError("błąd składni", "int main() { int x = ; return 0; }");
    }
    @Test void detectWrongMain() {
        assertError("int main", "bool main() { return true; }");
        assertError("brak wymaganej", "int other() { return 5; }");
    }
    @Test void detectLiteralOverflow() {
        assertError("zakres", "int main() { return 9999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999; }");
    }
}
