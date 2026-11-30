grammar MiniC;

// Uproszczony podzbior C. Struktura reguł inspirowana gramatykami C z antlr/grammars-v4.
// Uwaga: nie jest to pelna gramatyka ISO C (brak wskaznikow, tablic, preprocesora itd.).
program       : functionDecl+ EOF ;
functionDecl  : type IDENT '(' parameters? ')' block ;
parameters    : parameter (',' parameter)* ;
parameter     : type IDENT ;
type          : INT | BOOL ;
block         : '{' statement* '}' ;
statement     : varDecl ';'
              | assignment ';'
              | ifStatement
              | whileStatement
              | returnStatement ';'
              | expr ';'
              | block
              | ';'
              ;
varDecl       : type IDENT ('=' expr)? ;
assignment    : IDENT '=' expr ;
ifStatement   : IF '(' expr ')' statement (ELSE statement)? ;
whileStatement: WHILE '(' expr ')' statement ;
returnStatement: RETURN expr ;

expr          : logicOr ;
logicOr       : logicAnd ('||' logicAnd)* ;
logicAnd      : equality ('&&' equality)* ;
equality      : comparison (('==' | '!=') comparison)* ;
comparison    : additive (('<' | '<=' | '>' | '>=') additive)* ;
additive      : multiplicative (('+' | '-') multiplicative)* ;
multiplicative: unary (('*' | '/' | '%') unary)* ;
unary         : ('-' | '!') unary | primary ;
primary       : NUMBER
              | TRUE
              | FALSE
              | IDENT '(' arguments? ')'
              | IDENT
              | '(' expr ')'
              ;
arguments     : expr (',' expr)* ;

INT           : 'int' ;
BOOL          : 'bool' ;
IF            : 'if' ;
ELSE          : 'else' ;
WHILE         : 'while' ;
RETURN        : 'return' ;
TRUE          : 'true' ;
FALSE         : 'false' ;
NUMBER        : '0' | [1-9] [0-9]* ;
IDENT         : [a-zA-Z_] [a-zA-Z_0-9]* ;
LINE_COMMENT  : '//' ~[\r\n]* -> skip ;
BLOCK_COMMENT : '/*' .*? '*/' -> skip ;
WS            : [ \t\r\n]+ -> skip ;
