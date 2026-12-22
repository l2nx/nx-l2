/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/** The scope of an instanced zone: its handlers run only for what happens inside a reflection of its template. */
@Component
public class Reflections {
    /** @param fresh makes the state of one reflection, which goes with it */
    public <R> ReflectionScope<R> define(ScriptRegistration on, int templateId, Class<R> type, Supplier<R> fresh) {
        return new ReflectionScope<>(on, templateId, ScriptState.of(type, fresh));
    }
}
