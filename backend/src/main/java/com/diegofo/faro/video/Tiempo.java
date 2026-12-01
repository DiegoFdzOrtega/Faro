package com.diegofo.faro.video;

/** 754.2 segundos → "12:34"; 3725 → "1:02:05". */
public final class Tiempo {

    private Tiempo() {
    }

    public static String formato(double segundos) {
        long s = Math.max(0, (long) Math.floor(segundos));
        long h = s / 3600, m = (s % 3600) / 60, r = s % 60;
        return h > 0 ? "%d:%02d:%02d".formatted(h, m, r) : "%d:%02d".formatted(m, r);
    }
}
