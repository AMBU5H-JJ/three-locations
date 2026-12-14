package app.threelocations.demo;

final class Counter {
    private int value;

    String label() {
        return "Clicks: " + value;
    }

    void increment() {
        value++;
    }
}
