# Architektura — kompilator C -> EVM

## 1. Dlaczego uproszczony C?

Pełne C wymaga m.in. wskaźników, tablic, struktur, preprocesora i rozbudowanych zasad konwersji typów. W tym projekcie celowo wybrano niewielką, dobrze zdefiniowaną część języka, aby pokazać **cały** proces kompilacji (od źródła do bajtów EVM).

Gramatyka `MiniC.g4` została przygotowana jako ograniczona adaptacja schematu gramatyk C dostępnych w [ANTLR grammars-v4](https://github.com/antlr/grammars-v4/tree/master/c). Nie kopiowano pełnej gramatyki C23 — byłaby nieadekwatna do zaimplementowanej semantyki. Opis źródła jest podany także w README.

## 2. Etapy przetwarzania

```
program.c
   |
   v
ANTLR4 Lexer (MiniC.g4) -> tokeny
   |
   v
ANTLR4 Parser (MiniC.g4) -> drzewo parsowania
   |
   v
AstBuilder -> AST (Ast.java)
   |
   v
SemanticAnalyzer -> tablica funkcji, tablice symboli, kontrola typów
   |
   v
EvmCodeGenerator -> instrukcje EVM z etykietami
   |
   v
EvmAssembler -> relokacja adresów i serializacja
   |
   +----> *.asm (czytelny listing)
   +----> *.hex (kod EVM zapisany jako hex)
   +----> *.bin (surowe bajty do wykonania)
   |
   v
MiniEvm (opcjonalna symulacja) -> wynik return main()
```

## 3. Obsługiwane konstrukcje

- `int` (signed int256), `bool` (0 / 1), funkcje zwracające `int`/`bool`, parametry, `return`.
- Deklaracje `int a;`, `int a = 1;`, przypisania `a = 2;`, bloki i lokalny zasięg zmiennych.
- `+`, `-`, `*`, `/`, `%`, jednoargumentowe `-`, `==`, `!=`, `<`, `<=`, `>`, `>=`, `!`, `&&`, `||`.
- `if/else`, `while`, wyrażenie zakończone `;` (np. wywołanie funkcji).
- Wywołania funkcji z parametrami i kontrolą liczby/typów argumentów.
- Poprawna obsługa priorytetów, kolejności działań i krótkiego spięcia `&&`/`||`.

## 4. Reprezentacja danych i instrukcje EVM

Każda zmienna otrzymuje oddzielne 32 bajty pamięci EVM. Rezerwacja rozpoczyna się od offsetu `0x20`, żeby pamięć `[0x00..0x1f]` przeznaczyć na wynik `main`. Przy wczytywaniu zmiennej generator emituje `PUSH<n> addr` i `MLOAD`; przy zapisywaniu `PUSH<n> addr` i `MSTORE`. Porównania liczb ze znakiem korzystają z `SLT`/`SGT`, dzielenie z `SDIV`, reszta z `SMOD`.

`if` i `while` są realizowane przez `ISZERO`, `PUSH2 target`, `JUMPI`, `JUMP` i `JUMPDEST`. W assemblerze etykiety są zastępowane rzeczywistymi adresami instrukcji. Każde wyrażenie umieszcza jedną wartość na stosie EVM; wyrażenia, których wartość jest ignorowana, kończą się `POP`.

Funkcje są **rozwijane w miejscu wywołania** (*inlining*). Ich parametry dostają osobne obszary pamięci, a `return` przekazuje wynik przez stos. Dlatego ta demonstracyjna implementacja odrzuca rekursję bezpośrednią i pośrednią. Nie implementuje konwencji wywołań EVM ani Solidity ABI.

Po `main` wynik jest zapisywany przez `MSTORE(0, value)`, po czym wykonywany jest `RETURN(0, 32)`. Otrzymany bytecode jest **runtime bytecode**, nie kontraktem gotowym do wdrożenia przez transakcję tworzącą kontrakt (brak creation code i ABI dispatchera).

## 5. Sprawdzanie semantyczne

1. Funkcje nie mogą mieć tej samej nazwy; wymagane `int main()` bez parametrów.
2. Zmienne muszą zostać zadeklarowane przed użyciem; duplikat w jednym zakresie jest błędem, przesłanianie w zagnieżdżonym zakresie jest dopuszczalne.
3. Operatory i `return` muszą być zgodne z typami; `if` i `while` wymagają `bool`.
4. Wywoływana funkcja musi istnieć i dostać właściwą liczbę i typy argumentów.
5. Funkcja musi dawać `return` na każdej ścieżce; sprawdzenie jest konserwatywne (pętla nie wystarcza do dowodu powrotu).
6. Graf wywołań nie może zawierać cykli, ponieważ generator rozwija funkcje w miejscu wywołania.

## 6. Różnice względem prawdziwego C i pozostałe ograniczenia

- Tylko `int` i `bool`, bez wskaźników, tablic, struktur, `for`, `switch`, `printf`, `#include`, zmiennych globalnych i konwersji typów.
- `int` to **256-bitowa liczba ze znakiem EVM**, a nie typowy 32-bitowy `int` z C. Przepełnienie ma semantykę modulo `2^256`.
- Niezainicjalizowana zmienna dostaje wartość `0` (w prawdziwym C nie jest to ogólna reguła).
- Zwracana wartość `main` jest 32-bajtowym słowem EVM, nie kodem wyjścia systemu operacyjnego.
- Dzielenie przez zero w EVM daje `0` (C traktuje je jako zachowanie niezdefiniowane).
- Nie ma rekurencji; funkcje rozwijane w kodzie powodują wzrost rozmiaru programu.
- Maksymalny bytecode to 65535 bajtów (ponieważ relokacje używają `PUSH2`).
- `MiniEvm` implementuje tylko instrukcje używane przez generator: nie liczy gazu i nie emuluje transakcji.
- To projekt dydaktyczny, nie kompilator produkcyjny ani narzędzie do publikowania kontraktów na blockchainie.

## 7. Co mierzą testy?

Testy integracyjne kompilują krótkie programy C, uruchamiają wygenerowane bajty i porównują wynik z oczekiwaną liczbą. Testy negatywne sprawdzają, czy kompilator świadomie odrzuca błędne programy. Testy obejmują również skoki i relokacje, liczby ujemne, zagnieżdżone funkcje, zasięgi zmiennych i priorytety operatorów.

## 8. Dokumentacja źródłowa

- https://github.com/antlr/grammars-v4/tree/master/c — gramatyki C dla ANTLR (punkt wyjścia dla doboru reguł).
- https://www.antlr.org/api/maven-plugin/latest/usage.html — generowanie lexerów i parserów z Maven.
- https://ethereum.org/en/developers/docs/evm/opcodes/ — lista instrukcji i ich semantyka.
