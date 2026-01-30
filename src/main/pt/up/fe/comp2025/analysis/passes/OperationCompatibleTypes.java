package pt.up.fe.comp2025.analysis.passes;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.Objects;

public class OperationCompatibleTypes extends AnalysisVisitor{

    @Override
    public void buildVisitor() {
        addVisit(Kind.BINARY_EXPR, this::visitBinaryExpr);
        addVisit(Kind.BOOL_EXPR, this::visitBoolExpr);
        addVisit(Kind.UNARY_OPERATION, this::visitUnaryExpr);

    }

    private Void visitBinaryExpr( JmmNode expr, SymbolTable table){
        var leftOp = expr.getChild(0);
        var rightOp = expr.getChild(1);
        Type leftType = getExprType(leftOp, table);
        Type rightType = getExprType(rightOp, table);
        Type type = new Type("int", false);

        if (leftType.equals(type) && rightType.equals(type)) {
            return null;
        }

        var message = String.format("Operands must be of type %s in binary expression!", type.getName());
        addReport(Report.newError(
                Stage.SEMANTIC,
                expr.getLine(),
                expr.getColumn(),
                message,
                null)
        );

        return null;
    }

    private Void visitBoolExpr( JmmNode expr, SymbolTable table){
        var leftOp = expr.getChild(0);
        var rightOp = expr.getChild(1);
        Type leftType = getExprType(leftOp, table);
        Type rightType = getExprType(rightOp, table);
        Type type = new Type("boolean", false);
        if (leftType.isArray() == type.isArray() && Objects.equals(leftType.getName(), type.getName()) && rightType.isArray() == type.isArray() && Objects.equals(rightType.getName(), type.getName())) { //leftType.equals(type) && rightType.equals(type)
            return null;
        }

        var message = String.format("Operands must be of type %s in boolean expression! Left operand given is of type %s, right operand is of type %s.", type.getName(), leftType.getName(), rightType.getName());
        addReport(Report.newError(
                Stage.SEMANTIC,
                expr.getLine(),
                expr.getColumn(),
                message,
                null)
        );

        return null;
    }
    private Void visitUnaryExpr( JmmNode expr, SymbolTable table){
        var operand = expr.getChild(0);
        Type opType = getExprType(operand, table);
        Type type = new Type("boolean", false);
        if (opType.isArray() == type.isArray() && Objects.equals(opType.getName(), type.getName())) { //opType.equals(type)
            return null;
        }

        var message = String.format("Operands must be of type %s in unary expression!", type.getName());
        addReport(Report.newError(
                Stage.SEMANTIC,
                expr.getLine(),
                expr.getColumn(),
                message,
                null)
        );

        return null;
    }
}
