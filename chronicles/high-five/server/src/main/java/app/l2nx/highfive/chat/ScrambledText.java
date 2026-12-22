/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.chat;

import app.l2nx.highfive.clock.ClockBridge;
import java.util.random.RandomGenerator;

/**
 * @author Mobius
 */
final class ScrambledText {
    private ScrambledText() {}

    static String of(String text) {
        final RandomGenerator random = ClockBridge.random();
        final StringBuilder textOut = new StringBuilder();
        for (char c : text.toCharArray()) {
            if ((c > 96) && (c < 123)) {
                textOut.append(Character.toString((char) random.nextInt(96, 124)));
            } else if ((c > 64) && (c < 91)) {
                textOut.append(Character.toString((char) random.nextInt(64, 92)));
            } else if ((c == 32) || (c == 44) || (c == 46)) {
                textOut.append(c);
            } else {
                textOut.append(Character.toString((char) random.nextInt(47, 65)));
            }
        }

        return textOut.toString();
    }
}
