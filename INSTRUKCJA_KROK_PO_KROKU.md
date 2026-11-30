# INSTRUKCJA KROK PO KROKU — od pobrania ZIP do działającego programu

Ta instrukcja jest celowo bardzo szczegółowa. Główna wersja dotyczy **Windows 11** (proponuję IntelliJ IDEA, ponieważ posiada wbudowany Maven). Na końcu jest krótsza instrukcja dla **macOS**.

## CZĘŚĆ A — WINDOWS 11: instalacja

### Krok 1. Rozpakuj ZIP

1. Pobierz plik `Kompilator-C-EVM.zip`.
2. Otwórz folder **Pobrane** i kliknij ZIP **prawym przyciskiem myszy**.
3. Kliknij **Wyodrębnij wszystkie** i potwierdź.
4. Powstanie folder `Kompilator-C-EVM`. Możesz przenieść go np. na **Pulpit**.
5. Otwórz folder: powinieneś widzieć **`pom.xml`**, **`README.md`**, foldery **`src`**, **`examples`** i **`docs`**. To właściwy poziom katalogu projektu. Jeśli widzisz tylko kolejny folder o tej samej nazwie, wejdź do środka.

**Nie otwieraj** pojedynczego pliku `.java` ani `.g4` jako całego projektu — otwórz cały folder `Kompilator-C-EVM`.

### Krok 2. Zainstaluj IntelliJ IDEA

1. Wejdź na https://www.jetbrains.com/idea/download/ .
2. Pobierz wersję IntelliJ IDEA udostępniającą **bezpłatne podstawowe funkcje Java/Maven** (w zależności od wersji strony może być oznaczona jako Community/Free).
3. Uruchom instalator `.exe`, przejdź przez instalację (możesz zostawić ustawienia domyślne).
4. Otwórz IntelliJ IDEA.

*Dlaczego IntelliJ, a nie sam Notatnik/VS Code?* IntelliJ ma wbudowaną obsługę Maven i bardzo ułatwia pierwszy start. Nie musisz wtedy ręcznie instalować Maven i konfigurować zmiennej PATH.

### Krok 3. Zainstaluj JDK 17 i podłącz je do IntelliJ

1. Wejdź na **https://adoptium.net/temurin/releases/?version=17**.
2. Wybierz system **Windows**, architekturę **x64**, typ **JDK** i pobierz instalator **`.msi`** wersji 17 (Temurin).
3. Uruchom instalator. Jeżeli w wyborze funkcji pojawia się opcja **Add to PATH** oraz **Set JAVA_HOME**, włącz je; dokończ instalację.
4. Zamknij i ponownie uruchom IntelliJ IDEA (żeby zobaczył nową Javę).
5. Otwórz w IntelliJ **Terminal**, wpisz `java -version` i naciśnij Enter. Powinieneś zobaczyć komunikat zawierający wersję **17** lub nowszą.
6. W IntelliJ kliknij **Open (Otwórz)** i wskaż cały folder `Kompilator-C-EVM` z kroku 1.
7. Jeżeli pojawi się pytanie o zaufanie do projektu, wybierz **Trust Project** — to Twój lokalny projekt.
8. Jeżeli projekt pokazuje **No SDK**, przejdź do **File -> Project Structure -> Project** i przy **SDK** wybierz zainstalowany JDK 17 (może być nazwany **Temurin 17**). Jeżeli nie widać go na liście, użyj **Add SDK -> JDK** i wskaż folder instalacji Temurin. Zatwierdź **Apply/OK**.

**Co powinieneś zobaczyć:** w strukturze projektu są m.in. `pom.xml` i `src/main/java`, a w terminalu polecenie `java -version` działa. To istotne, ponieważ później uruchomisz JAR właśnie z terminala.

### Krok 4. Nie szukaj ręcznie ANTLR4 ani EVM

- **ANTLR4** i jego biblioteka są zadeklarowane w `pom.xml` — Maven pobierze je przy budowaniu i automatycznie wygeneruje lexer oraz parser.
- **EVM** jest tutaj reprezentowana przez kod maszynowy generowany przez projekt i mały symulator `MiniEvm`; nie potrzeba Metamaska, Getha, Ganache ani sieci Ethereum.
- Do pierwszej kompilacji komputer potrzebuje **połączenia z internetem**, aby pobrać zależności.

## CZĘŚĆ B — WINDOWS 11: budowanie projektu

### Krok 5. Uruchom Maven z IntelliJ

1. Popatrz na **prawą krawędź IntelliJ** — znajdź zakładkę **Maven** (często ikona litery **m**). Otwórz ją.
2. Jeżeli nie widzisz Mavena: kliknij w panelu plików `pom.xml` prawym przyciskiem i użyj **Add as Maven Project** / **Load Maven Project** (nazwa zależy od wersji IDE).
3. W zakładce Maven rozwiń projekt oraz **Lifecycle**.
4. Kliknij dwa razy **clean** (usuwa wyniki poprzedniego budowania).
5. Następnie kliknij dwa razy **package** (uruchamia generowanie parsera, kompilację i testy).
6. Poczekaj na koniec działania komendy (na pierwszym uruchomieniu Maven pobierze biblioteki).

