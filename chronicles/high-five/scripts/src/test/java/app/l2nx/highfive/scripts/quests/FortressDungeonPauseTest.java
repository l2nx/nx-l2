/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00511_AwlUnderFoot.Q00511_AwlUnderFoot;
import app.l2nx.highfive.scripts.quests.Q00726_LightWithinTheDarkness.Q00726_LightWithinTheDarkness;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.scripts.quests.warden.FortressWardens;
import app.l2nx.highfive.scripts.quests.warden.Investigators;
import app.l2nx.highfive.scripts.quests.warden.StubbornResistance;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Two quests lead into dungeons under a fortress. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FortressDungeonPauseTest {
    private static final int WARDEN = 35666;
    private static final int WARDEN_OF_ANOTHER_FORTRESS = 35698;

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Quests quests = new Quests();
    private DungeonStage stage;
    private ScriptPlay play;

    @RequiredArgsConstructor
    enum Dungeons {
        AWL_UNDER_FOOT("Q00511_AwlUnderFoot", "enter", "FortressWarden-07.htm", 22),
        LIGHT_WITHIN_THE_DARKNESS("Q00726_LightWithinTheDarkness", "Enter", "FortWarden-09.htm", 89);

        private final String quest;
        private final String link;
        private final String refusal;
        private final int firstTemplate;
    }

    @BeforeEach
    void setUp() {
        stage = new DungeonStage();
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest
    @EnumSource
    void enter_shouldBeRefusedToEveryParty_untilFourHoursAfterTheLastRunBegan(Dungeons dungeons) {
        load(dungeons);
        enter(dungeons, WARDEN);
        stage.pass(Duration.ofHours(4).minusMinutes(1));

        final Player tooEarly = enter(dungeons, WARDEN);
        assertThat(play.pagesOf(tooEarly)).containsExactly(dungeons.refusal);
        assertThat(stage.templatesOfTheRuns()).hasSize(1);

        stage.pass(Duration.ofMinutes(1));
        enter(dungeons, WARDEN);

        assertThat(stage.templatesOfTheRuns()).hasSize(2);
    }

    @ParameterizedTest
    @EnumSource
    void enter_shouldNotCloseTheDungeonOfAnotherFortress(Dungeons dungeons) {
        load(dungeons);
        enter(dungeons, WARDEN);

        enter(dungeons, WARDEN_OF_ANOTHER_FORTRESS);

        assertThat(stage.templatesOfTheRuns()).hasSize(2).doesNotHaveDuplicates();
    }

    /** One it does not know of would fail at the entrance. */
    @ParameterizedTest
    @EnumSource
    void pause_shouldBeKnownForEveryDungeon(Dungeons dungeons) {
        load(dungeons);

        FortressWardens.ALL.forEach(warden -> enter(dungeons, warden));

        final List<Integer> all = IntStream.range(0, 21)
                .mapToObj(number -> dungeons.firstTemplate + number)
                .toList();
        assertThat(stage.templatesOfTheRuns()).containsExactlyElementsOf(all);
    }

    private void load(Dungeons dungeons) {
        play = stage.play(scriptOf(dungeons));
    }

    private Script scriptOf(Dungeons dungeons) {
        final Parties parties = new Parties();
        final Casting casting = mock(Casting.class);
        final FortressWardens wardens = new FortressWardens(parties);
        if (dungeons == Dungeons.AWL_UNDER_FOOT) {
            return new Q00511_AwlUnderFoot(
                    new Reflections(),
                    quests,
                    new Bag(),
                    parties,
                    stage.spawns(),
                    wardens,
                    new StubbornResistance(parties, casting));
        }
        final Investigators investigators = new Investigators(
                ScriptPlay.timers(),
                stage.spawns(),
                mock(Speech.class),
                mock(NpcAi.class),
                casting,
                mock(Death.class),
                mock(Neighbours.class));
        return new Q00726_LightWithinTheDarkness(
                new Reflections(),
                quests,
                new Bag(),
                parties,
                stage.spawns(),
                mock(Scenes.class, RETURNS_DEEP_STUBS),
                wardens,
                investigators);
    }

    /** Every time a party that has never been there. */
    private Player enter(Dungeons dungeons, int wardenId) {
        final Player leader =
                stage.player("Leader of " + stage.templatesOfTheRuns().size() + " at " + wardenId);
        play.startQuest(leader, dungeons.quest, 1);
        stage.party(leader);
        play.click(leader, stage.warden(wardenId), dungeons.link);
        return leader;
    }
}
