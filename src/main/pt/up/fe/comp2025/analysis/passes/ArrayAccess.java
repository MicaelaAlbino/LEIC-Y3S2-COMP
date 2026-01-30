package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

public class ArrayAccess extends AnalysisVisitor {

    private String currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        addVisit(Kind.ARRAY_ACCESS, this::visitArrayAccessExpr);
        addVisit(Kind.ARRAY_LENGTH, this::visitArrayLength);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        currentMethod = method.get("name");
        return null;
    }
    // In a[b] expressions, check if a is an array and if b is an int
    private Void visitArrayAccessExpr(JmmNode ArrayAcc, SymbolTable table) {
        SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        JmmNode array = ArrayAcc.getChild(0);
        JmmNode i = ArrayAcc.getChild(1);
        if (array.getKind().equals("VarRefExpr")) {
            String arrayName = array.get("name");
            if (table.getLocalVariables(currentMethod).stream()
                    .anyMatch(variable -> variable.getName().equals(arrayName) && !variable.getType().isArray())) {
                var message = String.format("The variable '%s' is not an array", arrayName);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        ArrayAcc.getLine(),
                        ArrayAcc.getColumn(),
                        message,
                        null)
                );
            }
        }

        if (i.getKind().equals("VarRefExpr")) {
            if (table.getLocalVariables(currentMethod).stream()
                    .anyMatch(variable -> variable.getName().equals(i.get("name")) && !(variable.getType().isArray()) && (variable.getType().getName().equals("int")))) {
                return null;
            }
        }

        if ((i.getKind().equals("BinaryExpr") && !i.get("op").equals("<") || (i.getKind().equals("IntegerLiteral"))))  {
            return null;
        }


        System.out.println("It is " + i.getKind());

        if (i.getKind().equals("MethodCall")) {
            String methodName = i.get("methodName");

            if (table.getMethods().contains(methodName)) {
                Type returnType = table.getReturnType(methodName);
                if (returnType.getName().equals("int") && !returnType.isArray()) {
                    return null; // valid
                }
            }

            // Not an int-returning method
            var message = String.format("Method '%s' does not return int", methodName);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    i.getLine(),
                    i.getColumn(),
                    message,
                    null
            ));
            return null;
        }

        if (i.getKind().equals("ArrayAccess")) {
            return null;
        }

        if (i.getKind().equals("ArrayLength")) {
            return null;
        }


        // Create error report
        var message = String.format("The array access index is not of the type int");
        addReport(Report.newError(
                Stage.SEMANTIC,
                ArrayAcc.getLine(),
                ArrayAcc.getColumn(),
                message,
                null)
        );

        return null;
    }

    private Void visitArrayLength(JmmNode ArrayLen, SymbolTable table) {
        JmmNode array = ArrayLen.getChild(0);
        if (array.getKind().equals("VarRefExpr")) {
            String arrayName = array.get("name");
            if (table.getLocalVariables(currentMethod).stream()
                    .anyMatch(variable -> variable.getName().equals(arrayName) && !variable.getType().isArray())) {
                var message = String.format("The variable '%s' is not an array", arrayName);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        ArrayLen.getLine(),
                        ArrayLen.getColumn(),
                        message,
                        null)
                );
            }
        }
        else{
            var message = String.format("The variable '%s' is not an array", array);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    ArrayLen.getLine(),
                    ArrayLen.getColumn(),
                    message,
                    null)
            );
        }
        return null;
    }
}

