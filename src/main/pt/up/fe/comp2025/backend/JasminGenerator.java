package pt.up.fe.comp2025.backend;

import org.antlr.v4.codegen.model.Sync; // ??
import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;
import org.specs.comp.ollir.tree.TreeNode;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.specs.util.classmap.FunctionClassMap;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import pt.up.fe.specs.util.utilities.StringLines;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.specs.comp.ollir.type.BuiltinKind.*; // ??

/**
 * Generates Jasmin code from an OllirResult.
 * <p>
 * One JasminGenerator instance per OllirResult.
 */
public class JasminGenerator {

    private static final String NL = "\n";
    private static final String TAB = "   ";

    private final OllirResult ollirResult;

    List<Report> reports;

    String code;
    boolean increment = false;
    String IncOper = null;
    boolean wasInc = false;
    boolean checkedInc = false;
    AssignInstruction lastAssign = null;

    Method currentMethod;

    private final JasminUtils types;

    private final FunctionClassMap<TreeNode, String> generators;

    public JasminGenerator(OllirResult ollirResult) {
        this.ollirResult = ollirResult;

        reports = new ArrayList<>();
        code = null;
        currentMethod = null;

        types = new JasminUtils(ollirResult);

        this.generators = new FunctionClassMap<>();
        generators.put(ClassUnit.class, this::generateClassUnit);
        generators.put(Method.class, this::generateMethod);
        generators.put(AssignInstruction.class, this::generateAssign);
        generators.put(SingleOpInstruction.class, this::generateSingleOp);
        generators.put(LiteralElement.class, this::generateLiteral);
        generators.put(Operand.class, this::generateOperand);
        generators.put(ArrayOperand.class, this::generateArrayOperand);
        generators.put(BinaryOpInstruction.class, this::generateBinaryOp);
        generators.put(ReturnInstruction.class, this::generateReturn);
        generators.put(PutFieldInstruction.class, this::generatePutField);
        generators.put(GetFieldInstruction.class, this::generateGetField);
        generators.put(InvokeVirtualInstruction.class, this::generateInvokeVirtual);
        generators.put(InvokeSpecialInstruction.class, this::generateInvokeSpecial);
        generators.put(InvokeStaticInstruction.class, this::generateInvokeStatic);
        generators.put(NewInstruction.class, this::generateNewInstr);
        generators.put(OpCondInstruction.class, this::generateOpCondInstr);
        generators.put(SingleOpCondInstruction.class, this::generateSingleOpCondInstr);
        generators.put(UnaryOpInstruction.class, this::generateUnaryOp);
        generators.put(GotoInstruction.class,this::generateGotoInstr);
        generators.put(ArrayLengthInstruction.class, this::generateArrayLength);
    }

    private String apply(TreeNode node) {
        var code = new StringBuilder();
        // Print the corresponding OLLIR code as a comment
        //code.append("; ").append(node).append(NL);

        code.append(generators.apply(node));

        return code.toString();
    }


    public List<Report> getReports() {
        return reports;
    }

    public String build() {

        // This way, build is idempotent
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }

        return code;
    }

    private String generatePutField(PutFieldInstruction inst) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(inst);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        // Always put field in "this" object (assuming non-static context)
        code.append("aload_0\n");

        // Load the value to be stored into the field
        code.append(apply(inst.getValue()));

        // Get field name and type
        var fieldName = inst.getField().getName();
        var fieldType = convertToType(String.valueOf(inst.getField().getType())); //getJasminType(String.valueOf(inst.getField().getType()),false);

        // Get class name
        var className = ollirResult.getOllirClass().getClassName();

        // Emit putfield instruction
        code.append("putfield ").append(className).append("/")
                .append(fieldName).append(" ").append(fieldType).append("\n");

        return code.toString();
    }
