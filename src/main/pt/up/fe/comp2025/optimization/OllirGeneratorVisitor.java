package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;


import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;


import static pt.up.fe.comp2025.ast.Kind.*;

/**
 * Generates OLLIR code from JmmNodes that are not expressions.
 */
public class OllirGeneratorVisitor extends AJmmVisitor<Void, String> {

    private static final String SPACE = " ";
    private static final String SPACE3 = "   ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";
    private final String NL = "\n";
    private final String L_BRACKET = " {\n";
    private final String R_BRACKET = "}\n";


    private final SymbolTable table;

    private final TypeUtils types;


    private final OllirExprGeneratorVisitor exprVisitor;

    public OllirGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        exprVisitor = new OllirExprGeneratorVisitor(table);
    }

    @Override
    protected void buildVisitor() {

        addVisit(PROGRAM, this::visitProgram);
        addVisit(CLASS_DECL, this::visitClass);
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(PARAM, this::visitParam);
        addVisit(RETURN_STMT, this::visitReturn);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(IF_ELSE_STMT, this::visitIfElseStmt);
        addVisit(WHILE_STMT, this::visitWhileStmt);
        addVisit(VAR_DECL, this::visitVarDecl);
        addVisit(IMPORT_DECL, this::visitImportDecl);
        addVisit(EXPR_STMT, this::visitExprStmt);
        addVisit(BLOCK_STMT, this::visitBlockStmt);

        setDefaultVisit(this::defaultVisit);
    }

    private String visitBlockStmt(JmmNode node, Void unused) {
        return node.getChildren().stream()
                .map(this::visit)
                .collect(Collectors.joining());
    }

    private String visitExprStmt(JmmNode blockNode, Void unused) {
        StringBuilder blockCode = new StringBuilder();
        for (var blockChild : blockNode.getChildren()) {
            blockCode.append(exprVisitor.visit(blockChild).getCode());
        }

        return blockCode.toString();
    }

    private String visitVarDecl(JmmNode varDeclNode, Void unused) {

        StringBuilder varDeclBuilder = new StringBuilder();
        String ollirTypeString;

        ollirTypeString = OptUtils.toOllirType(new Type(varDeclNode.getChild(0).get("name"), false));

        var varIdentifier = varDeclNode.get("name");
        var isField = varDeclNode.getParent().getKind().equals(CLASS_DECL.getNodeName());

        if (isField) {
            varDeclBuilder.append(".field public ")
                    .append(varIdentifier)
                    .append(ollirTypeString)
                    .append(END_STMT);
        } else {
            varDeclBuilder.append(END_STMT);
        }

        return varDeclBuilder.toString();
    }

    private String visitImportDecl(JmmNode importNode, Void unused) {

        StringBuilder code = new StringBuilder();

        var importPath = importNode.get("ID");

        String IMPORT = "import";
        code.append(IMPORT).append(SPACE)
                .append(importPath)
                .append(END_STMT);

        return code.toString();
    }

    private String visitIfElseStmt(JmmNode ifNode, Void unused) {
        StringBuilder ifElseCode = new StringBuilder();

        var ifConditionResult = exprVisitor.visit(ifNode.getChild(0));

        // Defensive: only get child(0) if there is one
        JmmNode thenBlockNode = ifNode.getChild(1);
        JmmNode elseBlockNode = ifNode.getChild(2);

        String ifElseBlock = elseBlockNode.getChildren().isEmpty() ? "" : visit(elseBlockNode.getChild(0));
        String ifThenBlock = thenBlockNode.getChildren().isEmpty() ? "" : visit(thenBlockNode.getChild(0));

        int label = OptUtils.nextLabel();
        String thenLabel = "then" + label;
        String endLabel = "endif" + label;

        ifElseCode.append(ifConditionResult.getComputation());
        ifElseCode.append(SPACE3);
        ifElseCode.append("if (").append(ifConditionResult.getCode()).append(") goto ").append(thenLabel).append(END_STMT);

        ifElseCode.append(ifElseBlock);
        ifElseCode.append("goto ").append(endLabel).append(END_STMT);

        ifElseCode.append(thenLabel).append(":").append(NL);
        ifElseCode.append(ifThenBlock);
        ifElseCode.append(endLabel).append(":").append(NL);

        return ifElseCode.toString();
    }


    private String visitWhileStmt(JmmNode whileNode, Void unused) {
        StringBuilder whileCode = new StringBuilder();

        var whileConditionResult = exprVisitor.visit(whileNode.getChild(0));
        var whileBodyCode = visit(whileNode.getChild(1));

        int label = OptUtils.nextWhileLabel();

        whileCode.append("whileCond").append(label).append(":").append(NL);
        whileCode.append(whileConditionResult.getComputation()).append(NL);
        whileCode.append("if (!.bool ").append(whileConditionResult.getCode()).append(") goto whileEnd").append(label).append(END_STMT);
        whileCode.append(whileBodyCode).append(NL);
        whileCode.append("goto whileCond").append(label).append(END_STMT);
        whileCode.append("whileEnd").append(label).append(":").append(NL);

        return whileCode.toString();
    }


    private String visitAssignStmt(JmmNode node, Void unused) {

        var lhs = exprVisitor.visit(node.getChild(0));
        var rhs = exprVisitor.visit(node.getChild(1));

        StringBuilder code = new StringBuilder();
        JmmNode rigthNode = node.getChild(1);
        JmmNode leftNode = node.getChild(0);

        Type thisType = types.getExprType(leftNode);
        String typeString = OptUtils.toOllirType(thisType);
        String varCode = lhs.getCode();


        if (rigthNode.getKind().equals("VarRefExpr")) {
            String varName = rigthNode.get("name");

            String methodName = node.getAncestor("MethodDecl").get().get("name");
            List<Symbol> params = table.getParameters(methodName);
            List<Symbol> locals = table.getLocalVariables(methodName);
            List<Symbol> fields = table.getFields();

            boolean isParam = params.stream().anyMatch(p -> p.getName().equals(varName));
            boolean isLocal = locals.stream().anyMatch(l -> l.getName().equals(varName));
            boolean isField = fields.stream().anyMatch(f -> f.getName().equals(varName));

            if (isField && !isParam && !isLocal) {
                code.append(varCode).append(SPACE)
                        .append(ASSIGN).append(typeString).append(SPACE)
                .append("getfield(this, ")
                        .append(varName).append(typeString).append(")").append(typeString).append(";\n");
                return code.toString();
            }
        }

        code.append(rhs.getComputation());

        if (leftNode.getKind().equals("VarRefExpr")) {
            String varName = leftNode.get("name");

            String methodName = node.getAncestor("MethodDecl").get().get("name");
            List<Symbol> params = table.getParameters(methodName);
            List<Symbol> locals = table.getLocalVariables(methodName);
            List<Symbol> fields = table.getFields();

            boolean isParam = params.stream().anyMatch(p -> p.getName().equals(varName));
            boolean isLocal = locals.stream().anyMatch(l -> l.getName().equals(varName));
            boolean isField = fields.stream().anyMatch(f -> f.getName().equals(varName));

            if (isField && !isParam && !isLocal) {
                code.append("putfield(this, ")
                        .append(varName).append(typeString).append(", ")
                        .append(rhs.getCode()).append(").V;\n");
                return code.toString();
            }
        }
        code.append(varCode).append(SPACE)
                .append(ASSIGN).append(typeString).append(SPACE)
                .append(rhs.getCode()).append(";\n");

        return code.toString();
    }



    private String visitReturn(JmmNode node, Void unused) {
        // TODO: Hardcoded for int type, needs to be expanded

        String methodName = node.getAncestor(METHOD_DECL).map(method -> method.get("name")).orElseThrow();
        Type retType = table.getReturnType(methodName);

        StringBuilder code = new StringBuilder();

        var expr = node.getNumChildren() > 0 ? exprVisitor.visit(node.getChild(0)) : OllirExprResult.EMPTY;

        code.append(expr.getComputation());
        code.append("ret");
        code.append(OptUtils.toOllirType(retType));
        code.append(SPACE);

        code.append(expr.getCode());

        code.append(END_STMT);

        return code.toString();
    }


    private String visitParam(JmmNode node, Void unused) {
        JmmNode child = node.getChild(0);
        var typeCode = OptUtils.toOllirType(child);
        var id = node.get("name");
        if(child.getKind().equals("ArrayType")){
            return id + ".array" + typeCode;
        }
        return id + typeCode;
    }


    private String visitMethodDecl(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder(".method ");

        boolean isPublic = node.getBoolean("ispublic", false);

        if (isPublic) {
            code.append("public ");
        }
        if (node.getBoolean("boolstatic", false)) {
            code.append("static ");
        }


        // name
        var name = node.get("name");
        code.append(name);

        // params
        var paramaters = node.getChildren(PARAM);
        code.append("(");
        code.append(String.join(", ", paramaters.stream()
                .map(this::visit)
                .toList()));
        code.append(")");

        // type

        var retType = node.get("name").equals("main")
                ? ".V"
                : OptUtils.toOllirType(new Type(node.getChild(0).get("name"),
                node.getChild(0).getKind().equals("ArrayType")));

        code.append(retType);
        code.append(L_BRACKET);

        for (int i = paramaters.size() + 1; i < node.getNumChildren(); i++) {
            var child = node.getChild(i);
            if (!child.getKind().equals(VAR_DECL.getNodeName())) {
                code.append(visit(child));
            }
        }

        if (retType.equals(".V")){
            code.append(NL);
            code.append("ret.V;");
        }

        code.append(R_BRACKET);
        code.append(NL);

        return code.toString();
    }


    private String visitClass(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        code.append(NL);
        code.append(table.getClassName());
        node.getOptional("classExtend").ifPresent(extend ->
                code.append(" extends ").append(extend)
        );

        code.append(L_BRACKET).append(NL);

        node.getChildren(VAR_DECL).forEach(field -> code.append(visit(field)).append(NL));
        code.append(buildConstructor()).append(NL);

        node.getChildren(METHOD_DECL).forEach(method -> code.append(visit(method)));

        code.append(R_BRACKET);
        return code.toString();
    }

    private String buildConstructor() {

        return """
                .construct %s().V {
                    invokespecial(this, "<init>").V;
                }
                """.formatted(table.getClassName());
    }


    private String visitProgram(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        node.getChildren().stream()
                .map(this::visit)
                .forEach(code::append);

        return code.toString();
    }

    /**
     * Default visitor. Visits every child node and return an empty string.
     *
     * @param node
     * @param unused
     * @return
     */
    private String defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return "";
    }
}