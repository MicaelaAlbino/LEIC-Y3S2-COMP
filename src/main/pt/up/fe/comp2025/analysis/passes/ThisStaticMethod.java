package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

public class ThisStaticMethod extends AnalysisVisitor {

    private String currentMethod;
    private Boolean isStatic;

    @Override
    protected void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        addVisit(Kind.THIS_EXPR, this::visitThisExpr);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        isStatic = false;
        currentMethod = method.get("name");
        if(method.get("boolstatic").equals("true")){
            isStatic = true;
        }
        if(method.get("name").equals("main")){
            if(!method.get("ispublic").equals("true")){
                var message = String.format("main Method must be public.");
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        method.getLine(),
                        method.getColumn(),
                        message,
                        null)
                );
            }
            if(!method.get("boolstatic").equals("true")){
                var message = String.format("main Method must be static.");
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        method.getLine(),
                        method.getColumn(),
                        message,
                        null)
                );
            }
        }
        return null;
    }
    // In if or while statements, check if the expression is a boolean expression
    private Void visitThisExpr(JmmNode thisExpr, SymbolTable table) {
        SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        if(isStatic){
            var message = String.format("This expression not allowed inside static methods");
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    thisExpr.getLine(),
                    thisExpr.getColumn(),
                    message,
                    null)
            );
        }
        return null;
    }
}
