// Wynik: 42 - operator || nie wywoluje prawej strony gdy lewa jest true.
int main() {
    int x = 0;
    if (true || (10 / x > 1)) {
        return 42;
    }
    return 0;
}
