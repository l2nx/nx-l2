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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.DevelopmentConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class ScriptManager {

    private final Map<String, Quest> quests = new LinkedHashMap<>();
    private final Map<String, Quest> scripts = new LinkedHashMap<>();

    protected ScriptManager() {}

    public Map<String, Quest> getScripts() {
        WorldPartition.checkOwner();
        return Collections.unmodifiableMap(new LinkedHashMap<>(scripts));
    }

    /** Walks the registered scripts; one unregistered by an earlier script's code meanwhile is skipped. */
    public void forEachScript(Consumer<Quest> action) {
        WorldPartition.checkOwner();
        forEachRegistered(scripts, action);
    }

    public void reload(String questFolder) {
        WorldPartition.checkOwner();
        final Quest q = getScript(questFolder);
        if (q != null) {
            q.reload();
        }
    }

    public void reload(int questId) {
        WorldPartition.checkOwner();
        final Quest q = getQuest(questId);
        if (q != null) {
            q.reload();
        }
    }

    public void reloadAllScripts() {
        WorldPartition.checkOwner();
        unloadAllScripts();

        log.info("Reloading all server scripts.");

        try {
            ScriptEngine.getInstance().executeScriptList();
        } catch (Exception e) {
            log.error("Failed executing script list!", e);
        }

        report();
    }

    public void unloadAllScripts() {
        WorldPartition.checkOwner();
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
        WorldPartition.checkOwner();
        log.info("Loaded {} quests.", quests.size());
        log.info("Loaded {} scripts.", scripts.size());
    }

    public void save() {
        WorldPartition.checkOwner();
        forEachRegistered(quests, Quest::onSave);
        forEachRegistered(scripts, Quest::onSave);
    }

    /** Looks in the quests first, then the scripts; {@code null} when in neither. */
    public Quest getScript(String name) {
        WorldPartition.checkOwner();
        final Quest quest = quests.get(name);
        return (quest != null) ? quest : scripts.get(name);
    }

    public Quest getQuest(int questId) {
        WorldPartition.checkOwner();
        for (Quest q : quests.values()) {
            if (q.getId() == questId) {
                return q;
            }
        }

        return null;
    }

    public void addQuest(Quest quest) {
        WorldPartition.checkOwner();
        if (quest == null) {
            throw new IllegalArgumentException("Quest argument cannot be null");
        }

        // The new quest has already read its data and started tasks, so what the old quest saves on unload is never
        // read; re-reading would repeat the new quest's timers and spawns.
        final Quest old = quests.put(quest.getName(), quest);
        if (old != null) {
            old.unload();
            log.info("Replaced quest {} ({}) with a new version!", old.getName(), old.getId());
        }

        if (DevelopmentConfig.SHOW_QUEST_LOAD_IN_LOGS) {
            final String questName = quest.getName().contains("_")
                    ? quest.getName().substring(quest.getName().indexOf('_') + 1)
                    : quest.getName();
            log.info("Loaded quest {}.", separateWords(questName));
        }
    }

    public boolean removeScript(Quest script) {
        WorldPartition.checkOwner();
        // By instance: a replaced quest unloads after its replacement took its name.
        return quests.remove(script.getName(), script) || scripts.remove(script.getName(), script);
    }

    public void addScript(Quest script) {
        WorldPartition.checkOwner();
        final Quest old = scripts.put(script.getClass().getSimpleName(), script);
        if (old != null) {
            old.unload();
            log.info("Replaced script {} with a new version!", old.getName());
        }

        if (DevelopmentConfig.SHOW_SCRIPT_LOAD_IN_LOGS) {
            log.info("Loaded script {}.", separateWords(script.getClass().getSimpleName()));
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
        WorldPartition.checkOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ScriptManager INSTANCE = new ScriptManager();
    }
}
