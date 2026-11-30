package pl.uczelnia.cevmin;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Minimalny, deterministyczny interpreter opcodów emitowanych przez kompilator.
 * Nie jest pełnym klientem Ethereum: bez gazu, transakcji i kont.
 */
public final class MiniEvm {
    private MiniEvm() {}
    private static final BigInteger TWO_256 = BigInteger.ONE.shiftLeft(256);
    private static final BigInteger TWO_255 = BigInteger.ONE.shiftLeft(255);
    private static final int MAX_STEPS = 1_000_000;

    public static BigInteger execute(byte[] code) {
        Set<Integer> jumpDestinations = findJumpDestinations(code);
        ArrayDeque<BigInteger> stack = new ArrayDeque<>();
        Map<Integer, BigInteger> memory = new HashMap<>();
        int pc = 0;
        int steps = 0;
        while (pc < code.length) {
            if (++steps > MAX_STEPS) {
                throw new CompilerException("Przekroczono limit " + MAX_STEPS + " instrukcji EVM (możliwa nieskończona pętla).");
            }
            int op = code[pc++] & 0xff;
            if (op >= 0x60 && op <= 0x7f) {
                int length = op - 0x5f;
                if (pc + length > code.length) throw new CompilerException("Niekompletna instrukcja PUSH.");
                stack.push(new BigInteger(1, Arrays.copyOfRange(code, pc, pc + length)));
                pc += length;
                continue;
            }
            BigInteger a, b;
            switch (op) {
                case 0x00 -> { return BigInteger.ZERO; } // STOP
                case 0x01 -> { a = pop(stack); b = pop(stack); stack.push(word(a.add(b))); }
                case 0x02 -> { a = pop(stack); b = pop(stack); stack.push(word(a.multiply(b))); }
                case 0x03 -> { a = pop(stack); b = pop(stack); stack.push(word(a.subtract(b))); }
                case 0x05 -> { a = signed(pop(stack)); b = signed(pop(stack));
                    stack.push(b.signum() == 0 ? BigInteger.ZERO : word(a.divide(b))); }
                case 0x07 -> { a = signed(pop(stack)); b = signed(pop(stack));
                    stack.push(b.signum() == 0 ? BigInteger.ZERO : word(a.remainder(b))); }
                case 0x12 -> { a = signed(pop(stack)); b = signed(pop(stack));
                    stack.push(a.compareTo(b) < 0 ? BigInteger.ONE : BigInteger.ZERO); }
                case 0x13 -> { a = signed(pop(stack)); b = signed(pop(stack));
                    stack.push(a.compareTo(b) > 0 ? BigInteger.ONE : BigInteger.ZERO); }
                case 0x14 -> { a = pop(stack); b = pop(stack);
                    stack.push(a.equals(b) ? BigInteger.ONE : BigInteger.ZERO); }
                case 0x15 -> { a = pop(stack); stack.push(a.signum() == 0 ? BigInteger.ONE : BigInteger.ZERO); }
                case 0x50 -> pop(stack);
                case 0x51 -> { a = pop(stack);
                    stack.push(memory.getOrDefault(address(a), BigInteger.ZERO)); }
                case 0x52 -> { int offset = address(pop(stack)); a = pop(stack); memory.put(offset, word(a)); }
                case 0x56 -> pc = jumpTarget(pop(stack), jumpDestinations);
                case 0x57 -> { a = pop(stack); b = pop(stack);
                    if (b.signum() != 0) pc = jumpTarget(a, jumpDestinations); }
                case 0x5b -> { /* JUMPDEST */ }
                case 0x90 -> { a = pop(stack); b = pop(stack); stack.push(a); stack.push(b); }
                case 0xf3 -> {
                    int offset = address(pop(stack));
                    int size = address(pop(stack));
                    if (size != 32 || offset % 32 != 0) {
                        throw new CompilerException("Symulator przyjmuje RETURN dokładnie jednego słowa (32 bajty).");
                    }
                    return signed(memory.getOrDefault(offset, BigInteger.ZERO));
                }
                default -> throw new CompilerException(String.format("Nieobsługiwany opcode 0x%02X (PC=0x%04X).", op, pc - 1));
            }
            if (stack.size() > 1024) throw new CompilerException("Przekroczono limit stosu EVM (1024). ");
        }
        throw new CompilerException("Program zakończył się bez instrukcji RETURN.");
    }

    private static Set<Integer> findJumpDestinations(byte[] code) {
        Set<Integer> positions = new HashSet<>();
        for (int pos = 0; pos < code.length;) {
            int op = code[pos] & 0xff;
            if (op == 0x5b) positions.add(pos);
            pos += (op >= 0x60 && op <= 0x7f) ? 1 + op - 0x5f : 1;
        }
        return positions;
    }

    private static int jumpTarget(BigInteger value, Set<Integer> valid) {
        int result = address(value);
        if (!valid.contains(result)) throw new CompilerException("Nieprawidłowy adres skoku: " + result);
        return result;
    }

    private static int address(BigInteger v) {
        if (v.signum() < 0 || v.bitLength() > 20) {
            throw new CompilerException("Zbyt duży adres pamięci/skoku dla symulatora: " + v);
        }
        return v.intValueExact();
    }

    private static BigInteger pop(ArrayDeque<BigInteger> stack) {
        if (stack.isEmpty()) throw new CompilerException("Pusty stos EVM (stack underflow).");
        return stack.pop();
    }
    private static BigInteger word(BigInteger value) { return value.mod(TWO_256); }
    private static BigInteger signed(BigInteger value) {
        return value.compareTo(TWO_255) >= 0 ? value.subtract(TWO_256) : value;
    }
}
