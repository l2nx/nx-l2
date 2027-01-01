/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.DestroyedTumors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.TumorHalls;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.movement.Movements;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DestroyedTumorsTest {
    private static final int DESTROYED_TUMOR = 32_535;
    private static final int TUMOR_BEFORE_THE_HEART = 32_536;
    private static final int TEAR_OF_A_FREED_SOUL = 13_797;

    private final Items items = mock(Items.class);
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;
    private Player alone;

    @BeforeEach
    void setUp() {
        stage = new DungeonStage();
        final TumorHalls halls = new TumorHalls(
                new Parties(), stage.spawns(), mock(Drops.class), mock(Movements.class), mock(Scenes.class));
        play = stage.play(new DestroyedTumors(new Reflections(), halls, items));
        leader = stage.player("Leona");
        member = stage.player("Marcus");
        alone = stage.player("Petra");
        stage.party(leader, member);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    private int hall(int template) {
        return WorldLoopExtension.callInPass(() -> {
            final InstanceWorld run = new InstanceWorld();
            run.setInstance(InstanceManager.getInstance().createDynamicInstance(template));
            InstanceManager.getInstance().addWorld(run);
            return run.getInstanceId();
        });
    }

    private Attackable tumorIn(int hall) {
        final Attackable tumor = stage.bring(DESTROYED_TUMOR, hall);
        when(tumor.isSpawned()).thenReturn(true);
        return tumor;
    }

    private void holds(int tears) {
        when(items.has(any(), eq(TEAR_OF_A_FREED_SOUL))).thenReturn(tears > 0);
        when(items.count(any(), eq(TEAR_OF_A_FREED_SOUL))).thenReturn((long) tears);
    }

    private void assertOpens(Player player, Npc tumor, String link, String page) {
        play.click(player, tumor, link);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {DESTROYED_TUMOR, TUMOR_BEFORE_THE_HEART})
    void tumor_shouldShowItsPageAtTheFirstClick(int npcId) {
        play.firstTalk(alone, play.npc(npcId));

        assertThat(play.pagesOf(alone)).containsExactly(npcId + ".htm");
    }

    @ParameterizedTest(name = "template {0}: leader {1}, others {2}")
    @CsvSource({
        "119, 32535-1.htm, 32535-2.htm",
        "120, 32535-1.htm, 32535-2.htm",
        "121, 32535-7.htm, 32535-2.htm",
        "122, 32535-4.htm, 32535-4.htm"
    })
    void look_shouldTellTheLeaderOfAPartyOfTheWay(int template, String forTheLeader, String forTheOthers) {
        final Attackable tumor = tumorIn(hall(template));

        assertOpens(leader, tumor, "examine_tumor", forTheLeader);
        assertOpens(member, tumor, "examine_tumor", forTheOthers);
        assertOpens(alone, tumor, "examine_tumor", forTheOthers);
    }

    @ParameterizedTest(name = "template {0}, {1} destroyed: {2}")
    @CsvSource({
        "119, 1, 32535-3.htm",
        "119, 2, 32535-5a.htm",
        "120, 1, 32535-5b.htm",
        "120, 2, 32535-5b.htm",
        "121, 1, 32535-3.htm",
        "121, 2, 32535-5.htm"
    })
    void way_shouldBeOpen_whenThereIsSomewhereToGo(int template, int destroyed, String page) {
        final int hall = hall(template);
        final Attackable tumor = tumorIn(hall);
        for (int more = 1; more < destroyed; more++) {
            tumorIn(hall);
        }
        holds(1);

        assertOpens(leader, tumor, "showcheckpage", page);
    }

    @ParameterizedTest(name = "template {0}")
    @ValueSource(ints = {119, 121})
    void way_shouldBeShut_whenTheOtherTumorHasRevived_orIsDestroyedInAnotherRun(int template) {
        final int hall = hall(template);
        final Attackable tumor = tumorIn(hall);
        when(tumorIn(hall).isSpawned()).thenReturn(false);
        tumorIn(hall(template));
        holds(1);

        assertOpens(leader, tumor, "showcheckpage", "32535-3.htm");
    }

    @ParameterizedTest(name = "template {0}")
    @ValueSource(ints = {119, 120, 121})
    void way_shouldCostATear(int template) {
        final int hall = hall(template);
        tumorIn(hall);

        assertOpens(leader, tumorIn(hall), "showcheckpage", "32535-6.htm");
    }

    @Test
    void way_shouldNotBeShown_inTheDefenceOfTheHeart() {
        holds(1);

        play.click(leader, tumorIn(hall(122)), "showcheckpage");

        assertThat(play.pagesOf(leader)).isEmpty();
    }

    @ParameterizedTest(name = "{0} tears: {1}")
    @CsvSource({"0, 32535-6.htm", "2, 32535-6.htm", "3, 32535-8.htm"})
    void wayToTheHeart_shouldCostThreeTears(int tears, String page) {
        final Attackable tumor = tumorIn(hall(121));
        holds(tears);

        assertOpens(leader, tumor, "reenter", page);
    }

    @Test
    void tumorBeforeTheHeart_shouldTellTheLeaderOfAPartyOfTheWay() {
        final Attackable tumor = stage.bring(TUMOR_BEFORE_THE_HEART, hall(121));

        assertOpens(leader, tumor, "examine_tumor", "32536-1.htm");
        assertOpens(member, tumor, "examine_tumor", "32536-2.htm");
        assertOpens(alone, tumor, "examine_tumor", "32536-2.htm");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"examine_tumor", "showcheckpage", "reenter"})
    void tumor_shouldTellNothing_outsideOfTheHalls(String link) {
        holds(3);

        play.click(leader, tumorIn(0), link);

        assertThat(play.pagesOf(leader)).isEmpty();
    }
}
