package pt.up.fe.comp2025.optimization;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;
import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2025.CompilerConfig;
import pt.up.fe.comp2025.ConfigOptions;
import pt.up.fe.comp2025.ast.Kind;

import java.util.*;

import static pt.up.fe.comp2025.ast.Kind.*;

public class JmmOptimizationImpl implements JmmOptimization {

    @Override
    public OllirResult toOllir(JmmSemanticsResult semanticsResult) {

        // Create visitor that will generate the OLLIR code
        var visitor = new OllirGeneratorVisitor(semanticsResult.getSymbolTable());

        // Visit the AST and obtain OLLIR code
        var ollirCode = visitor.visit(semanticsResult.getRootNode());

        //System.out.println("\nOLLIR:\n\n" + ollirCode);

        return new OllirResult(semanticsResult, ollirCode, Collections.emptyList());
    }

    @Override
    public JmmSemanticsResult optimize(JmmSemanticsResult semanticsResult) {
        Map<String, String> config = semanticsResult.getConfig();

        if(CompilerConfig.getOptimize(config)){
            var rootNode = semanticsResult.getRootNode();
            if(ConfigOptions.getExtra(config)){
                while (propagation(rootNode) || folding(rootNode) || copyPropagation(rootNode) || algebraicSimplification(rootNode));
            }
            else{
                while (propagation(rootNode) || folding(rootNode));
            }
        }
        return semanticsResult;
    }

    private boolean propagation(JmmNode root){
        HashMap<String, Integer> int_map = new HashMap<>(); // Stores updated values for propagated INT variables
        HashMap<String, Boolean> bool_map =  new HashMap<>(); // Stores updated values for propagated BOOLEAN variables
        Kind methodKind = METHOD_DECL;
        Kind classKind = CLASS_DECL;
        List<JmmNode> methodsDecl = root.getChildren(classKind).getFirst().getChildren(methodKind);
        boolean changes = false;
        for (JmmNode method : methodsDecl){
            boolean methodChanges = propagation_method(method, int_map, bool_map);
            changes |= methodChanges;
        }
        return changes;
    }

    private boolean propagation_method(JmmNode methodDecl, HashMap<String, Integer> int_map, HashMap<String, Boolean> bool_map ){
        List<JmmNode> children = methodDecl.getChildren();
        boolean changes = false;
        for (JmmNode child : children){
            if (child.getKind().equals("AssignStmt")){
                changes |= visitAssignNode(child, int_map, bool_map);

            }

            if (child.getKind().equals("IfElseStmt")){
                changes |= visitIfElseNode(child, int_map, bool_map);

            }
            // Assuming while method condition isn't always true
            // Needs to be updated to allow ALWAYS TRUE condition to be handled differently
            if(child.getKind().equals("WhileStmt")){
                changes |= visitWhileNode(child, int_map, bool_map);
            }
            if(child.getKind().equals("ReturnStmt")){
                changes |= visitReturnNode(child, int_map, bool_map);
            }
            if(child.getKind().equals("ExprStmt")){
                return visitExprNode(null, child.getChild(0), int_map, bool_map);
            }


        }
        return changes;
    }

    private boolean visitReturnNode(JmmNode ret, HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map ){
        return visitExprNode(null, ret.getChild(0), int_map, bool_map);
    }

