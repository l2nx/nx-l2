/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec.test;

import io.netty.buffer.AdaptiveByteBufAllocator;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.stream.Stream;

public final class TestAllocators {
    private TestAllocators() {}

    public static Stream<ByteBufAllocator> all() {
        return Stream.of(
                new AdaptiveByteBufAllocator(), PooledByteBufAllocator.DEFAULT, UnpooledByteBufAllocator.DEFAULT);
    }
}
