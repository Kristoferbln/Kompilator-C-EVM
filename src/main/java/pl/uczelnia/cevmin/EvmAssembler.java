package pl.uczelnia.cevmin;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/** Składanie EVM opcode + relokacja adresów etykiet skoków. */
public final class EvmAssembler {
    public record Output(byte[] bytecode, String assembly, String hex) {}
    private record Instruction(int pc, String mnemonic, int opcode, byte[] data, String jumpLabel, String definedLabel) {
        int length() { return 1 + (data == null ? 0 : data.length); }
    }

    private final List<Instruction> instructions = new ArrayList<>();
    private final Map<String, Integer> labels = new HashMap<>();
    private int pc = 0;
    private int labelCounter = 0;

    public String newLabel() { return "L" + (labelCounter++); }

    public void mark(String label) {
        if (labels.putIfAbsent(label, pc) != null) {
            throw new CompilerException("Powtórzona etykieta: " + label);
        }
        add("JUMPDEST", 0x5b, null, null, label);
    }

    private void add(String mnemonic, int opcode, byte[] data, String jumpLabel, String definedLabel) {
        var instruction = new Instruction(pc, mnemonic, opcode, data, jumpLabel, definedLabel);
        instructions.add(instruction);
        pc += instruction.length();
        if (pc > 0xffff) {
            throw new CompilerException("Przekroczono limit 65535 bajtów kodu demonstracyjnego.");
        }
    }

    public void op(String name) {
        int opcode = switch (name) {
            case "STOP" -> 0x00;
            case "ADD" -> 0x01;
            case "MUL" -> 0x02;
            case "SUB" -> 0x03;
            case "SDIV" -> 0x05;
            case "SMOD" -> 0x07;
            case "SLT" -> 0x12;
            case "SGT" -> 0x13;
            case "EQ" -> 0x14;
            case "ISZERO" -> 0x15;
            case "POP" -> 0x50;
            case "MLOAD" -> 0x51;
            case "MSTORE" -> 0x52;
            case "JUMP" -> 0x56;
            case "JUMPI" -> 0x57;
            case "SWAP1" -> 0x90;
            case "RETURN" -> 0xf3;
            default -> throw new IllegalArgumentException("Nieobsługiwany opcode: " + name);
        };
        add(name, opcode, null, null, null);
    }

    public void push(BigInteger value) {
        if (value.signum() < 0) throw new IllegalArgumentException("PUSH wymaga nieujemnego literału.");
        byte[] bytes = value.equals(BigInteger.ZERO) ? new byte[]{0} : value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) bytes = java.util.Arrays.copyOfRange(bytes, 1, bytes.length);
        if (bytes.length > 32) throw new CompilerException("PUSH może mieć maksymalnie 32 bajty.");
        add("PUSH" + bytes.length, 0x5f + bytes.length, bytes, null, null);
    }

    public void push(int value) { push(BigInteger.valueOf(value)); }

    /** Dla skoków używamy stałego PUSH2, aby adresy nie zmieniały długości kodu. */
    public void pushLabel(String label) {
        add("PUSH2", 0x61, new byte[]{0, 0}, label, null);
    }

    public Output build() {
        var stream = new ByteArrayOutputStream();
        var asm = new StringBuilder("; EVM runtime bytecode, offsets w systemie szesnastkowym\n");
        for (var i : instructions) {
            byte[] operand = i.data();
            if (i.jumpLabel() != null) {
                Integer addr = labels.get(i.jumpLabel());
                if (addr == null) throw new CompilerException("Brak etykiety: " + i.jumpLabel());
                operand = new byte[]{(byte) (addr >> 8), (byte) (addr & 0xff)};
            }
            stream.write(i.opcode());
            String hexOperand = "";
            if (operand != null) {
                stream.writeBytes(operand);
                hexOperand = " 0x" + HexFormat.of().formatHex(operand);
            }
            asm.append(String.format("%04X: %-8s%s", i.pc(), i.mnemonic(), hexOperand));
            if (i.jumpLabel() != null) asm.append("   ; -> ").append(i.jumpLabel());
            if (i.definedLabel() != null) asm.append("   ; ").append(i.definedLabel()).append(":");
            asm.append('\n');
        }
        var bytes = stream.toByteArray();
        return new Output(bytes, asm.toString(), "0x" + HexFormat.of().formatHex(bytes) + "\n");
    }
}
