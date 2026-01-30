package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Utility methods regarding types.
 */
public class TypeUtils {


    private final JmmSymbolTable table;

    public TypeUtils(SymbolTable table) {
        this.table = (JmmSymbolTable) table;
    }

    public static Type newIntType() {
        return new Type("int", false);
    }

    public static Type convertType(JmmNode typeNode) {

        // TODO: When you support new types, this must be updated
        var name = typeNode.get("name");
        var isArray = false;

        return new Type(name, isArray);
    }


    /**
     * Gets the {@link Type} of an arbitrary expression.
     *
     * @param expr
     * @return
     */
    public Type getExprType(JmmNode expr) {

        // TODO: Update when there are new types
        //return new Type("int", false);
        var kind = Kind.fromString(expr.getKind());
        Type res = null;
        switch (kind){
            case BINARY_EXPR -> {
                if(Objects.equals(expr.get("op"), "<")){res = new Type("boolean", false);} else { res = new Type("int", false); }
            }
            case BOOL_EXPR, UNARY_OPERATION, TRUE_EXPR, FALSE_EXPR -> res = new Type("boolean", false);
            case NEW_ARRAY, ARRAY_INITIALIZER -> res = new Type("int", true);
            case ARRAY_ACCESS -> res = new Type("int", false);
            case ARRAY_LENGTH, INTEGER_LITERAL -> res = new Type("int", false);
            case METHOD_CALL -> res =  getMethodType(expr, table);
            case NEW_CLASS -> res = new Type(expr.get("name"), false);
            case VAR_REF_EXPR -> res = getVarRefExprType(expr, table);
            case PARENTHESIZED_EXPR -> res = getExprType(expr.getChild(0));
            case THIS_EXPR -> res = new Type(table.getClassName(), false);
        }
        return res;
    }

    protected Type getVarRefExprType( JmmNode varRef, SymbolTable table){
        String varRefName = varRef.get("name");
        Optional<JmmNode> ancestorMethod = varRef.getAncestor("MethodDecl");
        if (ancestorMethod.equals(Optional.empty())){
            List<Symbol> fields = table.getFields();
            for (Symbol f : fields) {
                if (Objects.equals(f.getName(), varRefName)) {
                    return f.getType();
                }
            }
        }

        JmmNode methodNode =ancestorMethod.get();
        String methodName = methodNode.get("name");

        // Var is a parameter, return
        for (Symbol param : table.getParameters(methodName) ){
            if (Objects.equals(param.getName(), varRefName)){
                return param.getType();
            }
        }

        // Var is a declared variable, return
        for (Symbol localVar : table.getLocalVariables(methodName)){
            if(Objects.equals(localVar.getName(), varRefName)){
                return localVar.getType();
            }
        }
        // if there is no parameter nor local variable, check if the variable used is a class field
        for (Symbol f : table.getFields()) {
            if (Objects.equals(f.getName(), varRefName)) {
                return f.getType();
            }
        }

        return null;
    }

    protected Type getParamType( JmmNode param){
        JmmNode typeParam = param.getChild(0);
        Kind kind = Kind.fromString(typeParam.getKind());
        Type pType = null;
        switch (kind){
            case GENERAL_TYPE -> pType = new Type(typeParam.get("name"), false);
            case ARRAY_TYPE -> pType = new Type(typeParam.get("name"), true);
            case VAR_ARGS_TYPE -> pType = new Type("varArgs", true);

        }
        return pType;
    }

    protected  Type getMethodType( JmmNode method, SymbolTable table){
        String name = method.get("methodName");
        List<String> methods = table.getMethods();
        Type res = null;
        for (String s : methods){
            if(s.equals(name)) {
                res = table.getReturnType(s);
            }
        }
        return res;

    }



}
