package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.BinaryOpInstruction;
import org.specs.comp.ollir.inst.OpCondInstruction;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.specs.util.exceptions.NotImplementedException;

import java.util.HashMap;
import java.util.Map;

import static org.specs.comp.ollir.type.BuiltinKind.INT32;

public class JasminUtils {

    private final OllirResult ollirResult;
    private int ifIdx = 0;
    public JasminUtils(OllirResult ollirResult) {
        // Can be useful to have if you expand this class with more methods
        this.ollirResult = ollirResult;
    }


    public String getModifier(AccessModifier accessModifier) {
        return accessModifier != AccessModifier.DEFAULT ?
                accessModifier.name().toLowerCase() + " " :
                "";
    }
    public String optimizeLoadLiteral(LiteralElement literal){
        //System.out.println(literal.getType());
            if(literal.getType().toString().equals("INT32")){
                //System.out.println(literal.getLiteral());
                var value =  Integer.parseInt( literal.getLiteral());
                //System.out.println("VALUE");
                //System.out.println(value);
                if (value >= -1 && value <= 5) { // use iconst_<n> -> load a single BYTE
                    return "iconst_" + literal.getLiteral();
                } else if (value >= -128 && value <= 127) { // use bipush -> push BYTE
                    return "bipush " + literal.getLiteral();
                } else if (value >= -32768 && value <= 32767) { // use sipush -> push short
                    return "sipush " + literal.getLiteral();
                } else { // use ldc
                    return "ldc " + literal.getLiteral();
                }
            }
            // Handle boolean literals
            else if (literal.getType().toString().equals("BOOLEAN")) {
                // true → 1, false → 0
                if (literal.getLiteral().equals("1")) {
                    return "iconst_1";
                } else {
                    return "iconst_0";
                }
            }
            // Handle string literals
            else if (literal.getType().toString().equals("STRING")) {
                // Always use ldc for strings
                return "ldc \"" + literal.getLiteral() + "\"\n";
            }
            else {
                // Use ldc as a fallback (may need more specific handling later)
                return "ldc " + literal.getLiteral();
            }
    }

    public String optimizeIfCondition( BinaryOpInstruction invokeInstr){
        Element rightOperand = invokeInstr.getRightOperand();
        if(rightOperand.getType().toString().equals("INT32") && rightOperand.toString().equals("LiteralElement: 0.INT32") ){
            return "iflt ";

        }
        else{
            return "if_icmplt ";
        }
    }
    public String getIfLabel(){
        var ret = "" + this.ifIdx;
        increaseIfIdx();
        return ret ;

    }


    public  void increaseIfIdx(){
        this.ifIdx = this.ifIdx +1;
    }
}
