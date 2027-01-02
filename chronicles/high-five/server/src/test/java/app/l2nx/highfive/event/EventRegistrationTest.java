/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.AnnouncementsTable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.EventDropManager;
import app.l2nx.highfive.mechanics.announce.EventAnnouncement;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldFact;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EventRegistrationTest {
    private static final int NPC = 32_599;

    @Nested
    @ExtendWith(WorldLoopExtension.class)
    class Handlers {
        private final WorldEvent period = mock(WorldEvent.class);

        @Test
        void handlers_shouldRunOnlyWhileTheEventDoes() {
            try (ScriptPlay play = new ScriptPlay(new Selling())) {
                final Player player = play.player();

                play.click(player, NPC, "buy");
                play.kill(player, NPC);
                assertThat(play.pagesOf(player)).isEmpty();
                when(period.isEventPeriod()).thenReturn(true);
                play.click(player, NPC, "buy");
                play.kill(player, NPC);

                assertThat(play.pagesOf(player)).containsExactly("sold.htm", "sold.htm");
            }
        }

        private final class Selling implements Script {
            @Override
            public void register(ScriptRegistration on) {
                new EventRegistration(on, period)
                        .npc(NPC)
                        .link("buy", click -> click.open("sold.htm"))
                        .kill(kill -> kill.player().showHtml(new HtmlDialog("sold.htm")));
            }
        }
    }

    /** The configuration is that of an event of the datapack: its one day is the 27th of February 2008. */
    @Nested
    class TheRun {
        private static final Duration UNTIL_THE_DAY = Duration.ofHours(12);
        private static final Duration A_DAY = Duration.ofDays(1);
        private static final Duration AN_HOUR = Duration.ofHours(1);
        /** As many as the file names. */
        private static final int NPCS = 17;

        @RegisterExtension
        static final WorldLoopExtension WORLD =
                WorldLoopExtension.perTest(Instant.parse("2008-02-26T12:00:00Z"), ZoneOffset.UTC);

        private final EventDropManager drops = mock(EventDropManager.class);
        private MockedStatic<EventDropManager> dropManager;
        private MockedStatic<AnnouncementsTable> announcements;
        private MockedConstruction<EventAnnouncement> announcement;
        /** Each of them stands for all: the test has no world to put the NPCs in. */
        private final Npc npc = mock(Npc.class);

        private MockedConstruction<Spawn> spawns;

        private final Queue<WorldFact> facts = new ArrayDeque<>();
        private MockedStatic<DomainEvents> published;

        @BeforeEach
        void withoutTheServer() {
            dropManager = mockStatic(EventDropManager.class);
            dropManager.when(EventDropManager::getInstance).thenReturn(drops);
            announcements = mockStatic(AnnouncementsTable.class);
            final AnnouncementsTable table = mock(AnnouncementsTable.class);
            announcements.when(AnnouncementsTable::getInstance).thenReturn(table);
            announcement = mockConstruction(EventAnnouncement.class);
            spawns = mockConstruction(
                    Spawn.class, (spawn, _) -> when(spawn.doSpawn(false)).thenReturn(npc));
            published = mockStatic(DomainEvents.class);
            published.when(() -> DomainEvents.publish(any())).thenAnswer(call -> {
                verify(drops).addDrops(any(), any());
                return facts.add(call.getArgument(0));
            });
        }

        @AfterEach
        void tearDown() {
            published.close();
            spawns.close();
            announcement.close();
            announcements.close();
            dropManager.close();
        }

        @Test
        void begun_shouldBeToldWhenTheEventBegins_whenTheServerStartsBefore() {
            final Counting script = new Counting();
            try (ScriptPlay play = new ScriptPlay(script)) {
                start(play);
                pass(play, UNTIL_THE_DAY.minusSeconds(1));
                assertThat(script.told).isEmpty();

                pass(play, Duration.ofSeconds(1));

                assertThat(script.told).containsExactly("begun");
            }
        }

        @Test
        void begun_shouldBeTold_whenTheServerStartsWithinThePeriod() {
            final Counting script = new Counting();
            try (ScriptPlay play = new ScriptPlay(script)) {
                pass(play, UNTIL_THE_DAY.plusHours(5));

                start(play);

                assertThat(script.told).containsExactly("begun");
            }
        }

        @Test
        void npcs_shouldComeForTheRestOfThePeriod() {
            try (ScriptPlay play = new ScriptPlay(new Counting())) {
                pass(play, UNTIL_THE_DAY.plusHours(5));

                start(play);

                assertThat(spawns.constructed()).hasSize(NPCS);
                verify(npc, times(NPCS)).scheduleDespawn(Duration.ofHours(19).toMillis());
            }
        }

        @Test
        void begun_shouldNotBeTold_whenTheEventIsOver() {
            final Counting script = new Counting();
            try (ScriptPlay play = new ScriptPlay(script)) {
                pass(play, UNTIL_THE_DAY.plus(A_DAY).plusSeconds(1));

                start(play);
                pass(play, AN_HOUR);

                assertThat(script.told).isEmpty();
            }
        }

        @Test
        void begun_shouldNotBeTold_ofAnotherEvent() {
            final Counting script = new Counting();
            try (ScriptPlay play = new ScriptPlay(script)) {
                play.happens(new WorldEvent.Begun(mock(WorldEvent.class)));

                assertThat(script.told).isEmpty();
            }
        }

        @Test
        void life_shouldBeThatOfTheEvent() {
            final Counting script = new Counting();
            try (ScriptPlay play = new ScriptPlay(script)) {
                start(play);
                script.countHours("before");
                pass(play, AN_HOUR.multipliedBy(2));
                assertThat(script.told).isEmpty();

                pass(play, UNTIL_THE_DAY.minusHours(2));
                script.countHours("within");
                pass(play, AN_HOUR);
                assertThat(script.told).containsExactly("begun", "within");

                pass(play, A_DAY.minusHours(1));
                script.told.clear();
                script.countHours("after");
                pass(play, AN_HOUR.multipliedBy(2));
                assertThat(script.told).isEmpty();
            }
        }

        private void start(ScriptPlay play) {
            play.start();
            tellTheScript(play);
        }

        private void pass(ScriptPlay play, Duration time) {
            play.pass(time);
            tellTheScript(play);
        }

        private void tellTheScript(ScriptPlay play) {
            while (!facts.isEmpty()) {
                play.happens(facts.remove());
            }
        }

        private final class Counting implements Script {
            private final List<String> told = new ArrayList<>();
            private EventRegistration event;

            @Override
            public String name() {
                return "GiftOfVitality";
            }

            @Override
            public void register(ScriptRegistration on) {
                event = new Events(new Spawns()).define(on);
                event.begun(() -> told.add("begun"));
            }

            private void countHours(String what) {
                WorldLoopExtension.runInPass(
                        () -> ScriptPlay.timers().with(event.life()).every(AN_HOUR, () -> told.add(what)));
            }
        }
    }
}
