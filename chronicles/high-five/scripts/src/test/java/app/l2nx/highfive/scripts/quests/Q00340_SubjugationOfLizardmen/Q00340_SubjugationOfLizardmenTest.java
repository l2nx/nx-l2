/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00340_SubjugationOfLizardmen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
class Q00340_SubjugationOfLizardmenTest {
    private static final String NAME = "Q00340_SubjugationOfLizardmen";
    private static final int LEVIAN = 30037;
    private static final int ADONIUS = 30375;
    private static final int WEISZ = 30385;
    private static final int CHEST = 30989;
    private static final int LANGK_WARRIOR = 20024;
    private static final int BIFRONS = 25146;
    private static final int CARGO = 4255;
    private static final int SYMBOL = 4256;
    private static final int ROSARY = 4257;
    private static final int TOTEM = 4258;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> chests = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable chest = play.npc(call.getArgument(0));
            Lives.begin(chest);
            chests.add(chest);
            return chest;
        });
        play = new ScriptPlay(new Q00340_SubjugationOfLizardmen(new Quests(), bag, spawns, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"16, 30385-01.htm, 30385-01.htm", "17, 30385-02.htm, 30385-03.htm"})
    void weisz_shouldHire_fromLevel17(int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, WEISZ);
        play.click(player, WEISZ, "30385-03.htm");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    /** Each handover twice: the second time gives nothing. */
    @Test
    void lizardmen_shouldBeSubjugated_andPaidForOnce() {
        when(player.getLevel()).thenReturn(17);
        play.click(player, WEISZ, "30385-03.htm");
        play.click(player, WEISZ, "30385-04.html");
        play.talk(player, WEISZ);
        bag.with(CARGO, 30);
        play.talk(player, WEISZ);
        clickTwice(WEISZ, "30385-07.html");
        assertHeldAt(2, Map.of());
        play.talk(player, WEISZ);
        play.talk(player, ADONIUS);
        clickTwice(ADONIUS, "30375-02.html");
        assertThat(step()).isEqualTo(3);
        play.talk(player, WEISZ);
        bag.with(SYMBOL, 1).with(ROSARY, 1);
        talkTwice(ADONIUS);
        assertHeldAt(4, Map.of());
        play.talk(player, LEVIAN);
        clickTwice(LEVIAN, "30037-02.html");
        assertThat(step()).isEqualTo(5);
        play.talk(player, LEVIAN);
        play.talk(player, ADONIUS);
        play.kill(player, BIFRONS);
        play.talk(player, chests.getFirst());
        clickTwice(CHEST, "30989-02.html");
        assertHeldAt(6, Map.of(TOTEM, 1L));
        play.talk(player, chests.getFirst());
        talkTwice(LEVIAN);
        assertHeldAt(7, Map.of());
        talkTwice(WEISZ);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 14_700L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30385-03.htm",
                        "30385-04.html",
                        "30385-05.html",
                        "30385-06.html",
                        "30385-07.html",
                        "30385-11.html",
                        "30375-01.html",
                        "30375-02.html",
                        "30385-12.html",
                        "30375-04.html",
                        "30375-05.html",
                        "30037-01.html",
                        "30037-02.html",
                        "30037-03.html",
                        "30375-06.html",
                        "30989-01.html",
                        "30989-02.html",
                        "30989-03.html",
                        "noquest.htm",
                        "30037-04.html",
                        "30037-05.html",
                        "30385-13.html",
                        "alreadycompleted.htm");
    }

    @Test
    void cargo_shouldBePaidForEachTime_andTheHuntGoOn() {
        startedAt(1);
        bag.with(CARGO, 30);

        play.click(player, WEISZ, "30385-08.html");
        clickTwice(WEISZ, "30385-09.html");
        assertHeldAt(1, Map.of(ADENA, 4_090L));
        bag.with(CARGO, 30);
        play.click(player, WEISZ, "30385-09.html");

        assertHeldAt(1, Map.of(ADENA, 8_180L));
        assertThat(play.pagesOf(player))
                .containsExactly("30385-08.html", "30385-09.html", "noquest.htm", "30385-09.html");
    }

    @Test
    void quitting_shouldPayForTheCargo_andEndTheQuestForGood() {
        startedAt(1);
        bag.with(CARGO, 30);

        play.click(player, WEISZ, "30385-10.html");
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, CARGO);
        play.click(player, WEISZ, "30385-10.html");
        play.talk(player, WEISZ);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 4_090L));
        assertThat(play.pagesOf(player)).containsExactly("30385-10.html", "alreadycompleted.htm");
    }

    @ParameterizedTest(name = "the link {0}")
    @ValueSource(strings = {"30385-07.html", "30385-09.html", "30385-10.html"})
    void weisz_shouldAskForThirtyCargoes(String link) {
        startedAt(1);
        bag.with(CARGO, 29);

        play.talk(player, WEISZ);
        play.click(player, WEISZ, link);

        assertHeldAt(1, Map.of(CARGO, 29L));
        assertThat(play.pagesOf(player)).containsExactly("30385-05.html", "noquest.htm");
    }

    @ParameterizedTest(name = "the lizardman {0}")
    @CsvSource({"20008, 0.63", "20010, 0.63", "20014, 0.68"})
    void felimLizardman_shouldGiveCargo_withItsChance_upToThirty(int lizardman, double chance) {
        startedAt(1);

        play.kill(player, lizardman);
        assertThat(bag.content()).isEqualTo(Map.of(CARGO, 1L));
        bag.with(CARGO, 28);
        play.kill(player, lizardman);
        play.kill(player, lizardman);

        assertHeldAt(1, Map.of(CARGO, 30L));
        assertThat(bag.chanceOf(CARGO)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "the lizardman {0}")
    @CsvSource({"20024, 0.2, 0.19", "20027, 0.19, 0.19", "20030, 0.19, 0.19"})
    void langkLizardman_shouldGiveTheSymbolFirst_thenTheRosary(int lizardman, double symbol, double rosary) {
        startedAt(3);

        play.kill(player, lizardman);
        assertThat(bag.content()).isEqualTo(Map.of(SYMBOL, 1L));
        play.kill(player, lizardman);
        play.kill(player, lizardman);

        assertHeldAt(3, Map.of(SYMBOL, 1L, ROSARY, 1L));
        assertThat(bag.chanceOf(SYMBOL)).isEqualTo(symbol);
        assertThat(bag.chanceOf(ROSARY)).isEqualTo(rosary);
    }

    @ParameterizedTest(name = "without {0}")
    @CsvSource({"4256, 4257", "4257, 4256"})
    void adonius_shouldAskForBothRelics_andALostOneIsFoundAgain(int lost, int held) {
        startedAt(3);
        bag.with(held, 1);

        play.talk(player, ADONIUS);
        assertHeldAt(3, Map.of(held, 1L));
        play.kill(player, LANGK_WARRIOR);
        assertThat(bag.has(player, lost)).isTrue();
        play.talk(player, ADONIUS);

        assertHeldAt(4, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("30375-03.html", "30375-04.html");
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20008, 20024, BIFRONS})
    void monster_shouldGiveNothing_toAStranger(int monster) {
        play.kill(player, monster);

        assertThat(bag.content()).isEmpty();
        assertThat(chests).isEmpty();
    }

    @Test
    void lizardman_shouldGiveNothing_outsideItsHunt() {
        startedAt(2);
        play.kill(player, 20_008);
        play.kill(player, LANGK_WARRIOR);
        startedAt(4);
        play.kill(player, 20_008);
        play.kill(player, LANGK_WARRIOR);

        assertThat(bag.content()).isEmpty();
    }

    /** The killer has no quest: the comrades Levian asks for may strike last. */
    @ParameterizedTest(name = "in a command channel: {0}")
    @ValueSource(booleans = {false, true})
    void bifrons_shouldLeaveOneChest_forTheWholeRaid(boolean isInAChannel) {
        final Player killer = player(12);
        final Player other = player(13);
        startedAt(5);
        play.startQuest(other, NAME, 5);
        final Party party = mock(Party.class);
        when(killer.getParty()).thenReturn(party);
        if (isInAChannel) {
            final CommandChannel channel = mock(CommandChannel.class);
            when(party.isInCommandChannel()).thenReturn(true);
            when(party.getCommandChannel()).thenReturn(channel);
            gather(party, List.of(killer));
            gather(channel, List.of(killer, player, other));
        } else {
            gather(party, List.of(killer, player, other));
        }

        play.kill(killer, BIFRONS);

        assertThat(chests).extracting(Npc::getId).containsExactly(CHEST);
        play.click(player, chests.getFirst(), "30989-02.html");
        play.click(other, chests.getFirst(), "30989-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(TOTEM, 2L));
        assertThat(play.stepOf(other, NAME)).isEqualTo(6);
    }

    @Test
    void chest_shouldVanishAfterHalfAMinute_andComeWithTheNextDeath() {
        startedAt(5);
        play.kill(player, BIFRONS);
        final Attackable first = chests.getFirst();

        play.pass(Duration.ofSeconds(29));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(first);
        play.kill(player, BIFRONS);
        play.click(player, chests.getLast(), "30989-02.html");

        assertThat(chests).hasSize(2);
        assertHeldAt(6, Map.of(TOTEM, 1L));
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {1, 4, 6, 7})
    void chest_shouldBeEmpty_forWhoIsNotSentForTheTotem(int step) {
        startedAt(step);

        play.click(player, CHEST, "30989-02.html");

        assertHeldAt(step, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("30989-03.html");
    }

    /** Who was on the old quest has the step and no more; so has who lost the totem. */
    @ParameterizedTest(name = "at the step {0}")
    @CsvSource({
        "1, 30385, 30385-05.html",
        "2, 30375, 30375-01.html",
        "3, 30375, 30375-03.html",
        "4, 30037, 30037-01.html",
        "5, 30037, 30037-03.html",
        "6, 30037, 30037-04.html",
        "7, 30385, 30385-13.html"
    })
    void everyStep_shouldGoOn_withAnEmptyBag(int step, int npc, String page) {
        startedAt(step);

        play.talk(player, npc);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(17);
        startedAt(5);
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));

        play.talk(player, WEISZ);
        play.click(player, WEISZ, "30385-03.htm");

        assertThat(step()).isEqualTo(1);
        assertThat(play.pagesOf(player)).containsExactly("30385-02.htm", "30385-03.htm");
    }

    /** What a quest names as its items is taken when it ends. */
    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(CARGO, SYMBOL, ROSARY, TOTEM);
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20008, 20024})
    void trophy_shouldBeOfTheKiller_notOfTheParty(int monster) {
        startedAt(monster == LANGK_WARRIOR ? 3 : 1);
        final Map<Integer, Long> held = bag.content();
        final Player friend = player(12);
        final Party party = mock(Party.class);
        gather(party, List.of(friend, player));
        when(friend.getParty()).thenReturn(party);

        for (int kill = 0; kill < 5; kill++) {
            play.kill(friend, monster);
        }

        assertThat(bag.content()).isEqualTo(held);
    }

    private static void gather(AbstractPlayerGroup group, List<Player> members) {
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(group)
                .collectMembers(any());
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void assertHeldAt(int step, Map<Integer, Long> held) {
        assertThat(bag.content()).isEqualTo(held);
        assertThat(step()).isEqualTo(step);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
