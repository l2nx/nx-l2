/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

/** Whether HP, MP or CP have changed so much that a client draws the bar differently. */
final class BarSteps {
    /** The length of the bar in the client. */
    static final double PIXELS = 352.0;

    private final double step;
    private double lower;
    private double upper;

    /** @param max of the moment the creature is made, whatever becomes of it later */
    BarSteps(double max) {
        step = max / PIXELS;
        lower = max - step;
        upper = max;
    }

    /** @return whether the bar is to be sent; then the next answer is about a change from here */
    boolean moveTo(double value, double max) {
        if ((value <= 1.0) || (max < PIXELS)) {
            return true;
        }
        if ((value > lower) && (value < upper)) {
            return false;
        }

        if (value == max) {
            lower = value - step;
            upper = value + 1;
        } else {
            lower = step * (int) (value / step);
            upper = lower + step;
        }
        return true;
    }
}
