package pt.up.fe.comp2025.analysis.passes;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.List;

import static pt.up.fe.comp2025.ast.Kind.PARAM;
import static pt.up.fe.comp2025.ast.Kind.VAR_ARGS_TYPE;

public class VarArgsUsage extends AnalysisVisitor {
    private String currentMethod;
    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        addVisit(Kind.VAR_DECL, this::visitVarDecl);

    }

    private Void visitVarDecl(JmmNode varDecl, SymbolTable table) {
        String varDeclType = varDecl.getChild(0).getKind();
        if (varDeclType.equals("VarArgsType")){
            // Create error report
            var message = String.format("Declaration of variables should not use %s as a type, in fields or local variables.", varDeclType);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    varDecl.getLine(),
                    varDecl.getColumn(),
                    message,
                    null)
            );

            return null;
        }
        return null;
    }

    private Void visitMethodDecl(JmmNode methodDecl, SymbolTable table) {
        currentMethod = methodDecl.get("name");

        // Checks if VarArgs is being used in parameters
        List<JmmNode> params = methodDecl.getChildren(PARAM);
        int lastParamIdx = params.size() - 1 ;
        List<JmmNode> allparams = methodDecl.getChildren();
        for (JmmNode par : params) {

            if (par.getChild(0).getKind().equals("VarArgsType")) {
                if (lastParamIdx > 0) {
                    // Create error report
                    var message = String.format("Varargs must be the declared as the last parameter, change varArgs declared at index %d.", lastParamIdx);
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodDecl.getLine(),
                            methodDecl.getColumn(),
                            message,
                            null)
                    );

                    return null;
                }
            }
                lastParamIdx--;
        }

        // Checks if Vargargs is being used as a return type
        String returnKind = methodDecl.getChild(0).getKind();
        if (returnKind.equals("VarArgsType")) {
            var message = String.format("%s must not be declared as a return type.", returnKind);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodDecl.getLine(),
                    methodDecl.getColumn(),
                    message,
                    null)
            );
            return null;
        }
        return null;
    }




}

