package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;

/**
 * Checks if the type of the expression in a return statement is compatible with the method return type.
 *
 * @author JBispo
 */
public class VarDeclCheck extends AnalysisVisitor {

    private String currentMethod;

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        addVisit(Kind.VAR_DECL, this::visitVarDecl);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        currentMethod = method.get("name");
        return null;
    }

    private Void visitVarDecl(JmmNode varDecl, SymbolTable table) {
        //SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        var varName = varDecl.get("name");
        if(varDecl.getChild(0).getKind().equals("VoidType")){
            var message = String.format("Variable: '%s' cannot have void type", varName);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    varDecl.getLine(),
                    varDecl.getColumn(),
                    message,
                    null)
            );
        }
        if(varDecl.getChild(0).getKind().equals("ArrayType") || varDecl.getChild(0).getKind().equals("GeneralType") ){
            var varType = varDecl.getChild(0).get("name");
            if(!varType.equals("boolean") && !varType.equals("int") && !varType.equals("String") && !varType.equals(table.getClassName()) ){
                if(!table.getImports().stream().anyMatch(variable -> variable.equals(varType))){
                    // Create error report
                    var message = String.format("Variable: '%s' has an unknown type '%s'", varName, varType);
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            varDecl.getLine(),
                            varDecl.getColumn(),
                            message,
                            null)
                    );
                    return null;
                }
            }
        }
        if (currentMethod == null){
            if (table.getFields().stream().filter(field -> field.getName().equals(varName)).count() > 1) {
                // Create error report
                var message = String.format("Variable: '%s' is already defined", varName);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        varDecl.getLine(),
                        varDecl.getColumn(),
                        message,
                        null)
                );
                return null;
            }

        }
        else {
            // Check if exists a parameter or variable declaration with the same name as the variable reference

            // Var is a parameter, error double declaration
            if (table.getParameters(currentMethod).stream()
                    .anyMatch(param -> param.getName().equals(varName))) {
                // Create error report
                var message = String.format("Variable: '%s' is already defined", varName);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        varDecl.getLine(),
                        varDecl.getColumn(),
                        message,
                        null)
                );
                return null;
            }
            // if there are multiple declarations of the same variable error double declaration
            if (table.getLocalVariables(currentMethod).stream()
                    .filter(param -> param.getName().equals(varName)).count() > 1) {
                // Create error report
                var message = String.format("Variable: '%s' is already defined", varName);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        varDecl.getLine(),
                        varDecl.getColumn(),
                        message,
                        null)
                );
                return null;
            }

        }

        return null;
    }


}
