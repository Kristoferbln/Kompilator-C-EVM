# Kompilator uproszczonego języka C do Ethereum Virtual Machine (EVM)

**Przedmiot:** Języki formalne i kompilatory  
**Autor:** [uzupełnij imię i nazwisko autora / obu autorów]  
**Temat projektu:** Kompilator z języka C do EVM  
**Technologie:** Java 17, ANTLR4 4.13.2, Maven, JUnit 5, instrukcje Ethereum Virtual Machine (EVM)

## 1. Cel projektu

Celem projektu jest implementacja kompilatora tłumaczącego pliki zapisane w **uproszczonym podzbiorze języka C** na kod bajtowy przeznaczony do uruchomienia w Ethereum Virtual Machine. Projekt przedstawia cały potok kompilacji: od analizy leksykalnej i składniowej, przez analizę semantyczną, aż do generowania plików `.hex`, `.asm` i `.bin`.

Dodatkowo projekt zawiera niewielki interpreter obsługujący generowane instrukcje EVM, dzięki czemu możliwe jest sprawdzenie wyniku działania programu bez instalowania blockchaina.

## 2. Wejście i wyjście

- **Wejście:** plik `.c`, np. `examples/01_arytmetyka.c`, zawierający program uproszczonego C.
- **Wyjście:** `output/01_arytmetyka.hex` z bytecode w zapisie `0x...`, `output/01_arytmetyka.asm` z listą instrukcji, `output/01_arytmetyka.bin` z surowymi bajtami.
- **Tryb opcjonalny:** `--run` wykonuje kod w miniinterpreterze EVM i pokazuje wartość zwracaną przez `main()`.

### Obsługiwany podzbiór C

| Element | Dostępność | Przykład |
|---|---|---|
| Typy | `int`, `bool` | `int x = 5; bool ok = true;` |
| Deklaracje i przypisania | tak | `int n; n = 3;` |
| Arytmetyka | `+ - * / %` | `return 2 + 3 * 4;` |
| Porównania | `== != < <= > >=` | `a >= b` |
| Logika | `! && \|\|` | `a > 0 && b > 0` |
| Warunki | `if`, `else` | `if (x > 0) return 1; else return 0;` |
| Pętle | `while` | `while (i < 5) { i = i + 1; }` |
| Funkcje | argumenty, typy, `return` | `int suma(int a, int b)` |
| Bloki i zasięg | tak | `{ int x = 1; }` |

**Każdy program wejściowy musi mieć `int main()` bez parametrów.** W tej wersji rekurencja jest zabroniona i wykrywana przez kompilator.

## 3. Gramatyka — ANTLR4

