// Wynik: 31 - dwa wywolania funkcji i argumenty.
int kwadrat(int x) {
    return x * x;
}

int dodaj(int a, int b) {
    return a + b;
}

int main() {
    int x = kwadrat(5);
    return dodaj(x, kwadrat(2)) + 2;
}
