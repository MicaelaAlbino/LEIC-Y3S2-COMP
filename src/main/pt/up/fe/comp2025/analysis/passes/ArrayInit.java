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

public class ArrayInit extends AnalysisVisitor {

    @Override
    protected void buildVisitor() {
        addVisit(Kind.ARRAY_INITIALIZER, this::visitArrayInit);

    }
    // Check if all elements of Array Init are of type int
    private Void visitArrayInit( JmmNode arrayInit, SymbolTable table){
        List<JmmNode> elements = arrayInit.getChildren();
        Type intType = new Type("int", false);
        for (JmmNode el : elements){
            Type elType = getExprType(el, table);
            if (!elType.equals(intType)){
                var message = String.format("Array init must only contain elements of type %s, but contais elements of type %s", intType.getName(), elType.getName());
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        arrayInit.getLine(),
                        arrayInit.getColumn(),
                        message,
                        null)
                );
                return null;
            }
        }
        return null;
    }


}
