/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.DatapackSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.AnnotatedElementContext;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.io.TempDirFactory;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** The clock of the loop begins on a Monday at 12:00. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
class EventStartsTest {
    private static final Duration TO_20_O_CLOCK = Duration.ofHours(8);
    private static final Duration FIVE_SECONDS = Duration.ofSeconds(5);
    private static final Duration DAY = Duration.ofDays(1);

    @RegisterExtension
    private final WorldLoopExtension loop = WorldLoopExtension.perTest();

    @TempDir(factory = InTheBuildFolder.class)
    private Path folder;

    private final ChangedSetting<DatapackSettings> customNpcs =
            ChangedSetting.of(GameSettings.DATAPACK, "custom.npcs=true");
    private final EventStarts starts = new EventStarts();
    private final Party party = new Party();
    private ScriptPlay play;

    /** On the same drive as the datapack, from which the path of a script is counted. */
    private static final class InTheBuildFolder implements TempDirFactory {
        @Override
        public Path createTempDirectory(AnnotatedElementContext element, ExtensionContext context) throws IOException {
            return Files.createTempDirectory(
                    Files.createDirectories(Path.of("../server/build/tmp")).toRealPath(), "events");
        }
    }

    private final class Party implements Script, StartableEvent {
        private boolean registeredMore;
        private int begun;
        private int cancelled;
        private boolean running;
        private boolean fails;
        private String order;

        @Override
        public void register(ScriptRegistration on) {
            registeredMore = starts.define(on, this);
        }

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public void begin() {
            begun++;
            if (fails) {
                throw new IllegalStateException("on purpose");
            }
        }

        @Override
        public void cancel() {
            cancelled++;
        }

        @Override
        public String obey(Player gameMaster, String order) {
            this.order = order;
            return order.equals("menu") ? "menu.htm" : null;
        }
    }

    @BeforeEach
    void writeNoSchedule() throws IOException {
        writeSchedules();
    }

    @AfterEach
    void close() {
        play.close();
        customNpcs.close();
    }

    private void writeSchedules(String... rules) throws IOException {
        final StringBuilder schedules = new StringBuilder();
        for (String rule : rules) {
            schedules.append("<schedule rrule=\"").append(rule).append("\" />");
        }
        Files.writeString(folder.resolve("config.xml"), """
                <event name="Party" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">%s</event>
                """.formatted(
                        Path.of("data/xsd/event.xsd").toUri(), schedules));
    }

    private void start() {
        final ScriptEngine engine = mock(ScriptEngine.class);
        when(engine.getScriptFolder(Party.class))
                .thenReturn(Path.of("data/scripts")
                        .toAbsolutePath()
                        .relativize(folder)
                        .toString()
                        .replace('\\', '/'));
        try (MockedStatic<ScriptEngine> engines = mockStatic(ScriptEngine.class)) {
            engines.when(ScriptEngine::getInstance).thenReturn(engine);
            play = new ScriptPlay(party);
            play.start();
        }
    }

    private String begin() {
        return WorldLoopExtension.callInPass(() -> starts.begin("Party"));
    }

    private void passMoreThanADay() {
        WorldLoopExtension.passAfter(DAY);
    }

    @Test
    void schedule_shouldBeginTheEventFiveSecondsAfterEachOfItsTimes() throws IOException {
        writeSchedules("FREQ=DAILY;BYHOUR=20;BYMINUTE=0");
        start();

        WorldLoopExtension.passAfter(TO_20_O_CLOCK.plus(FIVE_SECONDS).minusMillis(1));
        assertThat(party.begun).isZero();
        WorldLoopExtension.passAfter(Duration.ofMillis(1));
        assertThat(party.begun).isOne();
        WorldLoopExtension.passAfter(DAY);
        assertThat(party.begun).isEqualTo(2);
    }

    @Test
    void schedule_shouldWaitForMoreThanADay() throws IOException {
        writeSchedules("FREQ=WEEKLY;BYDAY=SA;BYHOUR=12;BYMINUTE=0");
        start();

        WorldLoopExtension.passAfter(DAY.multipliedBy(5));
        assertThat(party.begun).isZero();
        WorldLoopExtension.passAfter(FIVE_SECONDS);
        assertThat(party.begun).isOne();
    }