    private boolean visitAssignNode(JmmNode assign, HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map ){
        JmmNode assignedVar = assign.getChild(0);
        JmmNode assignedExpr = assign.getChild(1);
        String assignedKind = assignedExpr.getKind();
        switch (assignedKind) {
            case "IntegerLiteral" -> {

                if(assignedVar.getKind().equals("VarRefExpr")){
                int_map.put(assignedVar.get("name"), Integer.parseInt(assignedExpr.get("value")));
                }
                return false;
            }
            case "TrueExpr", "FalseExpr" -> {
                bool_map.put(assignedVar.get("name"), Boolean.parseBoolean(assignedExpr.get("name")));
                return false;
            }
            case "VarRefExpr" -> {
                if (assignedExpr.get("name").equals(assignedVar.get("name"))) {
                }

                else{
                    // If a = b; then a is removed from hash before replace attempt
                    // So in case b is not in hash, old value of a is not used further
                    removeOldVarValue(assignedVar.get("name"), int_map, bool_map);
                }
                return replaceVarRefNode(assignedExpr, int_map, bool_map);
            }
            case "BoolExpr", "BinaryExpr" -> {
                boolean res =  visitExprNode(assignedVar, assignedExpr.getChild(0), int_map, bool_map) |
                        visitExprNode(assignedVar, assignedExpr.getChild(1), int_map, bool_map);
                if(!assignedVar.getKind().equals("ArrayAccess")) removeOldVarValue(assignedVar.get("name"), int_map, bool_map);
                return res;
            }
            case "UnaryOperation", "ParenthesizedExpr" -> {
                boolean res = visitExprNode(assignedVar, assignedExpr.getChild(0), int_map, bool_map);
                removeOldVarValue(assignedVar.get("name"), int_map, bool_map);
                return res;
            }
        }

        return false;

    }

    private boolean visitIfElseNode(JmmNode ifElseNode, HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map ){
        List<String> updated_ints = new ArrayList<>();
        List<String> updated_bools = new ArrayList<>();
        JmmNode condNode = ifElseNode.getChild(0);
        boolean update = false;
        update |= visitExprNode( null, condNode, int_map, bool_map);
        HashMap<String, Integer> local_int_map =  new HashMap<>();
        HashMap<String, Boolean> local_bool_map =  new HashMap<>();
        for( String i : int_map.keySet()){
            local_int_map.put(i, int_map.get(i));
        }
        for( String b: bool_map.keySet()){
            local_bool_map.put(b, bool_map.get(b));
        }
        JmmNode ifStmt = ifElseNode.getChild(1);
        JmmNode elseStmt = ifElseNode.getChild(2);
        boolean visitIfInnerNode = visitStmtNode(ifStmt, local_int_map, local_bool_map, updated_ints, updated_bools);
        HashMap<String, Integer> local_else_int_map =  new HashMap<>(int_map);
        HashMap<String, Boolean> local_else_bool_map =  new HashMap<>(bool_map);
        update |= visitIfInnerNode;
        boolean visitElseInnerNode = visitStmtNode(elseStmt, local_else_int_map, local_else_bool_map, updated_ints, updated_bools);
        update |= visitElseInnerNode;

        for( String updatedIntVar : updated_ints){
            int_map.remove(updatedIntVar);
        }
        for( String updatedBoolVar : updated_bools){
            bool_map.remove(updatedBoolVar);
        }

        return update;
    }

    private boolean visitWhileNode(JmmNode whileNode, HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map ){
        JmmNode condNode = whileNode.getChild(0);
        boolean update = false;

        List<String> updated_ints = new ArrayList<>();
        List<String> updated_bools = new ArrayList<>();
        // While always executed
        // No need to remove reassigned vars
        if( condNode.getKind().equals("TrueExpr")){

            boolean visitInnerNodes = visitStmtNode(whileNode.getChild(1), int_map, bool_map, updated_ints, updated_bools);
            update |= visitInnerNodes;
        }
        else{
            HashMap<String, Integer> local_int_map =  new HashMap<>();
            HashMap<String, Boolean> local_bool_map =  new HashMap<>();
            for( String i : int_map.keySet()){
                local_int_map.put(i, int_map.get(i));
            }
            for( String b: bool_map.keySet()){
                local_bool_map.put(b, bool_map.get(b));
            }
            boolean visitInnerNodes = visitStmtNode(whileNode.getChild(1), local_int_map, local_bool_map, updated_ints, updated_bools);
            update |= visitInnerNodes;


            for( String updatedIntVar : updated_ints){
                int_map.remove(updatedIntVar);

            }
            for( String updatedBoolVar : updated_bools){
                bool_map.remove(updatedBoolVar);
            }
            // Visit While condition after visiting body
            // Using updated int and bool maps
            update |= visitExprNode(null, condNode, int_map, bool_map);

        }

        return update;
    }

