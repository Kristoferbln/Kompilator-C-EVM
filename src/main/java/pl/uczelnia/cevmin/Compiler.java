package pl.uczelnia.cevmin;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.RecognitionException;

/** Kompletny potok: tekst C -> lexer -> parser -> AST -> semantyka -> EVM. */
public final class Compiler {
    public record Result(byte[] bytecode, String assembly, String hex) {}

    public Result compile(String source) {
        var lexer = new MiniCLexer(CharStreams.fromString(source));
        lexer.removeErrorListeners();
        lexer.addErrorListener(ErrorListener.INSTANCE);
        var tokens = new CommonTokenStream(lexer);
        var parser = new MiniCParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(ErrorListener.INSTANCE);
        var tree = parser.program();
        var ast = new AstBuilder().build(tree);
        var functions = new SemanticAnalyzer().analyze(ast);
        var generated = new EvmCodeGenerator(functions).generate();
        return new Result(generated.bytecode(), generated.assembly(), generated.hex());
    }

    private static final class ErrorListener extends BaseErrorListener {
        private static final ErrorListener INSTANCE = new ErrorListener();
        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                int line, int charPositionInLine, String msg, RecognitionException e) {
            throw new CompilerException(line, "Błąd składni (kolumna " + (charPositionInLine + 1)
                    + "): " + msg);
        }
    }
}
