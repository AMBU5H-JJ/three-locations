package app.threelocations.demo;

public class CounterTest {
    public static void main(String[] args) {
        Counter counter = new Counter();
        for (int i = 0; i <= 3; i++) {
            if (!counter.label().equals("Clicks: " + i)) throw new AssertionError(counter.label());
            counter.increment();
        }
        System.out.println("CounterTest passed");
    }
}