    private void removeOldVarValue(String oldVar, HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map ){
        if (int_map.containsKey(oldVar)) {
            int_map.remove(oldVar);
            return;
        }
        if (bool_map.containsKey(oldVar)) {
            bool_map.remove(oldVar);
        }


    }

    // If a varRef is found, replace it when possible
    private boolean replaceVarRefNode(JmmNode var, HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map ){
        if (int_map.containsKey(var.get("name"))){
            List<String> hierarchy = Arrays.asList(INTEGER_LITERAL.toString(), EXPR.toString());
            JmmNode new_node = new JmmNodeImpl(hierarchy);
            new_node.put("value", int_map.get(var.get("name")).toString());
            var.replace(new_node);
            return true;
        }
        if (bool_map.containsKey(var.get("name"))){
            List<String> hierarchy;
            if(bool_map.get(var.get("name")).toString().equals("true")){
                hierarchy = Arrays.asList(TRUE_EXPR.toString(), EXPR.toString());
            }
            else{
                hierarchy = Arrays.asList(FALSE_EXPR.toString(), EXPR.toString());
            }
            JmmNode new_node = new JmmNodeImpl(hierarchy);
            new_node.put("name", bool_map.get(var.get("name")).toString());
            var.replace(new_node);
            return true;
        }
        return false;
    }

    private boolean safeHandleSameVarAssign( JmmNode varAssign, JmmNode expr,  HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map){
        JmmNode current = varAssign;
        while(!current.getParent().getKind().equals("MethodDecl") ){
            if( current.getParent().getKind().equals("WhileStmt")){
                removeOldVarValue(varAssign.get("name"), int_map, bool_map);
                return false;
            }
            current = current.getParent();

        }
        return replaceVarRefNode(expr, int_map, bool_map);

    }

    // Visit some inner EXPR node, searching for VARREFS to propagate
    private boolean visitExprNode(JmmNode varAssign, JmmNode expr,  HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map ){
        String exprKind = expr.getKind();

        return switch (exprKind) {
            case "VarRefExpr" -> {
                // when VarRef is related to VarAssign, check if it refers to the same var
                if(varAssign != null && expr.get("name").equals(varAssign.get("name"))){
                    yield safeHandleSameVarAssign(varAssign, expr, int_map, bool_map);
                }
                else{
                    yield replaceVarRefNode(expr, int_map, bool_map);
                }
            }
            case "BoolExpr", "BinaryExpr" -> visitExprNode(varAssign, expr.getChild(0), int_map, bool_map) |
                    visitExprNode(varAssign, expr.getChild(1), int_map, bool_map);
            case "UnaryOperation", "ParenthesizedExpr" -> visitExprNode(varAssign, expr.getChild(0), int_map, bool_map);
            case "MethodCall" -> {
                boolean update = false;
                if( expr.getNumChildren() > 1){
                    for( int i = 1; i < expr.getNumChildren(); i++){
                        update |= visitExprNode(null, expr.getChild(i), int_map, bool_map);
                    }
                }
                yield  update;
            }
            default -> false;
        };


    }

    private boolean visitStmtNode(JmmNode stmt,  HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map, List<String> updated_ints, List<String> updated_bools ){
        String stmtKind = stmt.getKind();
        boolean update = false;
        if( stmtKind.equals("BlockStmt")){
            for (JmmNode child : stmt.getChildren()){
                update |= visitStmtNode(child, int_map, bool_map, updated_ints, updated_bools);
            }
            return update;
        }
        if( stmtKind.equals("IfElseStmt")){
            update |= visitIfElseNode(stmt, int_map, bool_map);
            return update;
        }
        if (stmtKind.equals("WhileStmt")){
            update |= visitWhileNode(stmt, int_map, bool_map);
            return update;
        }
        if(stmtKind.equals("AssignStmt")){
            if( stmt.getChild(0).getKind().equals("VarRefExpr")){ // Useless check??
                return isVarUpdated(stmt, int_map, bool_map, updated_ints, updated_bools);
            }
            return false;
        }
        return false;
    }

