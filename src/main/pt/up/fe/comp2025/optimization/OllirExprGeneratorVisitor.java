package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.ArrayList;
import java.util.List;

import static pt.up.fe.comp2025.ast.Kind.*;

public class OllirExprGeneratorVisitor extends PreorderJmmVisitor<Void, OllirExprResult> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";

    private final SymbolTable table;
    private final TypeUtils types;
    private final OptUtils ollirTypes;

    public OllirExprGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
    }

    @Override
    protected void buildVisitor() {
        addVisit(INTEGER_LITERAL, this::visitInteger);
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        addVisit(PARENTHESIZED_EXPR, this::visitParenthesis);
        addVisit(BINARY_EXPR, this::visitBinExpr);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit(ARRAY_ACCESS, this::visitArrayAccess);
        addVisit(ARRAY_LENGTH, this::visitArrayLength);
        addVisit(NEW_ARRAY, this::visitNewArray);
        addVisit(BOOL_EXPR, this::visitBoolExpr);
        addVisit(TRUE_EXPR, this::visitTrueExpr);
        addVisit(FALSE_EXPR, this::visitFalseExpr);
        addVisit(NEW_CLASS, this::visitNewClass);
        addVisit(ARRAY_INITIALIZER, this::visitArrayInitializer);
        addVisit(UNARY_OPERATION, this::visitUnaryOperation);
        addVisit(THIS_EXPR, this::visitThisExpr);




        setDefaultVisit(this::defaultVisit);
    }



    private OllirExprResult visitUnaryOperation(JmmNode node, Void unused) {
        var child = visit(node.getChild(0));
        String type = OptUtils.toOllirType(types.getExprType(node));
        String temp = ollirTypes.nextTemp();

        StringBuilder code = new StringBuilder(child.getComputation());
        code.append(temp).append(type).append(SPACE).append(ASSIGN).append(type).append(SPACE)
                .append("!").append(type).append(SPACE).append(child.getCode())
                .append(END_STMT);

        return new OllirExprResult(temp + type, code.toString());
    }


    private OllirExprResult visitArrayInitializer(JmmNode node, Void unused) {
        var values = node.getChildren();
        String type = OptUtils.toOllirType(types.getExprType(node));
        String elementType = ".i32";

        String tempArray = ollirTypes.nextTemp();
        StringBuilder code = new StringBuilder();

        code.append(tempArray).append(type).append(SPACE).append(ASSIGN).append(type)
                .append(SPACE).append("new(array, ").append(values.size()).append(type)
                .append(")").append(type).append(END_STMT);


        for (int i = 0; i < values.size(); i++) {
            var valResult = visit(values.get(i));
            code.append(valResult.getComputation());
            code.append(tempArray).append("[").append(i).append(elementType).append("]")
                    .append(elementType).append(SPACE).append(ASSIGN).append(elementType).append(SPACE)
                    .append(valResult.getCode()).append(END_STMT);
        }

        return new OllirExprResult(tempArray + type, code.toString());
    }


    private OllirExprResult visitThisExpr(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();

        computation.append("this.").append(node.getAncestor("ClassDecl").get().get("name"));

        return new OllirExprResult(computation.toString());
    }


    private OllirExprResult visitNewClass(JmmNode node, Void unused) {
        String className = node.get("name");
        String ollirType = "." + className;
        String varName = ollirTypes.nextTemp();

        String code = varName + ollirType + " :=." + className + " new(" + className + ")" + ollirType + ";\n" +
                "invokespecial(" + varName + ollirType + ", \"<init>\").V;\n";

        return new OllirExprResult(varName + ollirType, code);
    }

    private OllirExprResult visitFalseExpr(JmmNode node, Void unused) {
        Type type = types.getExprType(node);
        return new OllirExprResult("0" + OptUtils.toOllirType(type));
    }

    private OllirExprResult visitTrueExpr(JmmNode node, Void unused) {
        Type type = types.getExprType(node);
        return new OllirExprResult("1" + OptUtils.toOllirType(type));
    }

    private OllirExprResult visitBoolExpr(JmmNode node, Void unused) {
        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        String varName = ollirTypes.nextTemp();
        int label = ollirTypes.nextLabel();
        String thenLabel = "then" + label;
        String endLabel = "endif" + label;

        String code = lhs.getComputation() +
                "if (" + lhs.getCode() + ") goto " + thenLabel + ";\n" +
                varName + ".bool :=.bool 0.bool;\n" +
                "goto " + endLabel + ";\n" +
                thenLabel + ":\n" +
                rhs.getComputation() +
                varName + ".bool :=.bool " + rhs.getCode() + ";\n" +
                endLabel + ":\n";

        return new OllirExprResult(varName + ".bool", code);
    }

    private OllirExprResult visitArrayLength(JmmNode node, Void unused) {
        var arrayExpr = visit(node.getChild(0));
        String type = OptUtils.toOllirType(types.getExprType(node));
        String var = ollirTypes.nextTemp();
        String code = arrayExpr.getComputation() +
                var + type + SPACE + ASSIGN + type + SPACE +
                "arraylength(" + arrayExpr.getCode() + ")" + type + END_STMT;
        return new OllirExprResult(var + type, code);
    }

    private OllirExprResult visitParenthesis(JmmNode node, Void unused) {
        return visit(node.getChild(0));
    }

    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        String methodName = node.get("methodName");
        String quotedMethodName = "\"" + methodName + "\"";
        var methodReturnType = table.getReturnType(methodName);
        if (methodReturnType == null) methodReturnType = new Type("void", false);
        var ollirReturnType = OptUtils.toOllirType(methodReturnType);
        StringBuilder computation = new StringBuilder();
        StringBuilder argsCode = new StringBuilder();

        // Process all argument expressions
        List<OllirExprResult> allArgs = new ArrayList<>();
        for (JmmNode child : node.getChildren()) {
            allArgs.add(visit(child));
        }

        for (int i = 1; i < allArgs.size(); i++) {
            computation.append(allArgs.get(i).getComputation());
            if (i > 1) argsCode.append(", ");
            argsCode.append(allArgs.get(i).getCode());
        }

        var firstArg = visit(node.getChild(0)); // receiver object or class name
        computation.append(firstArg.getComputation());
        boolean isStatic = isExternalClass(node);
        if (isStatic) {
            // Static method: invokestatic(className, "method", args...).retType
            String className = node.getChild(0).get("name");
            computation.append("invokestatic(")
                    .append(className).append(", ")
                    .append(quotedMethodName);
            if (!argsCode.isEmpty()) {
                computation.append(", ").append(argsCode);
            }
            computation.append(")").append(ollirReturnType).append(END_STMT);
            return new OllirExprResult(computation.toString());
        } else {
            // Virtual method call
            String receiver = firstArg.getCode();
            if (!methodReturnType.getName().equals("void")) {
                String tempVar = ollirTypes.nextTemp() + ollirReturnType;
                computation.append(tempVar).append(SPACE).append(ASSIGN).append(ollirReturnType)
                        .append(SPACE).append("invokevirtual(").append(receiver).append(", ")
                        .append(quotedMethodName);
                if (!argsCode.isEmpty()) {
                    computation.append(", ").append(argsCode);
                }
                computation.append(")").append(ollirReturnType).append(END_STMT);
                return new OllirExprResult(tempVar, computation.toString());
            } else {
                computation.append("invokevirtual(").append(receiver).append(", ")
                        .append(quotedMethodName);
                if (!argsCode.isEmpty()) {
                    computation.append(", ").append(argsCode);
                }
                computation.append(")").append(ollirReturnType).append(END_STMT);
                return new OllirExprResult(computation.toString());
            }
        }
    }


    private boolean isExternalClass(JmmNode node) {
        String name = getReceiverName(node.getChild(0));
        if (name == null) return false;
        return table.getImports().stream()
                .map(imp -> imp.contains("/") ? imp.substring(imp.lastIndexOf("/") + 1) : imp)
                .anyMatch(imp -> imp.equals(name));
    }


    private String getReceiverName(JmmNode node) {
        JmmNode current = node;

        while (current != null && current.getKind().equals("ParenthesizedExpr")) {
            if (current.getNumChildren() == 0) break;
            current = current.getChild(0);
        }
        return current.get("name");
    }


    private OllirExprResult visitArrayAccess(JmmNode node, Void unused) {
        var arr = visit(node.getChild(0));
        var idx = visit(node.getChild(1));
        var type = OptUtils.toOllirType(types.getExprType(node));
        //System.out.println("array access: " + node.getChild(0) +  ", index: " + node.getChild(1) );
        if (isArrayStoreContext(node)) {
            return new OllirExprResult(node.getChild(0).get("name") + "[" + idx.getCode() + "]" + type,
                    arr.getComputation() + idx.getComputation());
        }

        String var = ollirTypes.nextTemp();
        String code = arr.getComputation() + idx.getComputation() +
                var + type + SPACE + ASSIGN + type + SPACE +
                arr.getCode() + "[" + idx.getCode() + "]" + type + END_STMT;

        return new OllirExprResult(var + type, code);
    }

    private boolean isArrayStoreContext(JmmNode node) {
        var parent = node.getParent();
        return parent != null && parent.getKind().equals("AssignStmt") && parent.getChildren().getFirst() == node;
    }

    private OllirExprResult visitNewArray(JmmNode node, Void unused) {
        var size = visit(node.getChild(0));
        var type = OptUtils.toOllirType(types.getExprType(node));
        var var = ollirTypes.nextTemp();
        String code = size.getComputation() +
                var + type + SPACE + ASSIGN + type + SPACE +
                "new(array, " + size.getCode() + ")" + type + END_STMT;
        return new OllirExprResult(var + type, code);
    }

    private OllirExprResult visitInteger(JmmNode node, Void unused) {
        return new OllirExprResult(node.get("value") + ".i32");
    }

    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {
        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));
        //System.out.println("BIN EXPR: " + node.getChild(0) +  ", index: " + node.getChild(1) );

        String type = OptUtils.toOllirType(types.getExprType(node));
        String var = ollirTypes.nextTemp();
        String comp = lhs.getComputation() + rhs.getComputation();
        String code = comp +
                var + type + SPACE + ASSIGN + type + SPACE +
                lhs.getCode() + SPACE + node.get("op") + type + SPACE + rhs.getCode() + END_STMT;
        return new OllirExprResult(var + type, code);
    }

    private OllirExprResult visitVarRef(JmmNode node, Void unused) {
        String name = node.get("name");
        Type type = types.getExprType(node) != null ? types.getExprType(node) : new Type("void", false);
        String ollirType = OptUtils.toOllirType(type);

        String method = node.getAncestor("MethodDecl").get().get("name");
        List<Symbol> locals = table.getLocalVariables(method);
        List<Symbol> params = table.getParameters(method);
        List<Symbol> fields = table.getFields();

        boolean isParam = params.stream().anyMatch(p -> p.getName().equals(name));
        boolean isLocal = locals.stream().anyMatch(l -> l.getName().equals(name));
        boolean isField = fields.stream().anyMatch(f -> f.getName().equals(name));

        if (isField && !isParam && !isLocal) {
            String var = ollirTypes.nextTemp();
            String code = var + ollirType + SPACE + ASSIGN + ollirType + SPACE +
                    "getfield(this, " + name + ollirType + ")" + ollirType + END_STMT;
            return new OllirExprResult(var + ollirType, code);
        }

        return new OllirExprResult(name + ollirType);
    }

    private OllirExprResult defaultVisit(JmmNode node, Void unused) {
        for (var child : node.getChildren()) visit(child);
        return OllirExprResult.EMPTY;
    }
}
