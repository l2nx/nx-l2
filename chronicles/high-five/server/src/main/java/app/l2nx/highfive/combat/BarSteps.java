/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
