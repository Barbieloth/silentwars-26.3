package me.barbieloth.silentwars.industry;

// Internal storage only. Keep sub-joule losses between ticks and world saves.
public final class JouleBuffer {
    private final int capacity;
    private final Runnable dirty;
    private double joules;

    JouleBuffer(int capacity, Runnable dirty) {
        this.capacity = capacity;
        this.dirty = dirty;
    }

    public int getCapacityAsInt() { return capacity; }
    public int getAmountAsInt() { return (int)joules; }
    public double amount() { return joules; }
    public void set(double value) {
        double next = Double.isFinite(value) ? Math.clamp(value,0,capacity) : 0;
        if (next != joules) {
            joules = next;
            dirty.run();
        }
    }
}
