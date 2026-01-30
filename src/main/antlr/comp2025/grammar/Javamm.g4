grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

INTEGER : [0] | ([1-9][0-9]*) ;
ID : [a-zA-Z_$] [a-zA-Z0-9_$]* ;

SINGLECOMMENT : '//' .*? '\n' -> skip ;
MULTICOMMENT : '/*' .*? '*/' -> skip ;

WS : [ \t\n\r\f]+ -> skip ;

program
    : (importDecl)* classDecl EOF
    ;

importDecl
    :
    'import' lib+=ID ( '.' lib+=ID )* ';' #StmtImport
    ;

classDecl
    : 'class' name=ID ('extends' classExtend=ID)? '{' varDecl* methodDecl* '}'
    ;

varDecl
    : type name=ID ';'
    ;

type
    : name= ('int' | 'boolean' | ID) '[' ']' #ArrayType
    | name= ('int' | 'boolean' | ID)  #GeneralType
    | name= 'int' '...' #VarArgsType
    | name= 'void' #VoidType
    ;

methodDecl locals[boolean boolstatic=false, boolean ispublic=false;]
    : ('public'{$ispublic=true;})? ('static' {$boolstatic=true;})?
        type name=ID
        '(' (param (',' param)*)? ')''{' (varDecl)*(stmt)* '}'
    ;

param
    : type name=ID
    ;

stmt
    : '{' stmt* '}' #BlockStmt
    | 'if' '(' expr ')' stmt 'else' stmt #IfElseStmt
    | 'while' '(' expr ')' stmt  #WhileStmt
    | expr '=' expr ';' #AssignStmt
    | 'return' expr ';' #ReturnStmt
    | expr ';' #ExprStmt
    ;



expr
    : 'new' 'int' '[' expr ']'                       #NewArray
    | 'new' name=ID '(' ')'                          #NewClass
    | '[' ( expr ( ',' expr )* )? ']'                 #ArrayInitializer
    | '(' expr ')'                                   #ParenthesizedExpr
    | value=INTEGER                                  #IntegerLiteral
    | name='true'                                    #TrueExpr
    | name='false'                                   #FalseExpr
    | name=ID                                        #VarRefExpr
    | name='this'                                    #ThisExpr
    | expr '[' expr ']'                              #ArrayAccess
    | expr '.' property=ID                           #ArrayLength
    | expr '.' methodName=ID '(' ( expr ( ',' expr )* )? ')' #MethodCall
    | op='!' expr                                    #UnaryOperation
    | expr op=('*'|'/') expr                         #BinaryExpr
    | expr op=('+'|'-') expr                         #BinaryExpr
    | expr op='<' expr                               #BinaryExpr
    | expr ('&&') expr                               #BoolExpr
    ;