**Co powinieneś zobaczyć:** pod koniec logu `BUILD SUCCESS`. W katalogu projektu pojawi się nowy folder `target`, a w nim **`kompilator-c-evm-1.0.0.jar`**. Pojawi się też katalog `target/generated-sources/antlr4` z kodem parsera wygenerowanego przez ANTLR. Podczas budowania powinny również uruchomić się testy JUnit.

Jeśli pojawi się `BUILD FAILURE`, NIE przechodź dalej. Sprawdź część „Co gdy coś nie działa?” na końcu instrukcji.

### Krok 6. Uruchom program

1. W dolnym panelu IntelliJ kliknij zakładkę **Terminal** (jeśli jej nie ma: **View -> Tool Windows -> Terminal**).
2. Upewnij się, że terminal jest w katalogu projektu. Wpisz `dir` i naciśnij **Enter** — na liście powinien pojawić się `pom.xml`.
3. Skopiuj dokładnie tę komendę do terminala:

```powershell
java -jar target/kompilator-c-evm-1.0.0.jar examples/01_arytmetyka.c --run
```

4. Naciśnij **Enter**.

**Co powinieneś zobaczyć:**

```text
SUKCES: kompilacja zakończona poprawnie.
Plik HEX: ...\output\01_arytmetyka.hex
Plik ASM: ...\output\01_arytmetyka.asm
Plik BIN: ...\output\01_arytmetyka.bin
Rozmiar bytecode: ... bajtów.
Wynik wykonania EVM (main): 14
```

Ścieżki i liczba bajtów mogą się różnić od tego skróconego przykładu; ważny jest komunikat `SUKCES` oraz **wynik 14**.

### Krok 7. Obejrzyj wygenerowany kod EVM

1. W IntelliJ rozwiń folder **output** (może być konieczne odświeżenie widoku folderów).
2. Otwórz **`01_arytmetyka.asm`**. Powinieneś zobaczyć pozycje i nazwy instrukcji, np. `PUSH1`, `MSTORE`, `MLOAD`, `MUL`, `ADD`, `JUMP`, `RETURN`.
3. Otwórz **`01_arytmetyka.hex`**. Powinieneś zobaczyć jeden długi ciąg znaków zaczynający się od `0x`. To zapis kodu bajtowego EVM w systemie szesnastkowym.
4. Plik **`01_arytmetyka.bin`** zawiera surowe bajty. Nie jest zwykłym tekstem, dlatego nie musi wyświetlać się czytelnie w edytorze.

### Krok 8. Uruchom inne przykłady

Wpisuj polecenia po kolei w tym samym terminalu:

```powershell
java -jar target/kompilator-c-evm-1.0.0.jar examples/02_warunki.c --run
```

Oczekiwany wynik: **100**.

```powershell
java -jar target/kompilator-c-evm-1.0.0.jar examples/03_petla.c --run
```

Oczekiwany wynik: **15**.

```powershell
java -jar target/kompilator-c-evm-1.0.0.jar examples/04_funkcje.c --run
```

Oczekiwany wynik: **31**.

```powershell
java -jar target/kompilator-c-evm-1.0.0.jar examples/06_ujemne.c --run
```

Oczekiwany wynik: **-7**.

**Skrót:** po zbudowaniu pliku JAR możesz też dwukrotnie kliknąć `URUCHOM_WINDOWS.bat` w folderze projektu — sam uruchomi trzy dobre przykłady (14, 15, 31) i zatrzyma okno z wynikami.

### Krok 9. Pokaż wykrywanie błędów

Uruchom:

```powershell
java -jar target/kompilator-c-evm-1.0.0.jar examples/07_blad_typu.c --run
```

Pojawi się komunikat zaczynający się od `BLAD: Wiersz ...`, informujący o niezgodności typów. **To jest prawidłowy wynik testu negatywnego**, a nie awaria projektu! Analogicznie można sprawdzić pliki `08_blad_zmiennej.c`, `09_blad_funkcji.c`, `10_rekurencja.c`.

### Krok 10. Wpisz własny program

1. Skopiuj plik `examples/01_arytmetyka.c` w IntelliJ lub Eksploratorze Windows.
2. Nazwij kopię `examples/moj_program.c`.
3. Otwórz ją i zastąp zawartość takim kodem:

```c
int main() {
    int a = 10;
    int b = 20;
    return a + b;
}
```

4. Zapisz plik przez **Ctrl + S**.
5. Uruchom:

```powershell
java -jar target/kompilator-c-evm-1.0.0.jar examples/moj_program.c --run
```

Oczekiwany wynik: **30**. W folderze `output` pojawią się pliki `moj_program.hex`, `moj_program.asm`, `moj_program.bin`.

**Uwaga:** gdy edytujesz tylko plik `.c` z katalogu `examples`, nie musisz ponownie budować JAR-a. Gdy edytujesz pliki `.java` lub gramatykę `.g4`, zrób ponownie **package** w Maven.

