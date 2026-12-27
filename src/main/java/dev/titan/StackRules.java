package dev.titan;

/** Leave enough headroom for two full x5 storage slots to be combined with int arithmetic. */
public final class StackRules {
    private StackRules() {}
    public static final int BASE=64, MAX=Integer.MAX_VALUE/10;
    private static volatile int size=BASE;
    public static int limit() { return size; }
    public static boolean valid(int n) { return n>=BASE && n<=MAX; }
    public static void update(int n) { size=valid(n) ? n : BASE; }
}
