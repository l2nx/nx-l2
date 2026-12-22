/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;

/** The instances a character may not enter again yet. */
public final class ReentryLocks {
    public static final ComponentKey<ReentryLocks> KEY = ComponentKey.of(ReentryLocks.class);

    /** The end of each lock in wall-clock milliseconds, by instance template. An ended one stays until it is removed. */
    @Getter
    private final Map<Integer, Long> untilByTemplate = new HashMap<>();
}
