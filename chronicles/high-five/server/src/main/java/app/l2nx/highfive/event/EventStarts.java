/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.schedule.RecurrenceSchedule;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.io.File;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;

/** The events that begin at the times of a schedule or by the word of a game master, each by the name of its script. */
@Slf4j
@Component
@SingleWriter
public class EventStarts {
    private static final Duration AFTER_ITS_TIME = Duration.ofSeconds(5);

    // TODO: static bridge for the handlers of the commands, which are no beans; delete when they are (#384).
    private static EventStarts current;

    private final Map<String, Entry> events = new LinkedHashMap<>();

    /**
     * @param folder of the script, where its schedule and its pages lie
     * @param hasItsNpcs whether the server knew the custom NPCs when the script registered
     */
    @Builder(toBuilder = true)
    private record Entry(StartableEvent event, String folder, boolean hasItsNpcs) {}

    public EventStarts() {
        current = this;
    }

    public static EventStarts current() {
        WorldPartition.assertOwner();
        return current;
    }

    /**
     * Takes the event in under the name of its script. Once the scripts are loaded, its schedule is read from the {@code config.xml} beside
     * the pages.
     *
     * @return {@code false} when the server runs without the custom NPCs: the event never begins, and the script registers nothing else
     */
    public boolean define(ScriptRegistration on, StartableEvent event) {
        WorldPartition.assertOwner();
        final boolean hasItsNpcs = GameSettings.DATAPACK.get().custom().npcs();
        final String name = on.script().name();
        final String folder = "data/scripts/"
                + ScriptEngine.getInstance().getScriptFolder(on.script().getClass()) + "/";
        events.put(
                name,
                Entry.builder()
                        .event(event)
                        .folder(folder)
                        .hasItsNpcs(hasItsNpcs)
                        .build());
        final IXmlReader schedules = new Schedules(folder + "config.xml", schedule -> planNext(name, schedule));
        on.whenLoaded(schedules::load);
        return hasItsNpcs;
    }

    public List<String> names() {
        WorldPartition.assertOwner();
        return List.copyOf(events.keySet());
    }

    /** @return why it does not begin, {@code null} when it has begun */
    public String begin(String name) {
        WorldPartition.assertOwner();
        final Entry entry = events.get(name);
        if (entry == null) {
            return "There is no event " + name + ".";
        }
        if (entry.event().isRunning()) {
            return "Event " + name + " is already started!";
        }
        if (!entry.hasItsNpcs()) {
            return "Event " + name + " can't be started because custom NPCs are disabled!";
        }
        entry.event().begin();
        return null;
    }

    /** @return {@code false} when it does not run */
    public boolean cancel(String name) {
        WorldPartition.assertOwner();
        final Entry entry = events.get(name);
        if ((entry == null) || !entry.event().isRunning()) {
            return false;
        }
        entry.event().cancel();
        return true;
    }

    /** Hands the order on and opens the page the event answers with; an unknown name does nothing. */
    public void obey(String name, Player gameMaster, String order) {
        WorldPartition.assertOwner();
        final Entry entry = events.get(name);
        final String page = entry == null ? null : entry.event().obey(gameMaster, order);
        if (page != null) {
            final HtmlDialog dialog = new HtmlDialog();
            dialog.setFile(gameMaster, entry.folder() + page);
            gameMaster.showHtml(dialog);
        }
    }

    // A timer of the loop: a TimerScope takes no wait of more than a day.
    private void planNext(String name, RecurrenceSchedule schedule) {
        schedule.next()
                .ifPresentOrElse(
                        start -> {
                            final Duration wait = Duration.between(
                                            Instant.ofEpochMilli(ClockBridge.wallMillis()), start)
                                    .plus(AFTER_ITS_TIME);
                            WorldPartition.loop()
                                    .schedule(
                                            () -> beginOnTime(name, schedule), wait.toMillis(), TimeUnit.MILLISECONDS);
                            log.info("Event {} scheduled at {}", name, start);
                        },
                        () -> log.warn("Event {} has no further start in its schedule.", name));
    }

    private void beginOnTime(String name, RecurrenceSchedule schedule) {
        // First, so that one that fails comes again.
        planNext(name, schedule);
        final String refusal = begin(name);
        if (refusal != null) {
            log.info("The event {} does not begin at its time: {}", name, refusal);
        }
    }

    @RequiredArgsConstructor
    private static final class Schedules implements IXmlReader {
        private final String file;
        private final Consumer<RecurrenceSchedule> found;

        @Override
        public void load() {
            parseDatapackFile(file);
        }

        @Override
        public void parseDocument(Document document, File file) {
            forEach(
                    document,
                    "event",
                    event -> forEach(
                            event,
                            "schedule",
                            schedule -> found.accept(
                                    new RecurrenceSchedule(parseString(schedule.getAttributes(), "rrule")))));
        }
    }
}