// / //////////////////////////////////////////////////////////////////////////////////////////////////////////////////
    private String generateGetField(GetFieldInstruction inst) {
        var code = new StringBuilder();

        var labels = currentMethod.getLabels(inst);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        int vr = currentMethod.getVarTable().get(inst.getObject().getName()).getVirtualReg();

        String aload = "aload ";
        if (vr <= 3) aload = "aload_";

        // push object onto the stack
        code.append(aload).append(vr).append(NL);


        // get value from the field
        code.append("getfield ");


        var className = inst.getObject().toElement().getType();
        var name = className.toString();
        name = name.substring(name.lastIndexOf("(") + 1, name.length() - 1);
        code.append(name + "/" + inst.getField().getName());
        code.append(" ");

        // Add return type
        var returnType = convertToType(inst.getField().getType().toString());
        code.append(returnType).append(NL);

        return code.toString();
    }
// ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
    private String getJasminType(String ollirType, boolean isArray) {
        String baseType = switch (ollirType) {
            case "int" -> "I";
            case "boolean" -> "Z";
            case "void" -> "V";
            default -> "L" + ollirType + ";"; // object types
        };

        return isArray ? "[" + baseType : baseType;
    }
    private String convertToType(String olType){
        //System.out.println(olType);
        String type = "";
        switch (olType){
            case "INT32":
                type = "I";
                break;
            case "INT32[]":
                type =  "[I";
                break;
            case "STRING":
                type = "Ljava/lang/String;";
                break;
            case "STRING[]":
                type = "[Ljava/lang/String;";
                break;
            case "BOOLEAN":
                type = "Z";
                break;
            case "BOOLEAN[]":
                type = "[Z";
                break;
            case "VOID":
                type = "V";
                break;
            default:
                if (olType.startsWith("OBJECTREF(")) {
                    boolean isArray = olType.endsWith("[]");
                    String ar = "";
                    if (isArray) ar = "[";
                    String className = olType.substring("OBJECTREF(".length(), olType.length() - 1);
                    type = ar + "Ljava/lang/" + className.replace('.', '/') + ";";
                }
                break;
        }
        return type;
    }
    private String generateClassUnit(ClassUnit classUnit) {

        var code = new StringBuilder();

        // generate class name
        var className = ollirResult.getOllirClass().getClassName();
        code.append(".class ").append(className).append(NL).append(NL);

        // TODO: When you support 'extends', this must be updated
        var fullSuperClass = "java/lang/Object";

        code.append(".super ").append(fullSuperClass).append(NL);

        // generate a single constructor method
        var defaultConstructor = """
                ;default constructor
                .method public <init>()V
                    aload_0
                    invokespecial %s/<init>()V
                    return
                .end method
                """.formatted(fullSuperClass);
        code.append(defaultConstructor);

        // generate code for all other methods
        for (var method : ollirResult.getOllirClass().getMethods()) {

            // Ignore constructor, since there is always one constructor
            // that receives no arguments, and has been already added
            // previously
            if (method.isConstructMethod()) {
                continue;
            }

            code.append(apply(method));
        }

        return code.toString();
    }


    private String generateMethod(Method method) {
        //System.out.println("STARTING METHOD " + method.getMethodName());
        // set method
        currentMethod = method;

        var code = new StringBuilder();

        // calculate modifier
        var modifier = types.getModifier(method.getMethodAccessModifier());

        var methodName = method.getMethodName();
        var par = new StringBuilder();
        var ret = new StringBuilder();
        var params = "";
        var returnType = "";

        for(var param : method.getParams()){
            var type = param.getType();
            par.append(convertToType(type.toString()));

        }
        var type = method.getReturnType().toString();
        ret.append(convertToType(type));
        params = par.toString();
        returnType = ret.toString();
        var staticBool = false;
        if(currentMethod.isStaticMethod()){
            staticBool = true;
        }
        code.append("\n.method ").append(modifier);
        if(staticBool) code.append("static ");
        code.append(methodName).append("(" + params + ")" + returnType).append(NL);

        TotalLocalStacks stacksLocals = computeStackAndLocals(method);
        var stacks = stacksLocals.getStacks();
        var locals = stacksLocals.getLocals();


        // Add limits
        code.append(TAB).append(".limit stack ").append(stacks).append(NL);
        code.append(TAB).append(".limit locals ").append(locals).append(NL);

        for (var inst : method.getInstructions()) {
            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));

            code.append(instCode);
        }

        code.append(".end method\n");

        // unset method
        currentMethod = null;
        //System.out.println("ENDING METHOD " + method.getMethodName());
        return code.toString();
    }
    private boolean isIncrement(AssignInstruction assign){

        if (!(assign.getRhs() instanceof BinaryOpInstruction opInst)) {
            return false; // in increment operations, the rhs is an operation
        }

        if (!(opInst.getOperation().getOpType().toString().equals("ADD") || opInst.getOperation().getOpType().toString().equals("SUB") )){
            return false; // increment can be i++ or i--
        }

        if(opInst.getRightOperand() instanceof LiteralElement literal){
            if(!literal.getType().toString().equals("INT32")) return false;
            //if(!(assign.getSuccessorsAsInst().getFirst() instanceof  AssignInstruction nextAssign)) return false;
            var assigned = (Operand) opInst.getLeftOperand();
            //var operand = (Operand) opInst.getLeftOperand();
            IncOper = assigned.getName();
            increment = true;
            lastAssign = assign;
            return true;
        }
        return false;
    }
    private String generateIncrement(AssignInstruction assign) {
        var code = new StringBuilder();
        var opInst = (BinaryOpInstruction) assign.getRhs();
        int reg;
        String value;
        Operand operand = (Operand) opInst.getLeftOperand();
        reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
        var literal = (LiteralElement) opInst.getRightOperand();
        value = literal.getLiteral();
        if (opInst.getOperation().getOpType().toString().equals("ADD")){
            code.append("iinc ").append(reg).append(" "+value).append(NL);
        }
        if (opInst.getOperation().getOpType().toString().equals("SUB")){
            code.append("iinc ").append(reg).append(" -"+value).append(NL);
        }

        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(assign);
        for( var label : labels){
            code.append(label).append(":").append(NL);
        }

        if(increment){
            var operand = (Operand) assign.getDest();
            if(operand.getName().equals(IncOper)){
                wasInc = true;
                increment = false;
                checkedInc = true;
                code.append(generateIncrement(lastAssign));

            }
            else{
                increment = false;
                checkedInc = true;
                code.append(generateAssign(lastAssign));
            }
        }
        // store value in the stack in destination
        var lhs = assign.getDest();
        if(lhs instanceof ArrayOperand){
            var operand = (ArrayOperand) lhs;
            code.append(generateArrayOperand(operand));
            code.append(apply(assign.getRhs()));
            var type = operand.getType().toString();
            if (type.equals("INT32") || type.equals("BOOLEAN")){
                code.append("iastore ").append(NL);
            }
            else{
                code.append("aastore ").append(NL);
            }
            return code.toString();
        }
        if(checkedInc){
            checkedInc = false;
            if(wasInc){
                wasInc = false;
                return code.toString();
            }
        }
        else{
            if(isIncrement(assign)){
                var assigned = (Operand) assign.getDest();
                var op = (BinaryOpInstruction) assign.getRhs();
                var operand = (Operand) op.getLeftOperand();
                if(assigned.getName().equals(operand.getName())){
                    increment = false;
                    checkedInc = false;
                    return code.append(generateIncrement(assign)).toString();
                }
                return code.toString();
            }
        }
        var rhs = assign.getRhs();
        if (rhs.getChildren().getFirst() instanceof ArrayOperand arrayOp){
            code.append(generateArrayOperand(arrayOp));
            var type = arrayOp.getType().toString();
            if (type.equals("INT32") || type.equals("BOOLEAN")) {
                code.append("iaload").append(NL);
            } else {
                code.append("aaload").append(NL);
            }
            //return code.toString();
        }
        else{
            // generate code for loading what's on the right
            code.append(apply(rhs));
        }



        if (!(lhs instanceof Operand)) {
            throw new NotImplementedException(lhs.getClass());
        }

        var operand = (Operand) lhs;
        // Get the virtual register assigned to this operand
        var reg = currentMethod.getVarTable().get(operand.getName());
        int virtualReg = reg.getVirtualReg();

        // Determine store instruction based on operand type and virtual register index
        var type = operand.getType().toString();
        String storeInstruction;

        if (type.equals("INT32") || type.equals("BOOLEAN")){
            if (virtualReg >= 0 && virtualReg <= 3) {
                storeInstruction = "istore_" + virtualReg;
            } else {
                storeInstruction = "istore " + virtualReg;
            }
        }
        else{ // Assuming all other types are object references
            if (virtualReg >= 0 && virtualReg <= 3) {
                storeInstruction = "astore_" + virtualReg;
            } else {
                storeInstruction = "astore " + virtualReg;
            }
        }
        code.append(storeInstruction).append(NL);

        return code.toString();
    }


    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        var ret = types.optimizeLoadLiteral(literal);
        return ret + NL;
        //return "ldc " + literal.getLiteral() + NL;

    }


    private String generateArrayOperand(ArrayOperand arrayOper) {
        //System.out.println("ArrayOperand");
        var code = new StringBuilder();
        var reg = currentMethod.getVarTable().get(arrayOper.getName()).getVirtualReg();
        if (reg <= 3) code.append("aload_").append(reg).append(NL);
        else code.append("aload ").append(reg).append(NL);
        var index = arrayOper.getChildren().getFirst();
        code.append(apply(index));
        //System.out.println(index);
        return code.toString();
    }

    private String generateOperand(Operand operand) {
        var code = new StringBuilder();
        // get register
        var reg = currentMethod.getVarTable().get(operand.getName());
        // Handle case where operand has no virtual register mapping
        if (reg == null) {
            System.err.println("WARNING: Operand '" + operand.getName() + "' has no register.");
            return "";
        }
        // Determine load instruction based on operand type and virtual register index
        var type = operand.getType().toString();
        int r = reg.getVirtualReg();

        if (type.equals("INT32") || type.equals("BOOLEAN")) {
            code.append(r <= 3 ? "iload_" + r : "iload " + r);
        } else {
            code.append(r <= 3 ? "aload_" + r : "aload " + r);
        }

        code.append(NL);
        return code.toString();
    }


    private String generateBinaryOp(BinaryOpInstruction binaryOp) {
        var code = new StringBuilder();

        // load values on the left and on the right
        code.append(generators.apply(binaryOp.getLeftOperand()));
        code.append(generators.apply(binaryOp.getRightOperand()));

        // apply operation
        var op = switch (binaryOp.getOperation().getOpType()) {
            case ADD -> "iadd";
            case MUL -> "imul";
            case DIV -> "idiv";
            case SUB -> "isub";
            case SHR -> "ishr";
            case SHL -> "ishl";
            case SHRR -> "iushr";
            case AND, ANDB -> "iand";
            case OR,ORB -> "ior";
            case XOR -> "ixor";
            case LTH -> "if_icmplt";
            case GTH -> "if_icmpgt";
            case EQ -> "if_icmeq";
            case NEQ -> "if_icmpne";
            case LTE -> "if_icmple";
            case GTE -> "if_icmpge";
            case NOT, NOTB -> "icons_1" + NL + "ixor";


            default -> throw new NotImplementedException(binaryOp.getOperation().getOpType());
        };

        if(op.equals("if_icmplt")){
            var aux = new StringBuilder();
            aux.append(types.optimizeIfCondition(binaryOp));
            var labelIdx = types.getIfLabel();
            aux.append("j_true_").append(labelIdx);
            aux.append(NL);
            aux.append("iconst_0");
            aux.append(NL);
            aux.append("goto ").append("j_end").append(labelIdx);
            aux.append(NL);
            aux.append("j_true_").append(labelIdx).append(":").append(NL);
            aux.append(("iconst_1"));
            aux.append(NL);
            aux.append("j_end").append(labelIdx).append(":");
            aux.append(NL);

            code.append(aux);
        }
        else if(op.equals("if_icmpge")){
            var aux = new StringBuilder();
            aux.append(types.optimizeIfCondition(binaryOp)); // carrega operandos
            var labelIdx = types.getIfLabel();
            aux.append("j_true_").append(labelIdx).append(NL);
            aux.append("iconst_1").append(NL);
            aux.append("goto ").append("j_end").append(labelIdx).append(NL);
            aux.append("j_true_").append(labelIdx).append(":").append(NL);
            aux.append("iconst_0").append(NL);
            aux.append("j_end").append(labelIdx).append(":").append(NL);
            code.append(aux);
        }
        else{
            // -2 + 1

            code.append(op).append(NL);
        }
        return code.toString();
    }


    private String generateReturn(ReturnInstruction returnInst) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(returnInst);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        // not sure if its everything
        var type = returnInst.getReturnType().toString();
        switch (type){
            case "VOID":
                code.append("return").append(NL);
                break;
            case "INT32":
                code.append(generators.apply(returnInst.getOperand().get()));
                code.append("ireturn").append(NL);
                break;
            case "BOOLEAN":
                code.append(generators.apply(returnInst.getOperand().get()));
                code.append("ireturn").append(NL);
                break;
            default:
                code.append(generators.apply(returnInst.getOperand().get()));
                code.append("areturn").append(NL);
                break;
        }

        return code.toString();
    }
    // ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
    private String generateInvokeVirtual(InvokeVirtualInstruction invokeInstr) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(invokeInstr);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        var caller = (Operand) invokeInstr.getCaller();
        code.append(apply(caller));
        for (var arg : invokeInstr.getArguments()) {
            code.append(apply(arg));
        }

        var className = caller.getType().toString();
        className = className.substring(className.lastIndexOf("(") + 1, className.length() - 1);

        code.append("invokevirtual ").append(className).append("/");

        var methodName = ((LiteralElement) invokeInstr.getMethodName()).getLiteral();
        code.append(methodName);

        code.append("(");

        for (var arg : invokeInstr.getArguments()) {
            var type = arg.getType();
            code.append(convertToType(type.toString()));
        }

        String returnType = convertToType(invokeInstr.getReturnType().toString());
        code.append(")").append(returnType).append(NL);
        return code.toString();
    }

    private String generateInvokeSpecial(InvokeSpecialInstruction invokeInstr) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(invokeInstr);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        var caller = (Operand) invokeInstr.getCaller();
        code.append(apply(caller));
        for (var arg : invokeInstr.getArguments()) {
            code.append(apply(arg));
        }

        var className = caller.getType().toString();
        className = className.substring(className.lastIndexOf("(") + 1, className.length() - 1);

        code.append("invokespecial ").append(className).append("/<init>");

        code.append("(");

        for (var arg : invokeInstr.getArguments()) {
            var type = arg.getType();
            code.append(convertToType(type.toString()));
        }

        String returnType = convertToType(invokeInstr.getReturnType().toString());
        code.append(")").append(returnType).append(NL);
        return code.toString();
    }

    private String generateInvokeStatic(InvokeStaticInstruction invokeInstr) {
        var code = new StringBuilder();

        var labels = currentMethod.getLabels(invokeInstr);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        var caller = (Operand) invokeInstr.getCaller();//        System.out.println(caller);

        //code.append(apply(caller));
        for (var arg : invokeInstr.getArguments()) {
            code.append(apply(arg));
            //System.out.println(arg);
        }
        code.append("invokestatic ").append(caller.getName()).append("/");

        var methodName = ((LiteralElement) invokeInstr.getMethodName()).getLiteral();

        code.append(methodName).append("(");

        for (var arg : invokeInstr.getArguments()) {
            var type = arg.getType();
            code.append(convertToType(type.toString()));
        }

        String returnType = convertToType(invokeInstr.getReturnType().toString());
        code.append(")").append(returnType).append(NL);
        return code.toString();
    }

    private String generateNewInstr(NewInstruction newInstr) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(newInstr);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        var caller = (Operand) newInstr.getCaller();
        var name = caller.getName();
        if(name.equals("array")){
            code.append(apply(newInstr.getArguments().getFirst()));
            code.append("newarray int").append(NL);
            return code.toString();
        }
        code.append("new ").append(name).append(NL);
        var className = getJasminType(newInstr.getReturnType().toString(), false);
        //return "new " + className + "\n" +
        //        "dup\n";
        return code.toString();
    }

    private String generateOpCondInstr(OpCondInstruction opCondInstr) {
        var code = new StringBuilder();

        var labels = currentMethod.getLabels(opCondInstr);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        //var label = invokeInstr.getLabel();

        var operand = opCondInstr.getCondition();
        if( operand instanceof  BinaryOpInstruction binaryOpInstruction){
            var aux = apply(binaryOpInstruction);
            code.append(aux);

        }
        if(operand instanceof UnaryOpInstruction unaryOpInstruction){
            var aux = apply(unaryOpInstruction);
            code.append(aux);
        }
        code.append("ifne ").append(opCondInstr.getLabel());


        /*
        if (operand instanceof BinaryOpInstruction binaryOpInstruction){
            var leftOperand = generators.apply(binaryOpInstruction.getLeftOperand());
            var rightOperand = generators.apply(binaryOpInstruction.getRightOperand());
            var binOpType = binaryOpInstruction.getOperation().getOpType();
            code.append(leftOperand).append(rightOperand).append("isub").append(NL);
            switch (binOpType){
                // adicionar código para as outras operações caso seja necessário
                case LTH -> {
                    code.append("iflt ");
                }
                case GTH -> {
                    code.append("ifgt ");
                }
                case GTE ->{
                    code.append("ifge ");
                }
                case LTE -> {
                    code.append("ifle ");
                }
                case EQ -> {
                    code.append("ifeq ");
                }
                case NEQ -> {
                    code.append("ifne ");
                }
                default -> throw new NotImplementedException(binaryOpInstruction.getOperation().getOpType());
            };
            code.append(label);
        }
         */

        return code.toString();
    }

    private String generateSingleOpCondInstr(SingleOpCondInstruction inst) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(inst);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        var cond = inst.getCondition();
        var aux = apply(cond);
        //System.out.println(aux);
        code.append(aux);
        code.append("ifne ").append(inst.getLabel()).append(NL);
        //code.append(apply(inst.getCondition()));
        //code.append("ifeq ").append(inst.getLabel()).append("\n");
        return code.toString();
    }

    private String generateGotoInstr(GotoInstruction inst) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(inst);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        return code.toString() + "goto " + inst.getLabel() + "\n";
    }

    private String generateArrayLength(ArrayLengthInstruction arrayLengthInstr) {
        var code = new StringBuilder();
        var labels = currentMethod.getLabels(arrayLengthInstr);
        for( var label : labels){
            //System.out.println(label);
            code.append(label).append(":").append(NL);
        }
        var array = (Operand) arrayLengthInstr.getCaller();
        //System.out.println(array.getName());
        var reg = currentMethod.getVarTable().get(array.getName());
        if (reg.getVirtualReg() <= 3) code.append("aload_").append(reg.getVirtualReg()).append(NL);
        else code.append("aload ").append(reg.getVirtualReg()).append(NL);
        code.append("arraylength").append(NL);
        return code.toString();
    }

    private String generateUnaryOp(UnaryOpInstruction unaryOp) {
        var code = new StringBuilder();

        // load values on the left and on the right
        code.append(generators.apply(unaryOp.getOperand()));

        // apply operation
        var op = switch (unaryOp.getOperation().getOpType()) {
            case NOT, NOTB -> "iconst_1" + NL + "ixor";

            default -> throw new NotImplementedException(unaryOp.getOperation().getOpType());
        };

        code.append(op).append(NL);

        return code.toString();
    }

    // ////////////////////////////////////////////////////////////////////////////////////////////////////////////////

    private TotalLocalStacks computeStackAndLocals(Method method) {
        //System.out.println("computeStackAndLocals for METHOD");

        var isStatic = method.isStaticMethod();
        //System.out.println(isStatic);
        LocalStacks tracker;
        if( isStatic){
            //System.out.println("isStatic");
             tracker = new LocalStacks(0, 0, 0);
        } else{
            tracker = new LocalStacks(0, 0, 1);
        }
        //tracker = new LocalStacks(0, 1, 0); // Initial: 0 stack, 1 local (for 'this' in non-static)

        LocalStacks finalTracker = tracker;
        method.getParams().stream()
                .filter(Operand.class::isInstance)
                .map(Operand.class::cast)
                .forEach(param -> {
                    int regIndex = currentMethod.getVarTable().get(param.getName()).getVirtualReg() + 1;
                    //System.out.println("RegIdx");
                    //System.out.println(regIndex);
                    finalTracker.totalLocals = Math.max(finalTracker.totalLocals, regIndex);
                });

        method.getInstructions().forEach(instruction -> analyzeInstruction(finalTracker, instruction));

        return new TotalLocalStacks(tracker.totalStacks, tracker.totalLocals);
    }

    private void analyzeInstruction(LocalStacks tracker, Instruction instruction) {
        switch (instruction.getInstType()) {
            case ASSIGN -> handleAssign(tracker, (AssignInstruction) instruction);
            case UNARYOPER -> simulateUnaryOp(tracker);
            case BINARYOPER -> simulateBinaryOp(tracker);
            case CALL -> simulateCall(tracker, (CallInstruction) instruction);
            case RETURN -> simulateReturn(tracker, (ReturnInstruction) instruction);
            case GETFIELD-> handleGetField(tracker, (GetFieldInstruction) instruction);//simulatePush(tracker, 1); // Rough estimate
            case PUTFIELD -> handlePutField(tracker, (PutFieldInstruction) instruction);
            case NOPER -> handleNoper(tracker, (SingleOpInstruction) instruction); // Rough estimate
            case BRANCH -> handleCondition(tracker, instruction);
            case LDC -> handleLoadConst(tracker, instruction);
            default -> {}
        }
    }

    private void handleGetField(LocalStacks tracker, GetFieldInstruction getInst){
        //System.out.println("handleGetField");
        simulatePush(tracker,1); // pushes this to stack
        simulatePop(tracker,1);  // pops this from stack
        simulatePush(tracker, 1); // pushes field to stack
        // Useless ? Reg is always 0
        int reg = currentMethod.getVarTable().get(getInst.getObject().getName()).getVirtualReg();
        tracker.totalLocals = Math.max(tracker.totalLocals, reg);
        //System.out.println(reg);

    }
    private void handlePutField(LocalStacks tracker, PutFieldInstruction putInst){
        //System.out.println("handlePutField");
        simulatePush(tracker, 2);
        simulatePop(tracker, 2);
        // Useless ? Reg is always 0
        int reg = currentMethod.getVarTable().get(putInst.getObject().getName()).getVirtualReg();
        tracker.totalLocals = Math.max(tracker.totalLocals, reg);
        //System.out.println(reg);
        // Does (+2 -2)
        // No influence in Locals
    }

    private void handleNoper(LocalStacks tracker, SingleOpInstruction noper){
        //System.out.println("handleNoper");
        var singleOp = noper.getSingleOperand();
        var lit = singleOp.isLiteral();
        if(!lit){
            if( singleOp instanceof ArrayOperand arrOp){
                simulatePush(tracker, 1);
                simulatePush(tracker, 1);
                simulatePop(tracker, 1);
                simulatePop(tracker, 1);
                simulatePush(tracker, 1);
                int reagAux = currentMethod.getVarTable().get( arrOp.getName()).getVirtualReg() + 1;
                tracker.totalLocals = Math.max(tracker.totalLocals, reagAux);
                return;
            }
        }
        // -------------

        simulatePush(tracker, 1);
        var literal = noper.getSingleOperand().isLiteral();
        if(literal){return;}

        var op = (Operand) noper.getSingleOperand();
        //System.out.println("op.String: ");
        //System.out.println(op.toString());
        int reg = currentMethod.getVarTable().get( op.getName()).getVirtualReg() + 1;
        //System.out.println("handleNoper reg");
        System.out.println(reg);
        tracker.totalLocals = Math.max(tracker.totalLocals, reg);
    }
    private void handleLoadConst(LocalStacks tracker, Instruction ldc){
        //System.out.println("HANDLE LDC");
        simulatePush(tracker, 1);
    }


    private void handleAssign(LocalStacks tracker, AssignInstruction assign) {
        //System.out.println("handleAssign");
        //System.out.println(tracker.totalLocals);
        //analyzeInstruction(tracker, assign.getRhs());

        if (assign.getDest() instanceof Operand op) {
            int reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg() + 1;
            //System.out.println("HANDLE ASSIGN reg");
            //System.out.println(reg);
            tracker.totalLocals = Math.max(tracker.totalLocals, reg);
            if( op instanceof ArrayOperand){
                simulatePush(tracker,1);
                simulatePush(tracker,1);
                analyzeInstruction(tracker, assign.getRhs());
                simulatePop(tracker, 1);
                simulatePop(tracker, 1);
                simulatePop(tracker, 1);

            }
            else{
                analyzeInstruction(tracker, assign.getRhs());
                simulatePop(tracker, 1); // storing a value

            }
        } else{
            analyzeInstruction(tracker, assign.getRhs());
            simulatePop(tracker, 1); // storing a value
        }


    }

    private void simulateUnaryOp(LocalStacks tracker) {
        simulatePush(tracker, 1); // e.g. loading 1
        simulatePop(tracker, 2);  // binary op like ixor needs 2
        simulatePush(tracker, 1); // result of operation
    }

    private void simulateBinaryOp(LocalStacks tracker) {
        simulatePush(tracker, 2); // operands
        simulatePop(tracker, 2);
        simulatePush(tracker, 1); // result
    }

    private void simulateCall(LocalStacks tracker, CallInstruction call) {
        //System.out.println("simulateCall");
        //System.out.println("Current stack: ");
        //System.out.println(tracker.totalLocals);
        // STACK
        int argsCount = call.getArguments().size();
        var invocation = call.getInvocationKind();
        //System.out.println("invocation:");
        //System.out.println(invocation);
        //System.out.println("argsCount:");
        //System.out.println(argsCount);
        if( invocation.equals("InvokeVirtual")){
            //System.out.println("Virtual");
            simulatePush(tracker, 1); // Push THIS to stack
            simulatePush(tracker, argsCount); // Push args to stack
            simulatePop(tracker, argsCount);
            simulatePop(tracker, 1); // Pop this from stack
        } else if (invocation.equals("InvokeStatic")){
            //System.out.println("Static");
            simulatePush(tracker, argsCount); // Push args to stack
            simulatePop(tracker, argsCount);
        } else if (invocation.equals("InvokeSpecial")){
            //simulatePush(tracker, 1);
            //simulatePop(tracker, 1); // Pop Obj from stack
            simulatePush(tracker, argsCount); // Push args to stack
            simulatePop(tracker, argsCount);
            simulatePop(tracker, 1); // Pop Obj from stack
            simulatePush(tracker, 1);
        }   else if( invocation.equals(("New"))){
            simulatePush(tracker, 1); // Push Class Obj to stack
            //System.out.println("New type instruction CALL");

        } else{System.out.println("Not implemented");}

        if(invocation.equals("InvokeVirtual")) {
            if (!call.getReturnType().toString().equals("void")) {
                simulatePush(tracker, 1); // method returns value
            }
        }
        // LOCALS

        if( argsCount > 0){
            List<Element> args = call.getArguments();
            for(Element arg : args ){
                if( arg instanceof  Operand op){
                    int reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg() + 1;
                    //System.out.println("REG");
                    //System.out.println(reg);
                    tracker.totalLocals = Math.max(tracker.totalLocals, reg);
                }
            }
        }

    }

    private void simulateReturn(LocalStacks tracker, ReturnInstruction ret) {
        if (ret.hasReturnValue()) {
            simulatePush(tracker, 1);
            simulatePop(tracker, 1);
        }
    }

    private void handleCondition(LocalStacks tracker, Instruction instruction) {
        if (instruction instanceof OpCondInstruction) {
            simulatePush(tracker, 2); // operands for comparison
            simulatePop(tracker, 2);
            simulatePush(tracker, 1); // result (e.g., bool)
            simulatePop(tracker, 1); // consumed by if instruction
        } else if (instruction instanceof SingleOpCondInstruction) {
            simulatePush(tracker, 1);
            simulatePop(tracker, 1);
        }
    }

    private void simulatePush(LocalStacks tracker, int amount) {
        tracker.stackAux += amount;
        tracker.totalStacks = Math.max(tracker.totalStacks, tracker.stackAux);
    }

    private void simulatePop(LocalStacks tracker, int amount) {
        tracker.stackAux -= amount;
        tracker.stackAux = Math.max(tracker.stackAux, 0); // avoid negative stack
    }

}