    private boolean isVarUpdated(JmmNode assignStmt, HashMap<String, Integer> int_map,  HashMap<String, Boolean> bool_map, List<String> updated_ints,  List<String> updated_bools){
        boolean update = false;
        String assignVarName = assignStmt.getChild(0).get("name");
        if (int_map.containsKey(assignVarName)){
            updated_ints.add(assignVarName);
        }
        if (bool_map.containsKey(assignVarName)){
            updated_bools.add(assignVarName);
        }
        update |= visitAssignNode(assignStmt, int_map, bool_map);
        return update;

    }


    private boolean folding(JmmNode root){
        boolean changes = false;
        if(root.getKind().equals("BinaryExpr") || root.getKind().equals("BoolExpr")){
            if(canFoldExpr(root)){
                if(root.getKind().equals("BinaryExpr")){
                    changes |= foldBinaryExpr(root);
                }
                else{
                    changes |= foldBoolExpr(root);
                }
            }
        }
        if(root.getKind().equals("UnaryOperation")){
            changes |= foldUnaryBoolExpr(root);
        }
        List<JmmNode> childs = root.getChildren();
        for (JmmNode child : childs){
            boolean methodChanges = folding(child);
            changes |= methodChanges;
        }
        return changes;
    }
    private boolean canFoldExpr(JmmNode root){
        boolean evalualable = false;

        if(root.getKind().equals("BinaryExpr")){
            if(root.getChild(0).getKind().equals("IntegerLiteral")){
                if(root.getChild(1).getKind().equals("IntegerLiteral")){
                    evalualable = true;
                }
            }
        }
        if(root.getKind().equals("BoolExpr")){
            if(root.getChild(0).getKind().equals("TrueExpr") || root.getChild(0).getKind().equals("FalseExpr")){
                if(root.getChild(1).getKind().equals("TrueExpr") || root.getChild(1).getKind().equals("FalseExpr")){
                    evalualable = true;
                }
            }
        }

        return evalualable;
    }
    private boolean foldBinaryExpr(JmmNode root){
        boolean changes = false;
        int opA = Integer.parseInt(root.getChild(0).get("value"));
        int opB = Integer.parseInt(root.getChild(1).get("value"));
        if(root.get("op").equals("<")){
            if(opA < opB){
                boolReplace(root, "true");
            }
            else{
                boolReplace(root, "false");
            }
            changes = true;
        }
        else{
            switch (root.get("op")){
                case "+" -> intReplace(root, opA + opB);
                case "-" -> intReplace(root, opA - opB);
                case "*" -> intReplace(root, opA * opB);
                case "/" -> intReplace(root, opA / opB);
            }
            changes = true;
        }
        return changes;
    }
    private boolean foldBoolExpr(JmmNode root){
        boolean changes = false;
         String opA = root.getChild(0).get("name");
         String opB = root.getChild(1).get("name");
            if(opA.equals(opB)){
                boolReplace(root, opA);
                changes = true;
            }
            else{
                boolReplace(root, "false");
                changes = true;
            }
        return changes;
    }
    private boolean foldUnaryBoolExpr(JmmNode root){
        boolean changes = false;
        if(root.getChild(0).getKind().equals("TrueExpr") || root.getChild(0).getKind().equals("FalseExpr") ){
        String opA = root.getChild(0).get("name");
        if(opA.equals("true")){
            boolReplace(root, opA);
            changes = true;
        }
        else{
            boolReplace(root, "false");
            changes = true;
        }
        }
        return changes;
    }
    private boolean boolReplace(JmmNode root, String bool){
        boolean success = false;
        if(bool.equals("true")){
            JmmNode new_node = new JmmNodeImpl(List.of("TrueExpr", "Expr"));
            new_node.put("name", bool);
            root.replace(new_node);
            success = true;
        }
        if(bool.equals("false")){
            JmmNode new_node = new JmmNodeImpl(List.of("FalseExpr", "Expr"));
            new_node.put("name", bool);
            root.replace(new_node);
            success = true;
        }
        return success;
    }
    private boolean intReplace(JmmNode root, int value){
        boolean success = false;
        JmmNode new_node = new JmmNodeImpl(List.of("IntegerLiteral", "Expr"));
        new_node.put("value", Integer.toString(value));
        root.replace(new_node);
        success = true;
        return success;
    }
    private boolean varReplace(JmmNode root, JmmNode var){
        boolean success = false;

        if(var.getKind().equals("varRefExpr")) {
            JmmNode new_node = new JmmNodeImpl(var.getHierarchy());
            new_node.put("name", var.get("name"));
            root.replace(new_node);
            success = true;
        }
        if(var.getKind().equals("BinaryExpr")) {
            JmmNode new_node = new JmmNodeImpl(List.of("BinaryExpr", "Expr"));
            new_node.put("op", var.get("op"));
            new_node.add(var.getChild(0),0);
            new_node.add(var.getChild(1), 1);
            root.replace(new_node);
            success = true;
        }

        return success;
    }
    private boolean algebraicSimplification(JmmNode root){
        boolean changes = false;
        if(root.getKind().equals("BinaryExpr")){
            if(canSimplifyExpr(root)){
                changes = true;
            }
        }
        List<JmmNode> childs = root.getChildren();
        for (JmmNode child : childs){
            boolean methodChanges = algebraicSimplification(child);
            changes |= methodChanges;
        }
        return changes;
    }
    private boolean canSimplifyExpr(JmmNode root){
        boolean simplifyalable = false;
            if(root.get("op").equals("*")){
                if(root.getChild(0).getKind().equals("IntegerLiteral")){
                    if(root.getChild(0).get("value").equals("0")){
                        simplifyalable = intReplace(root, 0);
                    }
                    if(root.getChild(0).get("value").equals("1")){
                        simplifyalable = varReplace(root, root.getChild(1));
                    }
                }
                if(root.getChild(1).getKind().equals("IntegerLiteral")){
                    if(root.getChild(1).get("value").equals("0")){
                        simplifyalable = intReplace(root, 0);
                    }
                    if(root.getChild(1).get("value").equals("1")){
                        simplifyalable = varReplace(root, root.getChild(0));
                    }
                }

            }
        if(root.get("op").equals("+")){
            if(root.getChild(0).getKind().equals("IntegerLiteral")){
                if(root.getChild(0).get("value").equals("0")){
                    simplifyalable = varReplace(root, root.getChild(1));
                }
            }
            if(root.getChild(1).getKind().equals("IntegerLiteral")){
                if(root.getChild(1).get("value").equals("0")){
                    simplifyalable = varReplace(root, root.getChild(0));
                }
            }

        }
        if(root.get("op").equals("-")){
            if(root.getChild(0).getKind().equals("IntegerLiteral")){
                if(root.getChild(0).get("value").equals("0")){
                    simplifyalable = varReplace(root, root.getChild(1));
                }
            }
            if(root.getChild(1).getKind().equals("IntegerLiteral")){
                if(root.getChild(1).get("value").equals("0")){
                    simplifyalable = varReplace(root, root.getChild(0));

                }
            }
        }
        if(root.get("op").equals("/")){
            if(root.getChild(1).getKind().equals("IntegerLiteral")){
                if(root.getChild(1).get("value").equals("1")){
                    simplifyalable = varReplace(root, root.getChild(0));
                }
            }
        }

        return simplifyalable;
    }
    private boolean copyPropagation(JmmNode root){
        boolean changes = false;

        if(root.getKind().equals("AssignStmt")){

            if(root.getChild(1).getKind().equals("VarRefExpr")){

                if(root.getChild(1).get("name").equals(root.getChild(0).get("name"))){
                    root.delete();
                    changes = true;
                }

            }
        }
        List<JmmNode> childs = root.getChildren();
        for (JmmNode child : childs){
            boolean methodChanges = copyPropagation(child);
            changes |= methodChanges;
        }
        return changes;
    }



