/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** @param numbers of the actions the player may use now, the others are grey */
public record ActionsListed(List<Integer> numbers) implements ViewEvent {
    public static final ActionsListed ALL =
            new ActionsListed(Stream.of(group(0, 74), group(1_000, 99), group(5_000, 16))
                    .flatMap(IntStream::boxed)
                    .toList());

    public ActionsListed {
        numbers = List.copyOf(numbers);
    }

    private static IntStream group(int first, int count) {
        return IntStream.range(first, first + count);
    }
}
