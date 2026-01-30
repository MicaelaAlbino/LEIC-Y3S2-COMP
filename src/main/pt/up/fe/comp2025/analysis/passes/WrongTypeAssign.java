package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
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
public class WrongTypeAssign extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ASSIGN_STMT, this::visitAssignment);
    }

    private Void visitAssignment( JmmNode varAssign, SymbolTable table){
        var leftAssign = varAssign.getChild(0);
        var leftKind = Kind.fromString(leftAssign.getKind());
        var leftPass = false;
        switch (leftKind){
            case ARRAY_ACCESS -> leftPass = true;
            //case NEW_ARRAY -> leftPass = true;
            case VAR_REF_EXPR -> leftPass = true;

        }
        if (!leftPass){
            var message = String.format("Left side of assignment must be valid!");
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    varAssign.getLine(),
                    varAssign.getColumn(),
                    message,
                    null)
            );
            return null;
        }
        var rightAssign = varAssign.getChild(1);
        Type leftType = getExprType(leftAssign, table);
        Type rightType = getExprType(rightAssign, table);
        if (rightType == null && rightAssign.getKind().equals("MethodCall")){
            return null;
        }
        if (table.getImports().stream().anyMatch(variable -> variable.equals(leftType.getName())) && table.getImports().stream().anyMatch(variable -> variable.equals(rightType.getName()))){
            if (leftType.isArray() && rightType.isArray()){
                return null;
            }
            if (!leftType.isArray() && !rightType.isArray()){
                return null;
            }
        }
        if (rightType.getName().equals(table.getClassName())) {
            if (table.getImports().stream().anyMatch(variable -> variable.equals(leftType.getName()))) {
                if (table.getSuper().equals(leftType.getName())) {
                    if (leftType.isArray() && rightType.isArray()){
                        return null;
                    }
                    if (!leftType.isArray() && !rightType.isArray()){
                        return null;
                    }
                }
            }
        }
        if (!(leftType.equals(rightType))){ // leftType.isArray() == rightType.isArray() && leftType.getName() == rightType.getName()
            var message = String.format("Left side (%s) of assignment must be of the same type as the right side (%s) of the assignment!", leftType, rightType);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    varAssign.getLine(),
                    varAssign.getColumn(),
                    message,
                    null)
            );
            return null;
        }

        return null;
    }


}


