package pl.uczelnia.cevmin;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Zamienia drzewo parsowania wygenerowane przez ANTLR4 w prosty AST. */
public final class AstBuilder {
    public Ast.Program build(MiniCParser.ProgramContext ctx) {
        var functions = new ArrayList<Ast.Function>();
        for (var f : ctx.functionDecl()) {
            var parameters = new ArrayList<Ast.Parameter>();
            if (f.parameters() != null) {
                for (var p : f.parameters().parameter()) {
                    parameters.add(new Ast.Parameter(type(p.type()), p.IDENT().getText(), line(p)));
                }
            }
            functions.add(new Ast.Function(type(f.type()), f.IDENT().getText(),
                    List.copyOf(parameters), block(f.block()), line(f)));
        }
        return new Ast.Program(List.copyOf(functions));
    }

    private Ast.Type type(MiniCParser.TypeContext ctx) {
        return ctx.INT() != null ? Ast.Type.INT : Ast.Type.BOOL;
    }

    private int line(org.antlr.v4.runtime.ParserRuleContext ctx) {
        return ctx.getStart().getLine();
    }

    private Ast.Block block(MiniCParser.BlockContext ctx) {
        var statements = new ArrayList<Ast.Stmt>();
        for (var s : ctx.statement()) statements.add(statement(s));
        return new Ast.Block(List.copyOf(statements), line(ctx));
    }

    private Ast.Stmt statement(MiniCParser.StatementContext ctx) {
        int ln = line(ctx);
        if (ctx.varDecl() != null) {
            var v = ctx.varDecl();
            return new Ast.VarDecl(type(v.type()), v.IDENT().getText(),
                    v.expr() == null ? null : expr(v.expr()), ln);
        }
        if (ctx.assignment() != null) {
            var a = ctx.assignment();
            return new Ast.Assign(a.IDENT().getText(), expr(a.expr()), ln);
        }
        if (ctx.ifStatement() != null) {
            var s = ctx.ifStatement();
            return new Ast.IfStmt(expr(s.expr()), statement(s.statement(0)),
                    s.statement().size() == 2 ? statement(s.statement(1)) : null, ln);
        }
        if (ctx.whileStatement() != null) {
            var s = ctx.whileStatement();
            return new Ast.WhileStmt(expr(s.expr()), statement(s.statement()), ln);
        }
        if (ctx.returnStatement() != null) {
            return new Ast.ReturnStmt(expr(ctx.returnStatement().expr()), ln);
        }
        if (ctx.block() != null) return block(ctx.block());
        if (ctx.expr() != null) return new Ast.ExprStmt(expr(ctx.expr()), ln);
        return new Ast.Empty(ln);
    }

    private Ast.Expr expr(MiniCParser.ExprContext ctx) {
        return logicOr(ctx.logicOr());
    }

    private Ast.Expr logicOr(MiniCParser.LogicOrContext ctx) {
        Ast.Expr result = logicAnd(ctx.logicAnd(0));
        for (int i = 1; i < ctx.logicAnd().size(); i++) {
            result = new Ast.Binary("||", result, logicAnd(ctx.logicAnd(i)), line(ctx));
        }
        return result;
    }

    private Ast.Expr logicAnd(MiniCParser.LogicAndContext ctx) {
        Ast.Expr result = equality(ctx.equality(0));
        for (int i = 1; i < ctx.equality().size(); i++) {
            result = new Ast.Binary("&&", result, equality(ctx.equality(i)), line(ctx));
        }
        return result;
    }

    private Ast.Expr equality(MiniCParser.EqualityContext ctx) {
        Ast.Expr result = comparison(ctx.comparison(0));
        for (int i = 1; i < ctx.comparison().size(); i++) {
            result = new Ast.Binary(ctx.getChild(2 * i - 1).getText(), result,
                    comparison(ctx.comparison(i)), line(ctx));
        }
        return result;
    }

    private Ast.Expr comparison(MiniCParser.ComparisonContext ctx) {
        Ast.Expr result = additive(ctx.additive(0));
        for (int i = 1; i < ctx.additive().size(); i++) {
            result = new Ast.Binary(ctx.getChild(2 * i - 1).getText(), result,
                    additive(ctx.additive(i)), line(ctx));
        }
        return result;
    }

    private Ast.Expr additive(MiniCParser.AdditiveContext ctx) {
        Ast.Expr result = multiplicative(ctx.multiplicative(0));
        for (int i = 1; i < ctx.multiplicative().size(); i++) {
            result = new Ast.Binary(ctx.getChild(2 * i - 1).getText(), result,
                    multiplicative(ctx.multiplicative(i)), line(ctx));
        }
        return result;
    }

    private Ast.Expr multiplicative(MiniCParser.MultiplicativeContext ctx) {
        Ast.Expr result = unary(ctx.unary(0));
        for (int i = 1; i < ctx.unary().size(); i++) {
            result = new Ast.Binary(ctx.getChild(2 * i - 1).getText(), result,
                    unary(ctx.unary(i)), line(ctx));
        }
        return result;
    }

    private Ast.Expr unary(MiniCParser.UnaryContext ctx) {
        if (ctx.unary() != null) {
            return new Ast.Unary(ctx.getChild(0).getText(), unary(ctx.unary()), line(ctx));
        }
        return primary(ctx.primary());
    }

    private Ast.Expr primary(MiniCParser.PrimaryContext ctx) {
        int ln = line(ctx);
        if (ctx.NUMBER() != null) {
            return new Ast.LiteralInt(new BigInteger(ctx.NUMBER().getText()), ln);
        }
        if (ctx.TRUE() != null) return new Ast.LiteralBool(true, ln);
        if (ctx.FALSE() != null) return new Ast.LiteralBool(false, ln);
        if (ctx.IDENT() != null) {
            String name = ctx.IDENT().getText();
            if (ctx.getChildCount() > 1) {
                var args = new ArrayList<Ast.Expr>();
                if (ctx.arguments() != null) {
                    for (var e : ctx.arguments().expr()) args.add(expr(e));
                }
                return new Ast.Call(name, List.copyOf(args), ln);
            }
            return new Ast.Variable(name, ln);
        }
        return expr(ctx.expr());
    }
}
