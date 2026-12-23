/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.Set;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * @param classIds empty for every class
 * @param name a part of it, {@code null} for every name
 */
@Builder(toBuilder = true)
public record ListPartySeekers(
        int page,
        int minLevel,
        int maxLevel,
        Set<Integer> classIds,
        @Nullable String name) implements Command {
    public ListPartySeekers {
        classIds = Set.copyOf(classIds);
    }
}
