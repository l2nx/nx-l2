/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.scripting.ScriptEngine;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.stereotype.Component;

/** Finds the scripts by their type and creates them with their services; they are no beans, nobody may ask for one. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScriptLoader {
    private final AutowireCapableBeanFactory services;
    private final Scripts scripts;

    /** Fails with every mistake of every script at once. */
    public void load() {
        load(ScriptEngine.getInstance().scripts());
    }

    /** Every script reacts before one of them starts: what a script spawns now meets the listeners of all of them. */
    public void start() {
        final List<String> conflicts = scripts.react();
        if (!conflicts.isEmpty()) {
            throw new IllegalStateException("Scripts contradict each other:\n" + String.join("\n", conflicts));
        }
        scripts.start();
    }

    void load(List<String> classNames) {
        final List<String> mistakes = new ArrayList<>();
        final List<Exception> failures = new ArrayList<>();
        for (String className : classNames) {
            try {
                register(create(className), mistakes);
            } catch (Exception | LinkageError e) {
                mistakes.add(className + ": " + ExceptionUtils.getRootCauseMessage(e));
                failures.add(new IllegalStateException(className, e));
            }
        }

        if (!mistakes.isEmpty()) {
            final IllegalStateException failure =
                    new IllegalStateException("Scripts failed to load:\n" + String.join("\n", mistakes));
            failures.forEach(failure::addSuppressed);
            throw failure;
        }
        log.info("Loaded {} scripts.", classNames.size());
    }

    private Script create(String className) throws ClassNotFoundException {
        return services.createBean(Class.forName(className).asSubclass(Script.class));
    }

    private void register(Script script, List<String> mistakes) {
        scripts.register(script, ScriptEngine.getInstance().getScriptFolder(script.getClass()), mistakes);
    }
}
