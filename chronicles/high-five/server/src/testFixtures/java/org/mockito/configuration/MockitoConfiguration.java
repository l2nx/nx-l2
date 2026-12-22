/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package org.mockito.configuration;

import app.l2nx.highfive.mechanics.stats.Stats;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import org.mockito.stubbing.Answer;

/**
 * Mockito finds this class by its name. A mocked creature has stats like a real one: {@code Creature.getStats()} is
 * never {@code null}, and hundreds of tests mock a creature without knowing whether the code reaches them.
 *
 * <p>Only components no living creature is without belong here; a test sets everything optional itself.
 */
public class MockitoConfiguration extends DefaultMockitoConfiguration {
    private static final Map<Object, Stats> STATS = Collections.synchronizedMap(new WeakHashMap<>());

    @Override
    public Answer<Object> getDefaultAnswer() {
        final Answer<Object> others = super.getDefaultAnswer();
        return invocation -> invocation.getMethod().getReturnType() == Stats.class
                ? STATS.computeIfAbsent(invocation.getMock(), _ -> new Stats())
                : others.answer(invocation);
    }
}
