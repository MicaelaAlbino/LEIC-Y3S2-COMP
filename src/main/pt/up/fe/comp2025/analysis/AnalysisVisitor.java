package pt.up.fe.comp2025.analysis;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;


/**
 * Implementation of AnalysisPass that automatically visits nodes using preorder traversal.
 */
public abstract class AnalysisVisitor extends PreorderJmmVisitor<SymbolTable, Void> implements AnalysisPass {

    private List<Report> reports;
    public AnalysisVisitor() {
        reports = new ArrayList<>();
        setDefaultValue(() -> null);
    }

    protected void addReport(Report report) {
        reports.add(report);
    }

    protected List<Report> getReports() {
        return reports;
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

    protected Type getExprType( JmmNode expr, SymbolTable table){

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
            case PARENTHESIZED_EXPR -> res = getExprType(expr.getChild(0), table);
            case THIS_EXPR -> res = new Type(table.getClassName(), false);
        }
        return res;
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

    @Override
    public List<Report> analyze(JmmNode root, SymbolTable table) {
        // Visit the node
        visit(root, table);

        // Return reports
        return getReports();
    }

    public Report newError(JmmNode node, String message) {
        return Report.newError(
                Stage.SEMANTIC,
                node.getLine(),
                node.getColumn(),
                message,
                null);
    }
}
