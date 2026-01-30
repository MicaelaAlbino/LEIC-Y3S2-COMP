package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

public class BoolCondition extends AnalysisVisitor {

    private String currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        addVisit(Kind.WHILE_STMT, this::visitBoolExpr);
        addVisit(Kind.IF_ELSE_STMT, this::visitBoolExpr);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        currentMethod = method.get("name");
        return null;
    }
    // In if or while statements, check if the expression is a boolean expression
    private Void visitBoolExpr(JmmNode BoolStmt, SymbolTable table) {
        SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        JmmNode expr = BoolStmt.getChild(0);

        if (expr.getKind().equals("VarRefExpr")) {
            if (table.getLocalVariables(currentMethod).stream()
                    .anyMatch(variable -> variable.getName().equals(expr.get("name")) && !(variable.getType().isArray()) && (variable.getType().getName().equals("boolean")))) {
                return null;
            }
            // No match found inside function scope
            // Check fields
            if (table.getFields().stream()
                    .anyMatch(variable -> variable.getName().equals(expr.get("name")) && !(variable.getType().isArray()) && (variable.getType().getName().equals("boolean")))) {
                return null;
            }
        }
        if ((expr.getKind().equals("BinaryExpr") && expr.get("op").equals("<") || (expr.getKind().equals("TrueExpr"))|| (expr.getKind().equals("FalseExpr"))))  {
            return null;
        }
        if(expr.getKind().equals("BoolExpr") || expr.getKind().equals("UnaryOperation") ){
            return null;
        }


        // Create error report
        var message = String.format("The condition of %s is should be boolean", BoolStmt);
        addReport(Report.newError(
                Stage.SEMANTIC,
                BoolStmt.getLine(),
                BoolStmt.getColumn(),
                message,
                null)
        );

        return null;
    }
}