    @Override
    public OllirResult optimize(OllirResult ollirResult) {
        for( Method m : ollirResult.getOllirClass().getMethods()){
            optimizeRegAlloc(m, CompilerConfig.getRegisterAllocation(ollirResult.getConfig()));
            for(var variable : m.getVarTable().keySet()){
                System.out.println("Variable '" + variable + "' assigned to register #" + m.getVarTable().get(variable).getVirtualReg());
            }
        }
        return ollirResult;
    }

    private void optimizeRegAlloc(Method m, int nRegisters){
        if(nRegisters != -1){
            ArrayList<Instruction> instructions = m.getInstructions();
            Map<Instruction, Set<String>> in = new HashMap<>();
            Map<Instruction, Set<String>> out = new HashMap<>();
            Map<Instruction, String> def = new HashMap<>();
            livenessAnalysis(instructions, in, out, def);

            Map<String, Set<String>> interferenceGraph = new HashMap<>();
            buildInterferenceGraph(interferenceGraph, instructions, in, out, def);
                for(var params : m.getVarTable().keySet()){
                    if(m.getVarTable().get(params).getScope().equals(VarScope.PARAMETER)){
                        if(interferenceGraph.keySet().contains(params)){
                            interferenceGraph.remove(params);
                        }
                        for(var element : interferenceGraph.keySet()){
                            if(interferenceGraph.get(element).contains(params)){
                                interferenceGraph.get(element).remove(params);
                            }
                        }
                    }
                }

            if(nRegisters == 0){
                int i = 0;
                while(!canGraphColouring(interferenceGraph, i)){
                    i++;
                }
                graphColouring(m, interferenceGraph, i);
                i = m.isStaticMethod() ? i+m.getParams().size() : i + m.getParams().size() + 1;
                System.out.println("Register allocation for method '" + m.getMethodName() + "' : " + i + " Registers are needed.");

            }
            if(nRegisters >= 1){
                if(canGraphColouring(interferenceGraph, nRegisters)){
                    graphColouring(m, interferenceGraph, nRegisters);
                }
                else{
                    int i = 1;
                    while(!canGraphColouring(interferenceGraph, i)){
                        i++;
                    }
                    throw new RuntimeException("Graph Colouring is NOT possible with " + nRegisters + " registers. " +i + " Registers are needed to colour the graph");
                }
            }
        }

    }

