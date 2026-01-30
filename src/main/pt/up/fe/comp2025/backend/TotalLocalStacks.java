package pt.up.fe.comp2025.backend;

public class TotalLocalStacks {
    private int stacks;
    private int locals;

    public TotalLocalStacks(int stacks, int locals){
        this.stacks = stacks;
        this.locals = locals;
    }

    public int getStacks() {
        return stacks;
    }

    public int getLocals() {
        return locals;
    }

    public void setStacks(int stacks) {
        this.stacks = stacks;
    }

    public void setLocals(int locals) {
        this.locals = locals;
    }

}