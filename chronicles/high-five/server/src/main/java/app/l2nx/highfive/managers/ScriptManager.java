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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.DevelopmentConfig;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;

/**
 * The script set. The start constructs the scripts staged (listeners and quest timers only recorded; spawning or
 * scheduling fails the load) and registers them once all constructed.
 */
@Slf4j
@SingleWriter
public class ScriptManager {

    private static final String SCHEDULE_REFUSED = "scripts are staged: a script schedules in onActivate";

    private final Map<String, Quest> quests = new LinkedHashMap<>();
    private final Map<String, Quest> scripts = new LinkedHashMap<>();
    private Staged staged;

    protected ScriptManager() {}

    public Map<String, Quest> getScripts() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableMap(new LinkedHashMap<>(scripts));
    }

    public void forEachScript(Consumer<Quest> action) {
        WorldPartition.assertOwner();
        scripts.values().forEach(action);
    }

    /**
     * @param newScripts registers the scripts that do not build on {@link Quest}: after the old ones are constructed and
     *     before one of them activates. It gets the names the old ones took, each with its class
     */
    public void loadAllScripts(Consumer<Map<String, String>> newScripts) {
        WorldPartition.assertOwner();
        log.info("Loading all server scripts.");
        final Staged loaded = stage();
        newScripts.accept(loaded.classesByName());
        activate(loaded);
        report();
    }

    /**
     * Fails a side effect that a staged construction must not have: a spawn would miss the listeners of the scripts
     * constructed later. The load fails even when script code swallows the exception.
     */
    public void checkNotStaging(String effect) {
        WorldPartition.assertOwner();
        if (staged != null) {
            final IllegalStateException refused =
                    new IllegalStateException(effect + " while scripts are staged: it belongs in onActivate");
            staged.refused().add(refused);
            throw refused;
        }
    }

    private Staged stage() {
        final Staged loading =
                new Staged(new LinkedHashMap<>(), new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>());
        final Loop loop = WorldPartition.loop();
        staged = loading;
        loop.refuseTimers(SCHEDULE_REFUSED);
        RuntimeException failure = null;
        final int refusedTimers;
        try {
            ScriptEngine.getInstance().executeScriptList();
        } catch (RuntimeException e) {
            failure = e;
        } finally {
            refusedTimers = loop.acceptTimers();
            staged = null;
        }

        if ((failure == null) && !loading.refused().isEmpty()) {
            failure = loading.refused().getFirst();
        }
        if ((failure == null) && (refusedTimers > 0)) {
            failure = new IllegalStateException(refusedTimers + " tasks scheduled while " + SCHEDULE_REFUSED);
        }
        if (failure != null) {
            throw new IllegalStateException(
                    "Script load failed: " + ExceptionUtils.getRootCauseMessage(failure), failure);
        }

        return loading;
    }

    /**
     * Every script registers before any activates, so a spawn on activation meets the listeners of the whole set. A
     * failed activation stops the start only after every script ran, so one error names all that failed.
     */
    private void activate(Staged loaded) {
        quests.putAll(loaded.quests());
        scripts.putAll(loaded.scripts());
        loaded.order().forEach(Quest::register);
        final Map<String, RuntimeException> failures = new LinkedHashMap<>();
        for (Quest quest : loaded.order()) {
            try {
                quest.onActivate();
            } catch (RuntimeException e) {
                failures.put(quest.getName(), e);
            }
        }

        if (!failures.isEmpty()) {
            final IllegalStateException failure =
                    new IllegalStateException("Scripts failed to activate: " + String.join(", ", failures.keySet()));
            failures.forEach((name, e) -> failure.addSuppressed(new IllegalStateException(name, e)));
            throw failure;
        }
    }

    public void report() {
        WorldPartition.assertOwner();
        log.info("Loaded {} quests.", quests.size());
        log.info("Loaded {} scripts.", scripts.size());
    }

    /** Looks in the quests first, then the scripts; {@code null} when in neither. */
    public Quest getScript(String name) {
        WorldPartition.assertOwner();
        final Quest quest = quests.get(name);
        return (quest != null) ? quest : scripts.get(name);
    }

    public Quest getQuest(int questId) {
        WorldPartition.assertOwner();
        for (Quest q : quests.values()) {
            if (q.getId() == questId) {
                return q;
            }
        }

        return null;
    }

    /** What stands for the quest of a new script wherever the old code asks for a {@link Quest}. */
    public void addNewQuest(Quest quest) {
        WorldPartition.assertOwner();
        quests.put(quest.getName(), quest);
    }

    public void addQuest(Quest quest) {
        WorldPartition.assertOwner();
        if (quest == null) {
            throw new IllegalArgumentException("Quest argument cannot be null");
        }

        loading().add(loading().quests(), quest.getName(), quest);
        if (DevelopmentConfig.SHOW_QUEST_LOAD_IN_LOGS) {
            final String questName = quest.getName().contains("_")
                    ? quest.getName().substring(quest.getName().indexOf('_') + 1)
                    : quest.getName();
            log.info("Loaded quest {}.", separateWords(questName));
        }
    }

    public void addScript(Quest script) {
        WorldPartition.assertOwner();
        loading().add(loading().scripts(), script.getClass().getSimpleName(), script);
        if (DevelopmentConfig.SHOW_SCRIPT_LOAD_IN_LOGS) {
            log.info("Loaded script {}.", separateWords(script.getClass().getSimpleName()));
        }
    }

    private Staged loading() {
        if (staged == null) {
            throw new IllegalStateException("A script is constructed only by a script load");
        }
        return staged;
    }

    /** The scripts of one load in construction order, plus what it refused; a later namesake replaces an earlier one. */
    private record Staged(
            Map<String, Quest> quests,
            Map<String, Quest> scripts,
            List<Quest> order,
            List<IllegalStateException> refused) {
        void add(Map<String, Quest> registry, String name, Quest quest) {
            final Quest earlier = registry.put(name, quest);
            if (earlier != null) {
                order.remove(earlier);
            }
            order.add(quest);
        }

        Map<String, String> classesByName() {
            final Map<String, String> classes = new HashMap<>();
            order.forEach(quest -> classes.put(quest.getName(), quest.getClass().getName()));
            return classes;
        }
    }

    private static String separateWords(String text) {
        final StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            final char current = text.charAt(i);
            if (Character.isUpperCase(current) && (i > 0) && Character.isLowerCase(text.charAt(i - 1))) {
                result.append(' ');
            }

            result.append(current);
        }

        return result.toString();
    }

    public static ScriptManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ScriptManager INSTANCE = new ScriptManager();
    }
}
