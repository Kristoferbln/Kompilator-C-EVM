package pl.uczelnia.cevmin;

import java.util.HashMap;
import java.util.Map;

/** Generator bezpośredniego kodu EVM, z rozwijaniem nie-rekurencyjnych funkcji. */
public final class EvmCodeGenerator {
    private final Map<String, Ast.Function> functions;
    private final EvmAssembler asm = new EvmAssembler();
    private int nextSlot = 32; // bajty 0..31 pozostają na ostateczny wynik funkcji main

    public EvmCodeGenerator(Map<String, Ast.Function> functions) { this.functions = functions; }

    private static final class Env {
        final Env parent;
        final Map<String, Integer> vars = new HashMap<>();
        Env(Env parent) { this.parent = parent; }
        void put(String name, int address) { vars.put(name, address); }
        int lookup(String name) {
            if (vars.containsKey(name)) return vars.get(name);
            if (parent != null) return parent.lookup(name);
            throw new IllegalStateException("Brak zmiennej po analizie semantycznej: " + name);
        }
    }

    private int allocate() {
        int address = nextSlot;
        nextSlot = Math.addExact(nextSlot, 32);
        return address;
    }

    public EvmAssembler.Output generate() {
        emitFunction(functions.get("main"), java.util.List.of(), null);
        // Wartość return z main pozostaje na szczycie stosu.
        asm.push(0);
        asm.op("MSTORE");
        asm.push(32);
        asm.push(0);
        asm.op("RETURN");
        return asm.build();
    }

    private void emitFunction(Ast.Function f, java.util.List<Ast.Expr> arguments, Env caller) {
        // W przeciwieństwie do klasycznego CALL każdy egzemplarz funkcji jest wstawiany
        // w miejscu wywołania. To ogranicza kompilator do programów bez rekurencji.
        Env fnEnv = new Env(null);
        for (int i = 0; i < arguments.size(); i++) {
            emitExpr(arguments.get(i), caller);
            int address = allocate();
            asm.push(address);
            asm.op("MSTORE");
            fnEnv.put(f.params().get(i).name(), address);
        }
        String returnLabel = asm.newLabel();
        emitStmt(f.body(), fnEnv, returnLabel);
        asm.mark(returnLabel);
    }

    private void emitStmt(Ast.Stmt stmt, Env env, String returnLabel) {
        if (stmt instanceof Ast.Block b) {
            Env local = new Env(env);
            for (var s : b.statements()) emitStmt(s, local, returnLabel);
        } else if (stmt instanceof Ast.VarDecl v) {
            int address = allocate();
            if (v.initial() == null) asm.push(0);
            else emitExpr(v.initial(), env);
            asm.push(address);
            asm.op("MSTORE");
            env.put(v.name(), address);
        } else if (stmt instanceof Ast.Assign a) {
            emitExpr(a.value(), env);
            asm.push(env.lookup(a.name()));
            asm.op("MSTORE");
        } else if (stmt instanceof Ast.IfStmt s) {
            String alternative = asm.newLabel();
            String end = asm.newLabel();
            emitExpr(s.condition(), env);
            asm.op("ISZERO");
            asm.pushLabel(alternative);
            asm.op("JUMPI");
            emitStmt(s.whenTrue(), new Env(env), returnLabel);
            asm.pushLabel(end);
            asm.op("JUMP");
            asm.mark(alternative);
            if (s.whenFalse() != null) emitStmt(s.whenFalse(), new Env(env), returnLabel);
            asm.mark(end);
        } else if (stmt instanceof Ast.WhileStmt s) {
            String start = asm.newLabel();
            String end = asm.newLabel();
            asm.mark(start);
            emitExpr(s.condition(), env);
            asm.op("ISZERO");
            asm.pushLabel(end);
            asm.op("JUMPI");
            emitStmt(s.body(), new Env(env), returnLabel);
            asm.pushLabel(start);
            asm.op("JUMP");
            asm.mark(end);
        } else if (stmt instanceof Ast.ReturnStmt s) {
            emitExpr(s.value(), env);
            asm.pushLabel(returnLabel);
            asm.op("JUMP");
        } else if (stmt instanceof Ast.ExprStmt s) {
            emitExpr(s.value(), env);
            // Wynik niewykorzystanego wyrażenia nie może pozostać na stosie.
            asm.op("POP");
        }
    }

    private void emitExpr(Ast.Expr e, Env env) {
        if (e instanceof Ast.LiteralInt n) {
            asm.push(n.value());
        } else if (e instanceof Ast.LiteralBool b) {
            asm.push(b.value() ? 1 : 0);
        } else if (e instanceof Ast.Variable v) {
            asm.push(env.lookup(v.name()));
            asm.op("MLOAD");
        } else if (e instanceof Ast.Call c) {
            emitFunction(functions.get(c.name()), c.args(), env);
        } else if (e instanceof Ast.Unary u) {
            emitExpr(u.value(), env);
            if (u.operator().equals("!")) {
                asm.op("ISZERO");
            } else {
                asm.push(0);
                asm.op("SUB"); // EVM: top - next => 0 - argument
            }
        } else if (e instanceof Ast.Binary b) {
            if (b.operator().equals("&&")) {
                String falseLabel = asm.newLabel();
                String end = asm.newLabel();
                emitExpr(b.left(), env);
                asm.op("ISZERO");
                asm.pushLabel(falseLabel);
                asm.op("JUMPI");
                emitExpr(b.right(), env);
                asm.pushLabel(end);
                asm.op("JUMP");
                asm.mark(falseLabel);
                asm.push(0);
                asm.mark(end);
                return;
            }
            if (b.operator().equals("||")) {
                String trueLabel = asm.newLabel();
                String end = asm.newLabel();
                emitExpr(b.left(), env);
                asm.pushLabel(trueLabel);
                asm.op("JUMPI");
                emitExpr(b.right(), env);
                asm.pushLabel(end);
                asm.op("JUMP");
                asm.mark(trueLabel);
                asm.push(1);
                asm.mark(end);
                return;
            }
            emitExpr(b.left(), env);
            emitExpr(b.right(), env);
            switch (b.operator()) {
                case "+" -> asm.op("ADD");
                case "*" -> asm.op("MUL");
                case "-" -> { asm.op("SWAP1"); asm.op("SUB"); }
                case "/" -> { asm.op("SWAP1"); asm.op("SDIV"); }
                case "%" -> { asm.op("SWAP1"); asm.op("SMOD"); }
                case "<" -> { asm.op("SWAP1"); asm.op("SLT"); }
                case ">" -> { asm.op("SWAP1"); asm.op("SGT"); }
                case "<=" -> { asm.op("SWAP1"); asm.op("SGT"); asm.op("ISZERO"); }
                case ">=" -> { asm.op("SWAP1"); asm.op("SLT"); asm.op("ISZERO"); }
                case "==" -> asm.op("EQ");
                case "!=" -> { asm.op("EQ"); asm.op("ISZERO"); }
                default -> throw new IllegalStateException("Nieznany operator: " + b.operator());
            }
        } else {
            throw new IllegalStateException("Nieznane wyrażenie: " + e);
        }
    }
}
