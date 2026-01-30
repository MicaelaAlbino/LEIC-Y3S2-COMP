package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;

import java.util.List;
import java.util.TreeMap;

import static pt.up.fe.comp2025.ast.Kind.METHOD_DECL;

public class MethodParamCheck extends AnalysisVisitor{
    private String currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL,this::visitMethodDecl);
        //addVisit(RETURN_STMT,this::visitReturn);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        currentMethod = method.get("name");
        if (currentMethod.equals("main")){
            checkMainParams(method, table);
            return null;
        }
        List<Symbol> params = table.getParameters(currentMethod);
        for (Symbol param: params){
            boolean flag = false;
            Type paramType = param.getType();
            String typeName = paramType.getName();
            if (typeName.equals("int") || typeName.equals("boolean") || typeName.equals("String")){
                flag = true;

            }
            if( typeName.equals(table.getClassName())){
                flag = true;

            }
            List<String> imports = table.getImports();
            System.out.println("Imports");
            System.out.println(imports);
            System.out.println("TypeName");
            System.out.println(typeName);
            for (String imp : imports){
                if( typeName.equals(imp)){
                    flag = true;

                }
            }
            if (!flag){
                var message = String.format("Undeclared type %s.", typeName);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        method.getLine(),
                        method.getColumn(),
                        message,
                        null)
                );
                return null;
            }


        }

        return null;
    }

    private void checkMainParams(JmmNode mainMethod, SymbolTable table) {
        List<Symbol> params = table.getParameters(currentMethod);
        if (params.size() != 1){
            var message = String.format("Main method should receive one parameter, but received %s parameters.", params.size());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    mainMethod.getLine(),
                    mainMethod.getColumn(),
                    message,
                    null)
            );
            return;
        }
        Symbol param = params.getFirst();
        Type expectedType = new Type("String", true);
        if (!param.getType().equals(expectedType)){
            var message = String.format("Main method should receive a parameter of type String array.");
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    mainMethod.getLine(),
                    mainMethod.getColumn(),
                    message,
                    null)
            );
            return;
        }

    }
}
