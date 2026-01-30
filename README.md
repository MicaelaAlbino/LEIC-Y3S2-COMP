# Compiler Project

Contains a reference implementation for the compiler project.

## Extras implemented:
Static methods are suported;

In AST Optimization:

- Copy Propagation:

The instructions of the type x = x; are removed because it is dead code.


- Algebraic Simplification:

The Binary operations that involve nuetral values are replaced with a simplifyed version:
For example, if a = b * 1; -> a = b;


## Group members

- Afonso Poças (up20202008323@edu.fe.up.pt)
- Gonçalo Moreira (up202205521@up.pt)
- Micaela Albino (up202205527@edu.fe.up.pt)

## Work Distribution

- Afonso Poças - 33.33 %
- Gonçalo Moreira - 33.33 %
- Micaela Albino - 33.33 %