    private void buildInterferenceGraph(Map<String, Set<String>> interferenceGraph, ArrayList<Instruction> instructions, Map<Instruction, Set<String>> in, Map<Instruction, Set<String>> out, Map<Instruction, String> def) {
        for(Instruction i : instructions){
            Set<String> inst_in = in.get(i);
            String inst_def = def.get(i);
            Set<String> inst_out_def = out.get(i);
            if( !inst_def.equals("")){
                inst_out_def.add(inst_def);
            }
            addToInterferenceGraph(inst_in, interferenceGraph);
            addToInterferenceGraph(inst_out_def, interferenceGraph);

        }
    }

    private void addToInterferenceGraph(Set<String> varSet, Map<String, Set<String>> interferenceGraph) {
        for(String v : varSet ){
            if(!interferenceGraph.containsKey(v)){
                interferenceGraph.put(v, new HashSet<>() );
            }
            for( String v1 : varSet){
                if( v.equals(v1)){ continue;} // Same node
                // Add bidirectional edge
                interferenceGraph.get(v).add(v1);
            }

        }
    }


    private void livenessAnalysis(List<Instruction> instructions, Map<Instruction, Set<String>> in, Map<Instruction, Set<String>> out, Map<Instruction, String> def){


        for(Instruction i : instructions){
            in.put(i, new HashSet<>());
            out.put(i, new HashSet<>());
            def.put(i, defs(i));
        }
        boolean changed = false;
        do {
            changed = false;

            // Percorre em ordem inversa
            for (int i = instructions.size() - 1; i >= 0; i--) {
                Instruction instr = instructions.get(i);

                Set<String> inOld = new HashSet<>(in.get(instr));
                Set<String> outOld = new HashSet<>(out.get(instr));

                // OUT[n] = união dos IN de todos os sucessores
                Set<String> newOut = new HashSet<>();
                for (Node succNode : instr.getSuccessors()) {
                    if( succNode.getNodeType().equals(NodeType.END)){
                        continue;
                    }
                    Instruction succ = succNode.toInstruction();
                    newOut.addAll(in.get(succ));
                }

                // IN[n] = USE[n] ∪ (OUT[n] - DEF[n])
                Set<String> newIn = uses(instr);
                Set<String> outMinusDef = new HashSet<>(newOut);
                outMinusDef.remove(defs(instr));
                newIn.addAll(outMinusDef);

                in.put(instr, newIn);
                out.put(instr, newOut);

                // Verifica se houve alteração
                if (!newIn.equals(inOld) || !newOut.equals(outOld)) {
                    changed = true;
                }
            }

        } while (changed);
    }

