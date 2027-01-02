/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.script.ScriptState;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/** The scope of an instanced zone: its handlers run only for what happens inside a reflection of its template. */
@Component
public class Reflections {
    /** @param fresh makes the state of one reflection, which goes with it */
    public <R> ReflectionScope<R> of(int templateId, Class<R> type, Supplier<R> fresh) {
        return new ReflectionScope<>(templateId, ScriptState.of(type, fresh));
    }

    /** One nobody has asked for by entering: whoever opens it takes the players there, and says when it closes. */
    public InstanceWorld open(int templateId) {
        return ReflectionEntry.open(templateId);
    }
}
