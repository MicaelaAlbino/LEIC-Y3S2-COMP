package pt.up.fe.comp2025.analysis.passes;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static pt.up.fe.comp2025.ast.Kind.*;

public class MethodUsage extends AnalysisVisitor {

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_CALL,this::visitMethodCall);
        addVisit(Kind.METHOD_DECL,this::visitMethodDecl);
    }

    private Void visitMethodCall(JmmNode methodCall, SymbolTable table){
        List<JmmNode> children = methodCall.getChildren();
        int numParamsPassed = children.size() - 1;
        List<String> methods = table.getMethods();
        String methodName = methodCall.get("methodName");
        boolean methodExists = false;
        // Checking if method called was declared
        for (String m : methods){
            if (Objects.equals(methodName, m)) {
                methodExists = true;
                break;
            }
        }
        if( !methodExists){


            if(table.getImports().stream().anyMatch(variable -> variable.equals(table.getSuper()))){
                return null;
            }
            if(methodCall.getChild(0).getKind().equals("VarRefExpr")){
                var varType = getExprType(methodCall.getChild(0), table);
                if (table.getImports().stream().anyMatch(variable -> variable.equals(methodCall.getChild(0).get("name"))) && varType == null){
                    return null;
                }
                if(table.getImports().stream().anyMatch(variable -> variable.equals(varType.getName()))){
                    return null;
                }
            }

            var message = String.format("Method called does not exist: %s", methodName);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    message,
                    null)
            );
            return null;
        }
        List<Symbol> paramsDecl = table.getParameters(methodName);
        int numParamsDecl = paramsDecl.size();
        // Both method call and method declaration don't have parameters
        if( numParamsDecl == 0 && numParamsPassed == 0)
            return null;
        Optional<JmmNode> classDeclNode = methodCall.getAncestor(CLASS_DECL); //METHOD_DECL
        List<JmmNode> methodNodes = classDeclNode.get().getChildren(METHOD_DECL);
        JmmNode methodDeclNode = null;
        for( JmmNode m : methodNodes){
            if(Objects.equals(m.get("name"), methodName)){
                methodDeclNode = m;
                break;
            }
        }
        List<JmmNode> paramsDeclNodes = methodDeclNode.getChildren(PARAM);

        // Iterates through all parameters in method declaration
        // and checks if there is a corresponding parameter passed in method call

        for(int i = 0; i < paramsDeclNodes.size()-1; i++){
            // Checks if parameter is passed during method call
            if(i < numParamsPassed) {
                // Type of parameter in method declaration
                Type typeParMethodDecl = getParamType(paramsDeclNodes.get(i));
                // Type of parameter passed to method call
                Type typeParMethodCall = getExprType(children.get(i+1), table);
                if(!typeParMethodDecl.equals(typeParMethodCall)) {
                    var message = String.format("Argument's type %s passed to method %s doesn't match the type declared initially %s.",
                            typeParMethodCall.getName(), methodName, typeParMethodDecl.getName() );
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodCall.getLine(),
                            methodCall.getColumn(),
                            message,
                            null)
                    );
                    return null;
                }
                }
            // variable i reached end of number of parameters passed, but there are more parameters declared
            else{
                var message = String.format("Method %s requires %d parameters, but only %d were passed.",
                        methodName, numParamsDecl, numParamsPassed );
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodCall.getLine(),
                        methodCall.getColumn(),
                        message,
                        null)
                );
                return null;
            }

        }
        //          CHECKING LAST PARAM
        int paramsPassedIdx = paramsDeclNodes.size(); // idx of current parameter for Parameters passed in method call
        // Checks if the last parameter was passed in the method call
        if (! (paramsPassedIdx-1 < numParamsPassed )){
            var message = String.format("Method %s requires %d parameters, but only %d were passed.",
                    methodName, numParamsDecl, numParamsPassed );
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    message,
                    null)
            );
            return null;
        }

        Type lastParDeclType = getParamType(paramsDeclNodes.get(numParamsDecl-1));
        // If last param im method declaration if of type VARARGS
        if(Objects.equals(lastParDeclType.getName(), "varArgs") || lastParDeclType.isArray()){
            Type typeParMethodCall = getExprType(children.get(paramsPassedIdx), table);
            Type intArrayType = new Type("int", true);
            if(typeParMethodCall.equals(intArrayType)){
                // Checks if the number of parameters passed is bigger than the number of parameters declared
                if ((numParamsPassed - (paramsPassedIdx-1)) < 1){
                    var message = String.format("Exceeded amount of parameters passed to method. Method %s requires %d parameters, but %d were passed.",
                            methodName, numParamsDecl, numParamsPassed );
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodCall.getLine(),
                            methodCall.getColumn(),
                            message,
                            null)
                    );
                }
                // Checks if all the next parameters are  of type int
                else{
                    Type intType = new Type("int", false);
                    for(int i = paramsPassedIdx; i <  numParamsPassed; i++){
                        Type pType = getExprType(children.get(i), table);
                        if(!pType.getName().equals(intType.getName())){
                            var message = String.format("In method %s's call, the varargs type only accepts ints, argument %d is of type %s .",
                                    methodName, i, pType.getName() );
                            addReport(Report.newError(
                                    Stage.SEMANTIC,
                                    methodCall.getLine(),
                                    methodCall.getColumn(),
                                    message,
                                    null)
                            );
                            return null;
                        }
                    }
                }
            }

        }
        // For params that are NOT VARARGS check if the type is the same
        else{
            // Checks if the number of parameters passed is bigger than the number of parameters declared
            if ((numParamsPassed - (paramsPassedIdx-1)) > 1){
                var message = String.format("Exceeded amount of parameters passed to method. Method %s requires %d parameters, but %d were passed.",
                        methodName, numParamsDecl, numParamsPassed );
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodCall.getLine(),
                        methodCall.getColumn(),
                        message,
                        null)
                );
            }
            Type typeParMethodCall = getExprType(children.get(paramsPassedIdx), table);
            if(!lastParDeclType.equals(typeParMethodCall)) {
                var message = String.format("Argument's type %s passed to method %s doesn't match the type declared initially %s.",
                        typeParMethodCall.getName(), methodName, lastParDeclType.getName() );
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodCall.getLine(),
                        methodCall.getColumn(),
                        message,
                        null)
                );
                return null;
            }

        }

        return null;
    }

    private Void visitMethodDecl(JmmNode methodDecl, SymbolTable table){
        String methodName = methodDecl.get("name");
        List<Symbol> paramsDecl = table.getParameters(methodName);
        for(Symbol s : paramsDecl){
            if(paramsDecl.stream().filter(variable -> variable.getName().equals(s.getName())).count() > 1){
                var message = String.format("Method '%s' has multiple parameters with the same name.", methodDecl.get("name"));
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
        if(table.getMethods().stream().filter(method -> method.equals(methodDecl.get("name"))).count() > 1){
            var message = String.format("Method '%s' is declared multiple times.", methodDecl.get("name"));
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodDecl.getLine(),
                    methodDecl.getColumn(),
                    message,
                    null)
            );
        }
        return null;
    }



}
