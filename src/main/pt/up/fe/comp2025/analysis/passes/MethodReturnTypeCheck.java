package pt.up.fe.comp2025.analysis.passes;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static pt.up.fe.comp2025.ast.Kind.*;

public class MethodReturnTypeCheck extends AnalysisVisitor {

    private String currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL,this::visitMethodDecl);
        addVisit(RETURN_STMT,this::visitReturn);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        currentMethod = method.get("name");
        if(method.getChild(0).getKind().equals("VoidType")) {
            return null;
        }
        if(currentMethod.equals("main")) {
            if(!method.getChild(0).getKind().equals("VoidType")) {
                var message = String.format("main Method must be of type void.");
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        method.getLine(),
                        method.getColumn(),
                        message,
                        null)
                );
                return null;
            }
        }
        if(method.getChild(0).getKind().equals("ArrayType") || method.getChild(0).getKind().equals("GeneralType") ){
            var retType = method.getChild(0).get("name");
            if(!retType.equals("boolean") && !retType.equals("int") && !retType.equals("String") && !retType.equals(table.getClassName()) ){
                if(!table.getImports().stream().anyMatch(variable -> variable.equals(retType))){
                    // Create error report
                    var message = String.format("Method '%s' has an unknown type '%s'", currentMethod, retType);
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            method.getLine(),
                            method.getColumn(),
                            message,
                            null)
                    );
                    return null;
                }
            }
        }
        List<JmmNode> children = method.getChildren();
        // Check for unreachable code after RETURN STMT
        for ( int i = 0; i < children.size(); i++){
            JmmNode child = children.get(i);
            if (child.getKind().equals("ReturnStmt") && (i < children.size()-1) ){
                var message = String.format("Unreachable code after %s.", child);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        method.getLine(),
                        method.getColumn(),
                        message,
                        null)
                );
                return null;

            }
        }
        
        if(!method.getChild(method.getChildren().size() - 1).getKind().equals("ReturnStmt")) {
            var message = String.format("In method '%s' the last statement must be the return statement.", currentMethod);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    method.getLine(),
                    method.getColumn(),
                    message,
                    null)
            );
        }
        return null;
    }
    private Void visitReturn(JmmNode ReturnStmt, SymbolTable table) {
        // Check if return is inside the method's scope
        JmmNode parent = ReturnStmt.getParent();
        if(!parent.getKind().equals("MethodDecl")){
            // Create error report
            var message = String.format("Return statement inside block not allowed.");
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    ReturnStmt.getLine(),
                    ReturnStmt.getColumn(),
                    message,
                    null)
            );
            return null;

        }
        if(parent.getChild(0).getKind().equals("VoidType")){
            // Create error report
            var message = String.format("Void method should not have a return statement.");
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    ReturnStmt.getLine(),
                    ReturnStmt.getColumn(),
                    message,
                    null)
            );

            return null;

        }

        Type returnType = table.getReturnType(currentMethod);
        if(getExprType(ReturnStmt.getChild(0),table) == null){
            return null;
        }
        if(returnType.equals(getExprType(ReturnStmt.getChild(0),table))){
            return null;
        }

        // Create error report
        var message = String.format("Incompatible return statement type '%s' with '%s'.", getExprType(ReturnStmt.getChild(0),table), returnType);
        addReport(Report.newError(
                Stage.SEMANTIC,
                ReturnStmt.getLine(),
                ReturnStmt.getColumn(),
                message,
                null)
        );

        return null;
    }

}
