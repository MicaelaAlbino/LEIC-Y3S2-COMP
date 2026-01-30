package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;
import java.util.*;

public class ImportsUsage extends AnalysisVisitor {

    private List<String> imports = new ArrayList<>();

    @Override
    protected void buildVisitor() {
        addVisit(Kind.IMPORT_DECL, this::visitImportDeclaration);
    }

    private Void visitImportDeclaration(JmmNode importNode , SymbolTable table){
        String currentImp = importNode.get("ID");
        if(imports.contains(currentImp)){
            // Create error report
            var message = String.format("Import: '%s' is already defined", currentImp);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    importNode.getLine(),
                    importNode.getColumn(),
                    message,
                    null)
            );
        }
        else{
            imports.add(currentImp);
        }
        return null;


    }


}
