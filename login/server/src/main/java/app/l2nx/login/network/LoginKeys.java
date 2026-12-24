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
package app.l2nx.login.network;

import app.l2nx.login.session.model.ScrambledKeyPair;
import java.util.Arrays;
import java.util.Objects;
import java.util.random.RandomGenerator;
import lombok.Builder;

@Builder(toBuilder = true)
public record LoginKeys(ScrambledKeyPair rsa, byte[] blowfishKey) {
    private static final int BLOWFISH_KEY_SIZE = 16;

    public LoginKeys {
        blowfishKey = Objects.requireNonNull(blowfishKey, "blowfishKey").clone();
    }

    /**
     * The client reads the {@code Init} key as a zero-terminated string; a zero byte would shorten it, fail the
     * checksum of every frame it sends and hang the login.
     */
    public static byte[] newBlowfishKey(RandomGenerator random) {
        final byte[] key = new byte[BLOWFISH_KEY_SIZE];
        for (int i = 0; i < key.length; i++) {
            key[i] = (byte) random.nextInt(1, 256);
        }
        return key;
    }

    @Override
    public byte[] blowfishKey() {
        return blowfishKey.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof LoginKeys that)
                && Objects.equals(rsa, that.rsa)
                && Arrays.equals(blowfishKey, that.blowfishKey);
    }

    @Override
    public int hashCode() {
        return (31 * Objects.hashCode(rsa)) + Arrays.hashCode(blowfishKey);
    }

    /** Never prints the keys. */
    @Override
    public String toString() {
        return "LoginKeys";
    }
}
