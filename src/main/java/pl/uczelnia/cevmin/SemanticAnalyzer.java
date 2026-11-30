package pl.uczelnia.cevmin;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Drugi etap kompilacji: tablica symboli, typy i graf wywołań. */
public final class SemanticAnalyzer {
    private static final BigInteger MAX_SIGNED = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.ONE);
    private final Map<String, Ast.Function> functions = new LinkedHashMap<>();
    private final Map<String, Set<String>> calls = new HashMap<>();
    private Ast.Function current;

    private static final class Scope {
        private final Scope parent;
        private final Map<String, Ast.Type> variables = new HashMap<>();

        Scope(Scope parent) { this.parent = parent; }

        void declare(String name, Ast.Type type, int line) {
            if (variables.containsKey(name)) {
                throw new CompilerException(line, "Ponowna deklaracja zmiennej: '" + name + "'.");
            }
            variables.put(name, type);
        }

        Ast.Type lookup(String name, int line) {
            if (variables.containsKey(name)) return variables.get(name);
            if (parent != null) return parent.lookup(name, line);
            throw new CompilerException(line, "Użycie niezadeklarowanej zmiennej: '" + name + "'.");
        }
    }

    public Map<String, Ast.Function> analyze(Ast.Program program) {
        for (var f : program.functions()) {
            if (functions.putIfAbsent(f.name(), f) != null) {
                throw new CompilerException(f.line(), "Funkcja '" + f.name() + "' została zdefiniowana ponownie.");
            }
            calls.put(f.name(), new HashSet<>());
        }
        var main = functions.get("main");
        if (main == null) throw new CompilerException("Brak wymaganej funkcji int main().");
        if (main.type() != Ast.Type.INT || !main.params().isEmpty()) {
            throw new CompilerException(main.line(), "Punkt wejścia musi mieć postać int main() bez parametrów.");
        }
        for (var f : program.functions()) {
            current = f;
            var scope = new Scope(null);
            for (var p : f.params()) scope.declare(p.name(), p.type(), p.line());
            checkStmt(f.body(), scope);
            if (!guaranteesReturn(f.body())) {
                throw new CompilerException(f.line(),
                        "Funkcja '" + f.name() + "' nie zwraca wartości na każdej możliwej ścieżce.");
            }
        }
        findRecursion();
        return Map.copyOf(functions);
    }

    private void checkStmt(Ast.Stmt stmt, Scope scope) {
        if (stmt instanceof Ast.Block b) {
            var local = new Scope(scope);
            for (var s : b.statements()) checkStmt(s, local);
        } else if (stmt instanceof Ast.VarDecl s) {
            if (s.initial() != null) require(s.type(), checkExpr(s.initial(), scope), s.line(),
                    "Niezgodny typ wartości początkowej zmiennej '" + s.name() + "'.");
            scope.declare(s.name(), s.type(), s.line());
        } else if (stmt instanceof Ast.Assign s) {
            var type = scope.lookup(s.name(), s.line());
            require(type, checkExpr(s.value(), scope), s.line(),
                    "Przypisanie wartości niewłaściwego typu do '" + s.name() + "'.");
        } else if (stmt instanceof Ast.IfStmt s) {
            require(Ast.Type.BOOL, checkExpr(s.condition(), scope), s.line(), "Warunek if musi być typu bool.");
            checkStmt(s.whenTrue(), new Scope(scope));
            if (s.whenFalse() != null) checkStmt(s.whenFalse(), new Scope(scope));
        } else if (stmt instanceof Ast.WhileStmt s) {
            require(Ast.Type.BOOL, checkExpr(s.condition(), scope), s.line(), "Warunek while musi być typu bool.");
            checkStmt(s.body(), new Scope(scope));
        } else if (stmt instanceof Ast.ReturnStmt s) {
            require(current.type(), checkExpr(s.value(), scope), s.line(),
                    "Funkcja '" + current.name() + "' musi zwracać " + typeName(current.type()) + ".");
        } else if (stmt instanceof Ast.ExprStmt s) {
            checkExpr(s.value(), scope);
        }
    }

    private Ast.Type checkExpr(Ast.Expr expr, Scope scope) {
        if (expr instanceof Ast.LiteralInt n) {
            if (n.value().compareTo(MAX_SIGNED) > 0) {
                throw new CompilerException(n.line(), "Literał przekracza zakres dodatniego int256.");
            }
            return Ast.Type.INT;
        }
        if (expr instanceof Ast.LiteralBool) return Ast.Type.BOOL;
        if (expr instanceof Ast.Variable v) return scope.lookup(v.name(), v.line());
        if (expr instanceof Ast.Call c) {
            var function = functions.get(c.name());
            if (function == null) {
                throw new CompilerException(c.line(), "Wywołanie niezdefiniowanej funkcji: '" + c.name() + "'.");
            }
            if (c.args().size() != function.params().size()) {
                throw new CompilerException(c.line(), "Funkcja '" + c.name() + "' oczekuje "
                        + function.params().size() + " argumentów, otrzymano " + c.args().size() + ".");
            }
            for (int i = 0; i < c.args().size(); i++) {
                var parameter = function.params().get(i);
                require(parameter.type(), checkExpr(c.args().get(i), scope), c.line(),
                        "Argument " + (i + 1) + " funkcji '" + c.name() + "' ma niewłaściwy typ.");
            }
            calls.get(current.name()).add(c.name());
            return function.type();
        }
        if (expr instanceof Ast.Unary u) {
            var type = checkExpr(u.value(), scope);
            if (u.operator().equals("-")) {
                require(Ast.Type.INT, type, u.line(), "Operator '-' wymaga int.");
                return Ast.Type.INT;
            }
            require(Ast.Type.BOOL, type, u.line(), "Operator '!' wymaga bool.");
            return Ast.Type.BOOL;
        }
        if (expr instanceof Ast.Binary b) {
            var l = checkExpr(b.left(), scope);
            var r = checkExpr(b.right(), scope);
            return switch (b.operator()) {
                case "+", "-", "*", "/", "%" -> {
                    requireBoth(Ast.Type.INT, l, r, b.line(), b.operator());
                    yield Ast.Type.INT;
                }
                case "<", "<=", ">", ">=" -> {
                    requireBoth(Ast.Type.INT, l, r, b.line(), b.operator());
                    yield Ast.Type.BOOL;
                }
                case "==", "!=" -> {
                    if (l != r) throw new CompilerException(b.line(), "Porównanie '" + b.operator()
                            + "' wymaga dwóch argumentów tego samego typu.");
                    yield Ast.Type.BOOL;
                }
                case "&&", "||" -> {
                    requireBoth(Ast.Type.BOOL, l, r, b.line(), b.operator());
                    yield Ast.Type.BOOL;
                }
                default -> throw new IllegalStateException("Nieznany operator: " + b.operator());
            };
        }
        throw new IllegalStateException("Nieobsługiwane wyrażenie.");
    }

    private static String typeName(Ast.Type type) { return type == Ast.Type.INT ? "int" : "bool"; }

    private static void require(Ast.Type expected, Ast.Type actual, int line, String description) {
        if (expected != actual) throw new CompilerException(line,
                description + " Oczekiwano " + typeName(expected) + ", otrzymano " + typeName(actual) + ".");
    }

    private static void requireBoth(Ast.Type type, Ast.Type left, Ast.Type right, int line, String op) {
        if (left != type || right != type) {
            throw new CompilerException(line, "Operator '" + op + "' wymaga dwóch wartości typu "
                    + typeName(type) + ".");
        }
    }

    private static boolean guaranteesReturn(Ast.Stmt s) {
        if (s instanceof Ast.ReturnStmt) return true;
        if (s instanceof Ast.Block b) {
            for (var stmt : b.statements()) {
                if (guaranteesReturn(stmt)) return true;
            }
            return false;
        }
        if (s instanceof Ast.IfStmt branch) {
            return branch.whenFalse() != null
                    && guaranteesReturn(branch.whenTrue()) && guaranteesReturn(branch.whenFalse());
        }
        // Pętla while nie musi wykonać się ani razu.
        return false;
    }

    private void findRecursion() {
        var visited = new HashSet<String>();
        var active = new HashSet<String>();
        for (var name : functions.keySet()) detectCycle(name, visited, active, new ArrayList<>());
    }

    private void detectCycle(String name, Set<String> visited, Set<String> active, ArrayList<String> path) {
        if (active.contains(name)) {
            path.add(name);
            throw new CompilerException("Wykryto rekurencję (nieobsługiwana przy rozwijaniu wywołań): "
                    + String.join(" -> ", path));
        }
        if (!visited.add(name)) return;
        active.add(name);
        path.add(name);
        for (var callee : calls.get(name)) detectCycle(callee, visited, active, path);
        path.remove(path.size() - 1);
        active.remove(name);
    }
}