Plik `src/main/antlr4/pl/uczelnia/cevmin/MiniC.g4` definiuje reguły leksykalne i składniowe. Jako punkt wyjścia przyjęto schemat gotowych gramatyk C z projektu **[ANTLR grammars-v4 — C](https://github.com/antlr/grammars-v4/tree/master/c)** i ograniczono do konstrukcji obsługiwanych w niniejszej implementacji. Nie jest to pełna gramatyka standardu ISO C. Maven generuje z `.g4` kod klas `MiniCLexer` i `MiniCParser` podczas budowania.

Przykładowe reguły:

```antlr
program      : functionDecl+ EOF ;
functionDecl : type IDENT '(' parameters? ')' block ;
statement    : varDecl ';' | assignment ';' | ifStatement
             | whileStatement | returnStatement ';' | expr ';' | block | ';' ;
additive     : multiplicative (('+' | '-') multiplicative)* ;
```

## 4. Implementacja

1. **Lexer + parser ANTLR4** (`MiniC.g4`) dzielą tekst na tokeny i rozpoznają składnię.
2. **AstBuilder** (`AstBuilder.java`) tworzy AST — wewnętrzne drzewo programu.
3. **SemanticAnalyzer** (`SemanticAnalyzer.java`) sprawdza deklaracje, zasięgi, typy, wywołania funkcji, poprawność `return`, brak rekurencji.
4. **EvmCodeGenerator** (`EvmCodeGenerator.java`) tłumaczy instrukcje i wyrażenia na instrukcje EVM. Funkcje nierekurencyjne są rozwijane w miejscu wywołania (*inlining*).
5. **EvmAssembler** (`EvmAssembler.java`) wylicza adresy skoków i generuje `.hex`/`.asm`/`.bin`.
6. **MiniEvm** (`MiniEvm.java`) opcjonalnie uruchamia wygenerowany bytecode.

Dokładny opis architektury znajduje się w `docs/ARCHITEKTURA.md`.

## 5. Budowanie (Java 17+ i Maven)

W katalogu zawierającym `pom.xml` wykonaj:

```bash
mvn clean package
```

Maven automatycznie pobierze zależności ANTLR4/JUnit i wygeneruje parser, a następnie uruchomi testy. Przy poprawnym budowaniu zobaczysz `BUILD SUCCESS` i plik:

```text
target/kompilator-c-evm-1.0.0.jar
```

**Ważne:** do pierwszego budowania potrzebny jest internet. Alternatywnie skorzystaj z IntelliJ IDEA, które ma wbudowaną obsługę Maven. Nie trzeba osobno instalować ANTLR ani EVM.

## 6. Uruchomienie przykładu

```bash
java -jar target/kompilator-c-evm-1.0.0.jar examples/01_arytmetyka.c --run
```

Przykładowe wyjście (ścieżki będą zależeć od komputera):

```text
SUKCES: kompilacja zakończona poprawnie.
Plik HEX: .../output/01_arytmetyka.hex
Plik ASM: .../output/01_arytmetyka.asm
Plik BIN: .../output/01_arytmetyka.bin
Rozmiar bytecode: ... bajtów.
Wynik wykonania EVM (main): 14
```

Aby wybrać własny prefiks plików wynikowych:

```bash
java -jar target/kompilator-c-evm-1.0.0.jar examples/04_funkcje.c -o output/moj_test --run
```

Aby uzyskać pomoc:

```bash
java -jar target/kompilator-c-evm-1.0.0.jar --help
```

## 7. Przykładowe programy

| Plik | Funkcjonalność | Oczekiwany rezultat |
|---|---|---:|
| `01_arytmetyka.c` | Kolejność działań | `14` |
| `02_warunki.c` | `if/else`, porównania, `&&` | `100` |
| `03_petla.c` | Pętla `while`, suma 1–5 | `15` |
| `04_funkcje.c` | Parametry i wywołania funkcji | `31` |
| `05_logika.c` | Krótkie spięcie `\|\|` | `42` |
| `06_ujemne.c` | Liczby ujemne i `SDIV` | `-7` |
| `07_blad_typu.c` | Błąd semantyczny typu | `BLAD: ...` |
| `08_blad_zmiennej.c` | Niezadeklarowana zmienna | `BLAD: ...` |
| `09_blad_funkcji.c` | Nieprawidłowa liczba argumentów | `BLAD: ...` |
| `10_rekurencja.c` | Zakazana rekurencja | `BLAD: ...` |

Dla przykładów 07–10 błąd i kod wyjścia programu `1` są **oczekiwanym wynikiem**.

## 8. Testy automatyczne

Testy JUnit znajdują się w `src/test/java/pl/uczelnia/cevmin/CompilerTest.java`.

```bash
mvn test
```

Testy sprawdzają m.in. priorytet działań, liczby ze znakiem, zmienne i bloki, warunki, pętle, parametry, zagnieżdżone wywołania, krótkie spięcie, format wyniku oraz wykrywanie błędów składniowych i semantycznych. Każdy test pozytywny kompiluje program do bytecode i uruchamia go w symulatorze EVM.

## 9. Ograniczenia i interpretacja rezultatu

To edukacyjny kompilator **podzbioru C**, a nie pełny kompilator języka C, Solidity ani gotowy do wdrożenia kompilator smart kontraktów. `int` oznacza tu signed 256-bitową wartość EVM, co **różni się** od typowego `int` w C; brak `printf`, `#include`, tablic, wskaźników, rekurencji, funkcji systemowych i pełnego ABI. Niezainicjalizowane zmienne otrzymują zero. Dzielenie przez zero zachowuje się jak w EVM (wynik zero), a nie jak w C. Kod wynikowy stanowi **runtime bytecode**, bez kodu wdrożeniowego kontraktu. Symulator nie liczy gazu i nie łączy się z siecią Ethereum.

Opis ograniczeń i decyzji technicznych: `docs/ARCHITEKTURA.md`.

## 10. Źródła

- [Gramatyki C w antlr/grammars-v4](https://github.com/antlr/grammars-v4/tree/master/c)
- [ANTLR4 — dokumentacja pluginu Maven](https://www.antlr.org/api/maven-plugin/latest/usage.html)
- [Ethereum — opcodes EVM](https://ethereum.org/developers/docs/evm/opcodes/)
- [Maven — instalacja](https://maven.apache.org/install.html)
- [Adoptium — Java JDK](https://adoptium.net/)

## 11. Instrukcja dla początkującego

Pełne kroki instalacji, otwarcia projektu, budowania, uruchamiania i odczytywania wyników: **`INSTRUKCJA_KROK_PO_KROKU.md`**. Po zbudowaniu możesz dwukrotnie kliknąć `URUCHOM_WINDOWS.bat` (Windows) albo uruchomić `bash URUCHOM_MAC.sh` (macOS), by automatycznie wykonać trzy przykłady.
