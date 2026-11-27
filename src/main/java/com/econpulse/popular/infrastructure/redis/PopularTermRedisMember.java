package com.econpulse.popular.infrastructure.redis;

/**
 * Encodes an economic term ID as a popular-term Sorted Set member.
 *
 * <p>The member is {@code Long.MAX_VALUE - id}, zero-padded to 19 digits. Fixed width makes
 * lexicographic order match numeric order, and the complement reverses it, so Redis's
 * {@code ZREVRANGE} tie order for equal scores (reverse lexicographic) is ascending ID. That
 * gives {@code score DESC, id ASC} across the whole key, including the limit boundary.
 */
public final class PopularTermRedisMember {

    static final int WIDTH = 19;

    private static final String FORMAT = "%0" + WIDTH + "d";

    private PopularTermRedisMember() {
    }

    public static String encode(long economicTermId) {
        if (economicTermId <= 0) {
            throw new IllegalArgumentException("Economic term ID must be positive.");
        }
        return String.format(FORMAT, Long.MAX_VALUE - economicTermId);
    }

    /**
     * @throws IllegalArgumentException when the member is not a 19-digit ASCII complement of a
     *         positive ID; the message never echoes the member
     */
    public static long decode(String member) {
        if (member == null || member.length() != WIDTH || !isAsciiDigits(member)) {
            throw new IllegalArgumentException("Popular term member must be " + WIDTH + " ASCII digits.");
        }
        long complement;
        try {
            complement = Long.parseLong(member);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Popular term member exceeds the encodable range.");
        }
        if (complement == Long.MAX_VALUE) {
            throw new IllegalArgumentException("Popular term member does not encode a positive ID.");
        }
        return Long.MAX_VALUE - complement;
    }

    private static boolean isAsciiDigits(String value) {
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
        }
        return true;
    }
}
