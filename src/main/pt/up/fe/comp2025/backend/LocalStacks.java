package pt.up.fe.comp2025.backend;

public class LocalStacks {
    public int totalStacks;
    public int stackAux;
    public int totalLocals;

    public LocalStacks(int totalStacks, int stackAux, int totalLocals) {
        this.totalStacks = totalStacks;
        this.stackAux = stackAux;
        this.totalLocals = totalLocals;
    }
}