## CZĘŚĆ C — macOS: droga przez Terminal

Jeśli wolisz uruchomić projekt na MacBooku:

1. Zainstaluj [Homebrew](https://brew.sh/), jeżeli go nie masz (instrukcja jest na oficjalnej stronie).
2. Otwórz **Terminal** (Aplikacje -> Narzędzia -> Terminal).
3. Zainstaluj Maven i JDK 17:

```bash
brew install maven
brew install --cask temurin@17
```

4. Zamknij i otwórz Terminal ponownie. Wpisz:

```bash
java -version
mvn -version
```

Powinny wyświetlić się wersje Java i Apache Maven. Sprawdź, czy Maven używa Javy 17 lub nowszej.

5. Rozpakuj ZIP, wejdź do folderu z `pom.xml` (przykładowo, jeśli folder jest w Pobranych):

```bash
cd ~/Downloads/Kompilator-C-EVM
```

6. Zbuduj projekt:

```bash
mvn clean package
```

7. Po `BUILD SUCCESS` uruchom:

```bash
java -jar target/kompilator-c-evm-1.0.0.jar examples/01_arytmetyka.c --run
```

Oczekiwany wynik: **14**. Pliki wynikowe znajdziesz w `output/`.

## CZĘŚĆ D — najczęstsze problemy

**1. Nie widzę `pom.xml` po otwarciu folderu.**  
Prawdopodobnie otworzyłeś niewłaściwy folder (o jeden poziom za wysoko). Otwórz podfolder, w którym leży `pom.xml`.

**2. IntelliJ zaznacza `MiniCLexer` / `MiniCParser` na czerwono.**  
Na początku jest to normalne, bo te klasy nie są zapisane ręcznie: dopiero ANTLR generuje je podczas budowania. Kliknij Maven -> Lifecycle -> **package**, odśwież zależności Maven. Sprawdź, czy powstał `target/generated-sources/antlr4`.

**3. `java` nie jest rozpoznawane w terminalu.**  
Nie zainstalowano JDK do systemu lub nie jest ono w zmiennej PATH. W IntelliJ ustaw JDK z kroku 3. Jeśli terminal nadal nie rozpoznaje `java`, zainstaluj systemowo [Eclipse Temurin 17 JDK](https://adoptium.net/temurin/releases/?version=17), zaznacz dodanie do PATH (jeśli instalator oferuje) i otwórz terminal na nowo.

**4. `Unable to access jarfile ...`.**  
Nie zbudowano jeszcze JAR-a (`BUILD SUCCESS`) lub terminal znajduje się w złym katalogu. Użyj `dir` (Windows) / `ls` (Mac), aby sprawdzić obecność `pom.xml`, a następnie sprawdź istnienie pliku `target/kompilator-c-evm-1.0.0.jar`.

**5. `BUILD FAILURE` + błędy połączenia z Maven Central.**  
Sprawdź internet. Maven musi pobrać pakiety do budowania, zwłaszcza przy pierwszym uruchomieniu. Spróbuj ponowić `package`.

**6. `BLAD: Wiersz ...`.**  
To świadoma diagnostyka kompilatora: wskazuje błąd w pliku `.c`. Szczególnie pliki z nazwą `blad` mają go zawierać.

**7. `Wynik wykonania EVM ...` w ogóle się nie pojawia.**  
Pamiętaj, aby dodać na końcu polecenia opcję `--run`. Bez niej program tylko generuje `.hex`, `.asm` i `.bin`.

**8. Terminal pokazuje, że Maven nie istnieje (`mvn is not recognized`).**  
Jeśli działasz przez zakładkę **Maven** w IntelliJ, samodzielna instalacja `mvn` w PATH nie jest potrzebna. Zbuduj projekt dwuklikiem **package** w zakładce Maven.

## CZĘŚĆ E — co pokazać prowadzącemu na zaliczeniu?

1. Otwórz gramatykę `MiniC.g4` i pokaż reguły leksykalne oraz składniowe.
2. Pokaż `SemanticAnalyzer.java` i wytłumacz sprawdzanie typów, deklaracji i funkcji.
3. Pokaż `EvmCodeGenerator.java` oraz `EvmAssembler.java` i krótko opowiedz o `MLOAD`, `MSTORE`, `JUMP`, `JUMPI`, `JUMPDEST`.
4. Uruchom `01_arytmetyka.c` i pokaż wynik `14`, a potem pliki `.asm` oraz `.hex`.
5. Uruchom `03_petla.c` i pokaż `15`, następnie `04_funkcje.c` i pokaż `31`.
6. Na koniec uruchom `07_blad_typu.c`, aby pokazać, że kompilator wykrywa błędy semantyczne.
7. Pokaż zielone wyniki testów JUnit z komendy Maven **test** / **package**.

**Krótka odpowiedź na pytanie „co wchodzi i wychodzi?”:** na wejściu jest plik `.c` z ograniczonym podzbiorem C, a na wyjściu kod bajtowy EVM (`.bin`, `.hex`) i czytelna postać instrukcji (`.asm`).
