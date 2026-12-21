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
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;

/**
 * The live script set. A load constructs scripts staged (listeners and quest timers only recorded; spawning or
 * scheduling fails the load) and swaps them in once all constructed; a failed load leaves the live set as it was.
 */
@Slf4j
@SingleWriter
public class ScriptManager {

    private static final String SCHEDULE_REFUSED = "scripts are staged: a script schedules in onActivate";

    private final Map<String, Quest> quests = new LinkedHashMap<>();
    private final Map<String, Quest> scripts = new LinkedHashMap<>();
    private Staged staged;

    protected ScriptManager() {}

    @FunctionalInterface
    public interface Construction {
        void run() throws Exception;
    }

    public Map<String, Quest> getScripts() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableMap(new LinkedHashMap<>(scripts));
    }

    /** Walks the registered scripts; one unregistered by an earlier script's code meanwhile is skipped. */
    public void forEachScript(Consumer<Quest> action) {
        WorldPartition.assertOwner();
        forEachRegistered(scripts, action);
    }

    public void reload(String questFolder) {
        WorldPartition.assertOwner();
        final Quest q = getScript(questFolder);
        if (q != null) {
            q.reload();
        }
    }

    public void reload(int questId) {
        WorldPartition.assertOwner();
        final Quest q = getQuest(questId);
        if (q != null) {
            q.reload();
        }
    }

    public void reloadAllScripts() {
        WorldPartition.assertOwner();
        log.info("Loading all server scripts.");
        final Staged loaded = stage(() -> ScriptEngine.getInstance().executeScriptList());
        unloadAllScripts();
        activate(loaded);
        report();
    }

    /** Each script the construction creates replaces its live namesake; the other live scripts stay. */
    public void load(Construction construction) {
        WorldPartition.assertOwner();
        final Staged loaded = stage(construction);
        loaded.quests().keySet().forEach(name -> unloadReplaced(quests, name));
        loaded.scripts().keySet().forEach(name -> unloadReplaced(scripts, name));
        activate(loaded);
    }

    /**
     * Fails a side effect that a staged construction must not have, since a failed load could not take it back. The
     * load fails even when script code swallows the exception.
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

    private Staged stage(Construction construction) {
        checkNotStaging("A script load");
        final Staged loading =
                new Staged(new LinkedHashMap<>(), new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>());
        final Loop loop = WorldPartition.loop();
        staged = loading;
        loop.refuseTimers(SCHEDULE_REFUSED);
        Exception failure = null;
        final int refusedTimers;
        try {
            construction.run();
        } catch (Exception e) {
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
                    "Script load failed, the live scripts stay: " + ExceptionUtils.getRootCauseMessage(failure),
                    failure);
        }

        return loading;
    }

    private void unloadReplaced(Map<String, Quest> registry, String name) {
        final Quest replaced = registry.get(name);
        if (replaced != null) {
            replaced.unload();
            log.info("Replaced script {} with a new version.", name);
        }
    }

    /**
     * Every script registers before any activates, so a spawn on activation meets the listeners of the whole set. A
     * script whose activation fails is unloaded, the others stay live, and the failures are reported together.
     */
    private void activate(Staged loaded) {
        quests.putAll(loaded.quests());
        scripts.putAll(loaded.scripts());
        loaded.order().forEach(Quest::register);
        final Map<String, RuntimeException> failures = new LinkedHashMap<>();
        for (Quest quest : loaded.order()) {
            try {
                quest.activate();
            } catch (RuntimeException e) {
                quest.unload();
                failures.put(quest.getName(), e);
            }
        }

        if (!failures.isEmpty()) {
            final IllegalStateException failure = new IllegalStateException(
                    "Scripts failed to activate and were unloaded: " + String.join(", ", failures.keySet()));
            failures.forEach((name, e) -> failure.addSuppressed(new IllegalStateException(name, e)));
            throw failure;
        }
    }

    public void unloadAllScripts() {
        WorldPartition.assertOwner();
        log.info("Unloading all server scripts.");
        forEachRegistered(quests, quest -> quest.unload(false));
        quests.clear();
        forEachRegistered(scripts, script -> script.unload(false));
        scripts.clear();
    }

    private static void forEachRegistered(Map<String, Quest> registry, Consumer<Quest> action) {
        try (Snapshot<String> names = ScratchBuffers.snapshot(registry.keySet())) {
            for (String name : names) {
                final Quest quest = registry.get(name);
                if (quest != null) {
                    action.accept(quest);
                }
            }
        }
    }

    public void report() {
        WorldPartition.assertOwner();
        log.info("Loaded {} quests.", quests.size());
        log.info("Loaded {} scripts.", scripts.size());
    }

    public void save() {
        WorldPartition.assertOwner();
        forEachRegistered(quests, Quest::onSave);
        forEachRegistered(scripts, Quest::onSave);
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

    public boolean removeScript(Quest script) {
        WorldPartition.assertOwner();
        // By instance: a replaced quest unloads after its replacement took its name.
        return quests.remove(script.getName(), script) || scripts.remove(script.getName(), script);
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
