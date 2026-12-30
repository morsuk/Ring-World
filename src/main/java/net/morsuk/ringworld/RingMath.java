package net.morsuk.ringworld;

public final class RingMath {
    public enum Beyond { CLAMP, REPEAT, FALLBACK }

    private RingMath() {}

    public static int indexAt(double distance, int[] thickness, Beyond beyond, int repeatFrom) {
        long total = 0;
        long loopStart = 0;
        for (int i = 0; i < thickness.length; i++) {
            if (i == repeatFrom) loopStart = total;
            total += thickness[i];
        }
        if (distance >= total) {
            switch (beyond) {
                case CLAMP -> { return thickness.length - 1; }
                case FALLBACK -> { return -1; }
                case REPEAT -> distance = loopStart + (distance - loopStart) % (total - loopStart);
            }
        }
        long end = 0;
        for (int i = 0; i < thickness.length; i++) {
            end += thickness[i];
            if (distance < end) return i;
        }
        return thickness.length - 1;
    }
}
