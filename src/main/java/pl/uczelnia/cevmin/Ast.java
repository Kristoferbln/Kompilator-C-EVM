package pl.uczelnia.cevmin;

import java.math.BigInteger;
import java.util.List;

/** Wewnętrzna reprezentacja programu (AST) po parsowaniu ANTLR. */
public final class Ast {
    private Ast() {}

    public enum Type { INT, BOOL }
    public record Program(List<Function> functions) {}
    public record Parameter(Type type, String name, int line) {}
    public record Function(Type type, String name, List<Parameter> params, Block body, int line) {}

    public sealed interface Stmt permits Block, VarDecl, Assign, IfStmt, WhileStmt, ReturnStmt, ExprStmt, Empty {
        int line();
    }
    public record Block(List<Stmt> statements, int line) implements Stmt {}
    public record VarDecl(Type type, String name, Expr initial, int line) implements Stmt {}
    public record Assign(String name, Expr value, int line) implements Stmt {}
    public record IfStmt(Expr condition, Stmt whenTrue, Stmt whenFalse, int line) implements Stmt {}
    public record WhileStmt(Expr condition, Stmt body, int line) implements Stmt {}
    public record ReturnStmt(Expr value, int line) implements Stmt {}
    public record ExprStmt(Expr value, int line) implements Stmt {}
    public record Empty(int line) implements Stmt {}

    public sealed interface Expr permits LiteralInt, LiteralBool, Variable, Call, Unary, Binary {
        int line();
    }
    public record LiteralInt(BigInteger value, int line) implements Expr {}
    public record LiteralBool(boolean value, int line) implements Expr {}
    public record Variable(String name, int line) implements Expr {}
    public record Call(String name, List<Expr> args, int line) implements Expr {}
    public record Unary(String operator, Expr value, int line) implements Expr {}
    public record Binary(String operator, Expr left, Expr right, int line) implements Expr {}
}
