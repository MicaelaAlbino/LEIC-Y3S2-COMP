package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

/**
 * Checks if the type of the expression in a return statement is compatible with the method return type.
 *
 * @author JBispo
 */
public class UndeclaredVariable extends AnalysisVisitor {

    private String currentMethod;
    private Boolean isStatic;
    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        addVisit(Kind.VAR_REF_EXPR, this::visitVarRefExpr);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        currentMethod = method.get("name");
        isStatic = method.get("boolstatic").equals("true");
        return null;
    }

    private Void visitVarRefExpr(JmmNode varRefExpr, SymbolTable table) {

        var varRefName = varRefExpr.get("name");
        if (currentMethod == null){
            if (table.getFields().stream().anyMatch(field -> field.getName().equals(varRefName))){
                return null;
            }

        }
        else {
            // Check if exists a parameter or variable declaration with the same name as the variable reference

            // Var is a parameter, return
            if (table.getParameters(currentMethod).stream()
                    .anyMatch(param -> param.getName().equals(varRefName))) {
                return null;
            }

            // Var is a declared variable, return
            if (table.getLocalVariables(currentMethod).stream()
                    .anyMatch(varDecl -> varDecl.getName().equals(varRefName))) {
                return null;
            }
            // static methods can be called to imported classes
            if (table.getImports().stream().anyMatch(variable -> variable.equals(varRefName))) {
                return null;
            }
            if (table.getFields().stream().anyMatch(field -> field.getName().equals(varRefName))){
                // Static methods cannot access fields
                if (isStatic){
                    var message = String.format("Field %s should not be accessed in a static method.", varRefName);
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            varRefExpr.getLine(),
                            varRefExpr.getColumn(),
                            message,
                            null)
                    );
                }
                return null;
            }
        }

        // Create error report
        System.out.println("Undeclared Variable: " + varRefName);
        var message = String.format("Variable '%s' does not exist.", varRefName);
        addReport(Report.newError(
                Stage.SEMANTIC,
                varRefExpr.getLine(),
                varRefExpr.getColumn(),
                message,
                null)
        );

        return null;
    }


}
