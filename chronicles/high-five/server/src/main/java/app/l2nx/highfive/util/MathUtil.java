/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.util;

/**
 * @author Mobius
 */
public class MathUtil {
    /**
     * Scales a long value from one range to another.
     * @param value the value to scale
     * @param sourceMin the minimum of the source range
     * @param sourceMax the maximum of the source range
     * @param targetMin the minimum of the target range
     * @param targetMax the maximum of the target range
     * @return the scaled value within the target range
     */
    public static long scaleToRange(long value, long sourceMin, long sourceMax, long targetMin, long targetMax) {
        final long clampedValue = Math.clamp(value, sourceMin, sourceMax);
        return (((clampedValue - sourceMin) * (targetMax - targetMin)) / (sourceMax - sourceMin)) + targetMin;
    }

    /**
     * Scales a double value from one range to another.
     * @param value the value to scale
     * @param sourceMin the minimum of the source range
     * @param sourceMax the maximum of the source range
     * @param targetMin the minimum of the target range
     * @param targetMax the maximum of the target range
     * @return the scaled value within the target range
     */
    public static double scaleToRange(
            double value, double sourceMin, double sourceMax, double targetMin, double targetMax) {
        final double clampedValue = Math.clamp(value, sourceMin, sourceMax);
        return (((clampedValue - sourceMin) * (targetMax - targetMin)) / (sourceMax - sourceMin)) + targetMin;
    }

    /**
     * Returns the index of the minimum value in an array of integers.
     * @param array the array of integers to search
     * @return the index of the minimum value
     */
    public static int getIndexOfMinValue(int... array) {
        int minIndex = 0;
        for (int i = 1; i < array.length; i++) {
            if (array[i] < array[minIndex]) {
                minIndex = i;
            }
        }

        return minIndex;
    }

    /**
     * Returns the index of the maximum value in an array of integers.
     * @param array the array of integers to search
     * @return the index of the maximum value
     */
    public static int getIndexOfMaxValue(int... array) {
        int maxIndex = 0;
        for (int i = 1; i < array.length; i++) {
            if (array[i] > array[maxIndex]) {
                maxIndex = i;
            }
        }

        return maxIndex;
    }

    /**
     * Finds the minimum value in an array of longs.
     * @param values the array of longs
     * @return the minimum value in the array
     */
    public static long min(long... values) {
        long minValue = values[0];
        for (long value : values) {
            if (value < minValue) {
                minValue = value;
            }
        }

        return minValue;
    }

    /**
     * Computes {@code base} raised to the power of an integer {@code exp} using exponentiation by squaring.<br>
     * Performs O(log n) multiplications and avoids the {@link Math#pow(double, double)} transcendental slow path,<br>
     * which is required for arbitrary fractional exponents but unnecessary when the exponent is known to be integral.
     * @param base the base value
     * @param exp the integer exponent (may be negative)
     * @return {@code base} raised to {@code exp}
     */
    public static double pow(double base, int exp) {
        if (exp == 0) {
            return 1.0;
        }

        if (exp < 0) {
            return 1.0 / pow(base, -exp);
        }

        double result = 1.0;
        while (exp != 0) {
            if ((exp & 1) != 0) {
                result *= base;
            }
            base *= base;
            exp >>= 1;
        }
        return result;
    }
}
