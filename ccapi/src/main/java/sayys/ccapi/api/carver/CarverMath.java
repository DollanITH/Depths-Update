package sayys.ccapi.api.carver;

/**
 * Modern vanilla's sine and cosine. They index their table with a double product, 1.12.2's {@code MathHelper} with a
 * float one, which would change the carvers' shapes.
 */
final class CarverMath {
    private static final double TABLE_SCALE = 10430.378350470453;
    private static final float[] SIN = new float[65536];

    static {
        for (int i = 0; i < SIN.length; i++) {
            SIN[i] = (float) Math.sin(i / TABLE_SCALE);
        }
    }

    private CarverMath() {}

    static float sin(double value) {
        return SIN[(int) ((long) (value * TABLE_SCALE) & 65535L)];
    }

    static float cos(double value) {
        return SIN[(int) ((long) (value * TABLE_SCALE + 16384.0F) & 65535L)];
    }
}
