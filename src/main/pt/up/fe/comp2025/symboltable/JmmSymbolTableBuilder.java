package pt.up.fe.comp2025.symboltable;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.*;

import static pt.up.fe.comp2025.ast.Kind.*;

public class JmmSymbolTableBuilder {

    // In case we want to already check for some semantic errors during symbol table building.
    private List<Report> reports;

    public List<Report> getReports() {
        return reports;
    }

    private static Report newError(JmmNode node, String message) {
        return Report.newError(
                Stage.SEMANTIC,
                node.getLine(),
                node.getColumn(),
                message,
                null);
    }

    public JmmSymbolTable build(JmmNode root) {

        reports = new ArrayList<>();

        List<JmmNode> classDeclarations = root.getChildren(CLASS_DECL);
        var classDeclaration = classDeclarations.getFirst();
        String className = classDeclaration.get("name");
        String superClass = "";
        if (classDeclaration.hasAttribute("classExtend")){
            superClass = classDeclaration.get("classExtend");
        }
        var methods = buildMethods(classDeclaration);
        var returnTypes = buildReturnTypes(classDeclaration);
        var params = buildParams(classDeclaration);
        var locals = buildLocals(classDeclaration);
        var imports = buildImports(root);
        var fields = buildFields(classDeclaration);

        return new JmmSymbolTable(className, methods, returnTypes, params, locals,imports, superClass, fields);
    }


    private Map<String, Type> buildReturnTypes(JmmNode classDecl) {
        Map<String, Type> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");
            // Handle static void methods separately
            if (method.hasAttribute("boolstatic") && method.get("boolstatic").equals("static") &&
                    method.getChildren().isEmpty()) {
                map.put(name, new Type("void", false));
                continue;
            }

            // Ensure there's at least one child (return type)
            if (method.getNumChildren() > 0) {
                JmmNode returnTypeNode = method.getChild(0);
                String returnTypeName = returnTypeNode.get("name");
                boolean isArray = returnTypeNode.getKind().equals("ArrayType");
                map.put(name, new Type(returnTypeName, isArray));

            }
        }

        return map;
    }


    private Map<String, List<Symbol>> buildParams(JmmNode classDecl) {
        Map<String, List<Symbol>> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");
            var params = method.getChildren(PARAM).stream()
                    .map(param -> {
                        JmmNode typeChild = param.getChild(0);
                        String typeName = typeChild.get("name");
                        boolean isArray = typeChild.getKind().equals("ArrayType");
                        return new Symbol(new Type(typeName, isArray), param.get("name"));
                    })
                    .toList();

            map.put(name, params);
        }

        return map;
    }

    private Map<String, List<Symbol>> buildLocals(JmmNode classDecl) {

        var map = new HashMap<String, List<Symbol>>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");
            var locals = method.getChildren(VAR_DECL).stream()
                    .map(varDecl -> {
                        JmmNode typeChild = varDecl.getChild(0);
                        String typeName = typeChild.get("name");
                        boolean isArray = typeChild.getKind().equals("ArrayType");
                        return new Symbol(new Type(typeName, isArray), varDecl.get("name"));
                    })
                    .toList();


            map.put(name, locals);
        }

        return map;
    }

    private List<String> buildMethods(JmmNode classDecl) {

        var methods = classDecl.getChildren(METHOD_DECL).stream()
                .map(method -> method.get("name"))
                .toList();

        return methods;
    }

    private static List<String> buildImports(JmmNode root) {

        List<String> imports = new ArrayList<>();

        List<JmmNode> childrenRoot = root.getChildren();
        for (JmmNode child1 : childrenRoot){
            if(child1.getKind().equals("StmtImport")) {
                imports.add(child1.get("ID"));
            }
        }

        return imports;
    }



    private static List<Symbol> buildFields(JmmNode classDecl) {
        List<Symbol> fields = new ArrayList<>();

        for (var varDecl : classDecl.getChildren(VAR_DECL)) {
            JmmNode typeChild = varDecl.getChild(0);
            String typeName = typeChild.get("name");
            boolean isArray = typeChild.getKind().equals("ArrayType");

            fields.add(new Symbol(new Type(typeName, isArray), varDecl.get("name")));
        }

        return fields;
    }



}
