// Celowy blad: rekurencja jest niedozwolona w tej wersji.
int f(int x) {
    if (x == 0) {
        return 0;
    }
    return f(x - 1);
}
int main() {
    return f(3);
}
