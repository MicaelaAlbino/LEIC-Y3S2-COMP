package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.List;

public class ExprCheck extends AnalysisVisitor {

    @Override
    protected void buildVisitor() {
        addVisit(Kind.EXPR_STMT, this::visitExprStatement);
    }
    // Check if all elements of Array Init are of type int
    private Void visitExprStatement( JmmNode ExprStmt, SymbolTable table){
        var childKind = ExprStmt.getChild(0).getKind();
        if(!childKind.equals("ParenthesizedExpr") && !childKind.equals("MethodCall")){
            var message = String.format("The expression %s is not a statement", ExprStmt.getChild(0));
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    ExprStmt.getLine(),
                    ExprStmt.getColumn(),
                    message,
                    null)
            );
            return null;
        }


        return null;
    }


}