    private Set<String> uses(Instruction inst){
        Set<String> used = new HashSet<>();
        // HANDLE ASSIGNMENT INSTRUCTION
        if( inst instanceof AssignInstruction assignInstruction){
            // HANDLE RIGHT SIDE BINARYOP INSTRUCTION
            if (assignInstruction.getRhs() instanceof BinaryOpInstruction binaryOpInstruction){
                if (binaryOpInstruction.getLeftOperand() instanceof Operand leftOp){
                    used.add(leftOp.getName());
                }
                if( binaryOpInstruction.getRightOperand() instanceof Operand rightOp){
                    used.add(rightOp.getName());
                }
            }
            // HANDLE RIGHT SIDE UNARYOP INSTRUCTION
            else if (assignInstruction.getRhs() instanceof SingleOpInstruction singleOpInstruction){
                if( singleOpInstruction.getSingleOperand() instanceof Operand singleOp ){
                    used.add(singleOp.getName());
                }
            }
            // HANDLE RIGHT SIDE METHOD CALL INSTRUCTION
            else if(assignInstruction.getRhs() instanceof CallInstruction callInstruction) {
                if (!callInstruction.getInvocationKind().equals("New")) {
                    // HANDLE VAR CALLING METHOD
                    if (callInstruction.getCaller() instanceof Operand callerOp) {
                        used.add(callerOp.getName());
                    }
                    // HANDLE POSSIBLE VAR ARGUMENTS OF CALLED METHOD
                    if (!callInstruction.getArguments().isEmpty()) {
                        for (Element el : callInstruction.getArguments()) {
                            if (el instanceof Operand argOp) {
                                used.add(argOp.getName());
                            }
                        }
                    }
                }
            }
        }
        // HANDLE SINGLE OP CONDITION IF
        else if( inst instanceof SingleOpCondInstruction singleOpCondInstruction){
            if( singleOpCondInstruction.getCondition().getSingleOperand() instanceof  Operand singleCondOp){
                used.add(singleCondOp.getName());
            }
        }
        // HANDLE COMPLEX OP CONDITION IF
        else if (inst instanceof  OpCondInstruction opCondInstruction){
            // UNARYOP INSTRUCTION AS CONDITION
            if( opCondInstruction.getCondition() instanceof UnaryOpInstruction unaryOpCondInstruction){
                if( unaryOpCondInstruction.getOperand() instanceof  Operand unaryCondOp){
                    used.add(unaryCondOp.getName());
                }
            }
            // BINARYOP INSTRUCTION AS CONDITION
            else if( opCondInstruction.getCondition() instanceof BinaryOpInstruction binaryOpCondInstruction){
                if( binaryOpCondInstruction.getLeftOperand() instanceof Operand binaryCondLeftOp){
                    used.add(binaryCondLeftOp.getName());
                }
                if( binaryOpCondInstruction.getRightOperand() instanceof Operand binaryCondRightOp){
                    used.add(binaryCondRightOp.getName());
                }
            }
        }
        else if( inst instanceof ReturnInstruction returnInstruction){
            Optional<Element> optionalOperand = returnInstruction.getOperand();
            if (optionalOperand.isPresent() && optionalOperand.get() instanceof Operand operand) {
                used.add(operand.getName());
            }


        }
        return used;

    }