    @Test
    void schedules_shouldAllBegin_whenThereAreSeveral() throws IOException {
        writeSchedules("FREQ=DAILY;BYHOUR=13;BYMINUTE=0", "FREQ=DAILY;BYHOUR=14;BYMINUTE=0");
        start();

        WorldLoopExtension.passAfter(Duration.ofHours(1).plus(FIVE_SECONDS));
        assertThat(party.begun).isOne();
        WorldLoopExtension.passAfter(Duration.ofHours(1));
        assertThat(party.begun).isEqualTo(2);
    }

    @Test
    void schedule_shouldComeAgain_afterAStartThatFails() throws IOException {
        writeSchedules("FREQ=DAILY;BYHOUR=20;BYMINUTE=0");
        party.fails = true;
        start();

        WorldLoopExtension.passAfter(TO_20_O_CLOCK.plus(FIVE_SECONDS));
        party.fails = false;
        passMoreThanADay();

        assertThat(party.begun).isEqualTo(2);
    }

    @Test
    void schedule_shouldComeAgain_afterAStartThatIsRefused() throws IOException {
        writeSchedules("FREQ=DAILY;BYHOUR=20;BYMINUTE=0");
        party.running = true;
        start();

        WorldLoopExtension.passAfter(TO_20_O_CLOCK.plus(FIVE_SECONDS));
        assertThat(party.begun).isZero();
        party.running = false;
        passMoreThanADay();

        assertThat(party.begun).isOne();
    }

    @Test
    void begin_shouldBeginTheEventOnce() {
        start();

        assertThat(begin()).isNull();
        party.running = true;
        assertThat(begin()).isEqualTo("Event Party is already started!");

        assertThat(party.begun).isOne();
        assertThat(party.registeredMore).isTrue();
    }

    @Test
    void withoutCustomNpcs_shouldNeverBegin() throws IOException {
        customNpcs.to("custom.npcs=false");
        writeSchedules("FREQ=DAILY;BYHOUR=20;BYMINUTE=0");
        start();

        assertThat(party.registeredMore).isFalse();
        assertThat(begin()).isEqualTo("Event Party can't be started because custom NPCs are disabled!");
        WorldLoopExtension.passAfter(TO_20_O_CLOCK.plus(FIVE_SECONDS));
        assertThat(party.begun).isZero();
    }

    @Test
    void cancel_shouldEndOnlyWhatRuns() {
        start();

        assertThat(WorldLoopExtension.callInPass(() -> starts.cancel("Party"))).isFalse();
        party.running = true;
        assertThat(WorldLoopExtension.callInPass(() -> starts.cancel("Party"))).isTrue();

        assertThat(party.cancelled).isOne();
    }

    @Test
    void obey_shouldHandTheOrderOn_andOpenThePageOfTheAnswer() {
        start();
        final Player gameMaster = play.player();

        WorldLoopExtension.runInPass(() -> starts.obey("Party", gameMaster, "wait"));
        assertThat(party.order).isEqualTo("wait");
        assertThat(play.pagesOf(gameMaster)).isEmpty();
        WorldLoopExtension.runInPass(() -> starts.obey("Party", gameMaster, "menu"));

        assertThat(play.pagesOf(gameMaster)).containsExactly("menu.htm");
    }

    @Test
    void unknownName_shouldDoNothing() {
        start();
        final Player gameMaster = play.player();

        WorldLoopExtension.runInPass(() -> {
            assertThat(starts.names()).containsExactly("Party");
            assertThat(starts.begin("Ball")).isEqualTo("There is no event Ball.");
            assertThat(starts.cancel("Ball")).isFalse();
            starts.obey("Ball", gameMaster, "menu");
        });

        assertThat(party.begun + party.cancelled).isZero();
        assertThat(play.pagesOf(gameMaster)).isEmpty();
    }
}
