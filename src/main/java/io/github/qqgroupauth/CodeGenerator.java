package io.github.qqgroupauth;

import java.security.SecureRandom;

public final class CodeGenerator {
    private static final SecureRandom RANDOM = new SecureRandom();

    private CodeGenerator() {
    }

    public static String numeric(int length) {
        int max = (int) Math.pow(10, length);
        return String.format("%0" + length + "d", RANDOM.nextInt(max));
    }
}