    private String defs( Instruction inst){
        if(inst instanceof AssignInstruction assignInstruction){
            if( assignInstruction.getDest() instanceof Operand defined){
                return defined.getName();
            }
        }
        return "";
    }
    private boolean canGraphColouring(Map<String, Set<String>> interfGraph, int nRegisters){
        Map<String, Set<String>> copyGraph = new HashMap<>();
        // Copy of original graph
        for (Map.Entry<String, Set<String>> entry : interfGraph.entrySet()) {
            copyGraph.put(entry.getKey(), new HashSet<>(entry.getValue()));
        }
        while(!copyGraph.isEmpty()){
            boolean found = false; //found a node with less than nRegisters edges
            for (String node : new HashSet<>(copyGraph.keySet())) {
                if(copyGraph.get(node).size() < nRegisters){
                    found = true;
                    copyGraph.remove(node);
                    for (String neig : copyGraph.keySet()){
                        copyGraph.get(neig).remove(node);
                    }
                }
            }
            if(!found){
                return false;
            }
        }
        return true;
    }


    private boolean graphColouring(Method m, Map<String, Set<String>> interfGraph, int nRegisters){
        Stack<String> stack = new Stack<>();
        Map<String, Set<String>> copyGraph = new HashMap<>();
        // Copy of original graph
        for (Map.Entry<String, Set<String>> entry : interfGraph.entrySet()) {
            copyGraph.put(entry.getKey(), new HashSet<>(entry.getValue()));
        }
        while(!copyGraph.isEmpty()){
            boolean found = false; //found a node with less than nRegisters edges
            for (String node : new HashSet<>(copyGraph.keySet())) {
                if (copyGraph.get(node).size() < nRegisters) {
                    found = true;
                    stack.push(node);
                    copyGraph.remove(node);
                    for (String neig : copyGraph.keySet()) {
                        copyGraph.get(neig).remove(node);
                    }
                }

            }
            if(!found){
                return false;
            }
        }
        Map<String, Integer> allocation = new HashMap<>();
        int nUsedregisters = m.getParams().size();
        nUsedregisters = m.isStaticMethod() ? nUsedregisters : nUsedregisters + 1;
        while (!stack.isEmpty()) {
            String node = stack.pop();
            Set<String> neighbors = interfGraph.get(node);
            Set<Integer> usedRegisters = new HashSet<>();

            for (String neighbor : neighbors) {
                if (allocation.containsKey(neighbor)) {
                    usedRegisters.add(allocation.get(neighbor));
                }
            }

            // Encontrar o menor registrador disponível
            int assigned = -1;
            for (int reg = nUsedregisters; reg < nRegisters + nUsedregisters; reg++) {
                if (!usedRegisters.contains(reg)) {
                    assigned = reg;
                    break;
                }
            }

            if (assigned == -1) {
                System.out.println("Error, no register for " + node);
                return false;
            }

            allocation.put(node, assigned);
        }
        for (var variable : allocation.keySet()) {
            m.getVarTable().get(variable).setVirtualReg(allocation.get(variable));
        }
        return true;
    }
}