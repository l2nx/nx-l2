/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00416_PathOfTheOrcShaman;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00416_PathOfTheOrcShamanTest {
    private static final String NAME = "Q00416_PathOfTheOrcShaman";
    private static final int UMOS = 30502;
    private static final int TATARU = 30585;
    private static final int HESTUI = 30592;
    private static final int DUDA_MARA = 30593;
    private static final int MOIRA = 31979;
    private static final int GANDI = 32057;
    private static final int CARCASS = 32090;
    private static final int POISON_SPIDER = 20038;
    private static final int GRIZZLY = 20335;
    private static final int SALAMANDER = 20415;
    private static final int BLADE_SPIDER = 20478;
    private static final int KASHA_BEAR = 20479;
    private static final int DURKA = 27056;
    private static final int LEOPARD = 27319;
    private static final int FIRE_CHARM = 1616;
    private static final int PELT = 1617;
    private static final int HUSK = 1618;
    private static final int FIRST_EGG = 1619;
    private static final int MASK_OF_HESTUI = 1620;
    private static final int SECOND_EGG = 1621;
    private static final int CLAW = 1622;
    private static final int LETTER = 1623;
    private static final int FLAME_CHARM = 1624;
    private static final int BLOOD = 1625;
    private static final int CAULDRON = 1626;
    private static final int NET = 1627;
    private static final int BOUND_SPIRIT = 1628;
    private static final int PARASITE = 1629;
    private static final int TOTEM_BLOOD = 1630;
    private static final int MARK = 1631;
    private static final int ADENA = 57;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            called.add(play.npc(call.getArgument(0)));
            return called.getLast();
        });
        play = new ScriptPlay(new Q00416_PathOfTheOrcShaman(quests, bag, spawns, ScriptPlay.timers(), speech));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0} of level {1}, who has the mask: {2}")
    @CsvSource({
        "ORC_SHAMAN, 20, false, 30585-02.htm, 30585-02.htm",
        "ORC_FIGHTER, 18, false, 30585-03.htm, 30585-03.htm",
        "ORC_MAGE, 17, false, 30585-04.htm, 30585-04.htm",
        "ORC_MAGE, 18, true, 30585-05.htm, 30585-05.htm",
        "ORC_MAGE, 18, false, 30585-06.htm, 30585-07.htm"
    })
    void tataru_shouldTeachOrcMysticsOfLevel18(
            PlayerClass type, int level, boolean hasTheMask, String answer, String afterTheYes) {
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);
        if (hasTheMask) {
            bag.with(MARK, 1);
        }

        play.talk(player, TATARU);
        play.click(player, TATARU, "START");
        play.click(player, TATARU, "30585-07.htm");

        assertThat(play.pagesOf(player)).containsExactly("30585-01.htm", answer, afterTheYes);
        assertThat(bag.has(player, FIRE_CHARM)).isEqualTo(afterTheYes.equals("30585-07.htm"));
    }

    /** Each link and each handover twice: the second time gives nothing. */
    @Test
    void namesOfTheSpirits_shouldBeLearnt() {
        startedAt(1);
        bag.with(FIRE_CHARM, 1);

        kill(SALAMANDER, 2);
        kill(BLADE_SPIDER, 1);
        play.talk(player, TATARU);
        assertThat(step()).isEqualTo(1);
        kill(KASHA_BEAR, 2);
        assertThat(step()).isEqualTo(2);
        assertThat(bag.content()).isEqualTo(Map.of(FIRE_CHARM, 1L, PELT, 1L, HUSK, 1L, FIRST_EGG, 1L));
        talkTwice(TATARU);
        assertThat(step()).isEqualTo(3);
        assertThat(bag.content()).isEqualTo(Map.of(MASK_OF_HESTUI, 1L, SECOND_EGG, 1L));
        play.talk(player, HESTUI);
        play.click(player, HESTUI, "30592-02.html");
        clickTwice(HESTUI, "30592-03.html");
        play.talk(player, HESTUI);
        assertHeldAt(4, CLAW);
        play.talk(player, TATARU);
        play.click(player, TATARU, "30585-12.html");
        clickTwice(TATARU, "30585-13.html");
        play.talk(player, TATARU);
        assertHeldAt(5, LETTER);
        play.talk(player, HESTUI);
        talkTwice(UMOS);
        assertHeldAt(6, FLAME_CHARM);
        kill(GRIZZLY, 2);
        play.talk(player, UMOS);
        assertThat(step()).isEqualTo(6);
        kill(GRIZZLY, 2);
        assertThat(bag.content()).isEqualTo(Map.of(FLAME_CHARM, 1L, BLOOD, 3L));
        assertThat(step()).isEqualTo(7);
        talkTwice(UMOS);
        assertHeldAt(8, CAULDRON);
        play.talk(player, TATARU);
        play.talk(player, DUDA_MARA);
        play.click(player, DUDA_MARA, "30593-02.html");
        clickTwice(DUDA_MARA, "30593-03.html");
        play.talk(player, DUDA_MARA);
        assertHeldAt(9, NET);
        play.talk(player, UMOS);
        bag.with(PARASITE, 8);
        kill(POISON_SPIDER, 1);
        play.kill(player, called.getFirst());
        play.kill(player, called.getFirst());
        assertHeldAt(10, BOUND_SPIRIT);
        kill(POISON_SPIDER, 1);
        assertHeldAt(10, BOUND_SPIRIT);
        talkTwice(DUDA_MARA);
        assertHeldAt(11, TOTEM_BLOOD);
        play.talk(player, UMOS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30585-08.html",
                        "30585-09.html",
                        "30585-10.html",
                        "30592-01.html",
                        "30592-02.html",
                        "30592-03.html",
                        "30592-04.html",
                        "30585-11.html",
                        "30585-12.html",
                        "30585-13.html",
                        "30585-15.html",
                        "30592-05.html",
                        "30502-01.html",
                        "30502-02.html",
                        "30502-02.html",
                        "30502-03.html",
                        "30502-04.html",
                        "30585-16.html",
                        "30593-01.html",
                        "30593-02.html",
                        "30593-03.html",
                        "30593-04.html",
                        "30502-05.html",
                        "30593-05.html",
                        "30593-06.html",
                        "30502-06.html");
    }

    @Test
    void wisdomOfTheSpirits_shouldBeEarnedWithFourLeopards() {
        when(random.nextInt(100)).thenReturn(65);
        startedAt(4);
        bag.with(CLAW, 1);

        clickTwice(TATARU, "30585-14.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, TATARU);
        assertThat(step()).isEqualTo(12);
        talkTwice(MOIRA);
        play.talk(player, GANDI);
        clickTwice(GANDI, "32057-02.html");
        play.talk(player, GANDI);
        play.talk(player, CARCASS);
        kill(LEOPARD, 1);
        assertThat(step()).isEqualTo(14);
        kill(LEOPARD, 2);
        assertThat(step()).isEqualTo(15);
        talkTwice(CARCASS);
        assertThat(step()).isEqualTo(16);
        kill(LEOPARD, 2);
        assertThat(step()).isEqualTo(17);
        play.talk(player, CARCASS);
        play.click(player, CARCASS, "32090-05.html");
        clickTwice(CARCASS, "32090-06.html");
        play.talk(player, CARCASS);
        kill(LEOPARD, 2);
        assertThat(step()).isEqualTo(19);
        play.talk(player, CARCASS);
        assertThat(step()).isEqualTo(20);
        play.talk(player, GANDI);
        clickTwice(GANDI, "32057-05.html");
        assertThat(step()).isEqualTo(21);

        verify(speech).say(any(), eq(NpcStringId.MY_DEAR_FRIEND_OF_S1_WHO_HAS_GONE_ON_AHEAD_OF_ME), any());
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30585-14.html",
                        "30585-14.html",
                        "31979-01.html",
                        "31979-02.html",
                        "32057-01.html",
                        "32057-02.html",
                        "32057-03.html",
                        "32090-01.html",
                        "32090-03.html",
                        "32090-02.html",
                        "32090-04.html",
                        "32090-05.html",
                        "32090-06.html",
                        "32090-07.html",
                        "32090-08.html",
                        "32057-04.html",
                        "32057-05.html");
    }

    @ParameterizedTest(name = "at step {0} the NPC {1} gives {2}")
    @CsvSource({"4, 30592, 1622", "5, 30585, 1623", "8, 30502, 1626", "9, 30593, 1627", "11, 30593, 1630"})
    void lostThing_shouldBeGivenAgainOnce(int step, int npc, int item) {
        startedAt(step);

        talkTwice(npc);

        assertHeldAt(step, item);
    }

    @ParameterizedTest(name = "without {0}")
    @CsvSource({"1620", "1621"})
    void hestui_shouldAskForMaskAndEgg_whichTataruGivesAgain(int lost) {
        startedAt(3);
        bag.with(MASK_OF_HESTUI, 1).with(SECOND_EGG, 1).takeAll(player, lost);

        play.talk(player, HESTUI);
        play.click(player, HESTUI, "30592-02.html");
        play.click(player, HESTUI, "30592-03.html");
        assertThat(step()).isEqualTo(3);
        talkTwice(TATARU);
        assertThat(bag.content()).isEqualTo(Map.of(MASK_OF_HESTUI, 1L, SECOND_EGG, 1L));
        play.click(player, HESTUI, "30592-03.html");

        assertHeldAt(4, CLAW);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm", "noquest.htm", "noquest.htm", "30585-10.html", "30585-10.html", "30592-03.html");
    }

    @ParameterizedTest(name = "at step {0} the NPC {1}: {2}")
    @CsvSource({
        "4, 30585, 30585-12.html",
        "4, 30585, 30585-13.html",
        "4, 30585, 30585-14.html",
        "8, 30593, 30593-02.html",
        "8, 30593, 30593-03.html",
        "11, 30502, 30502-07.html"
    })
    void link_shouldAskForWhatIsHandedOver(int step, int npc, String link) {
        startedAt(step);

        play.click(player, npc, link);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "without {1}")
    @CsvSource({"20479, 1617", "20478, 1618", "20415, 1619"})
    void lostOffering_shouldBeFoundAgain(int monster, int lost) {
        startedAt(2);
        bag.with(PELT, 1).with(HUSK, 1).with(FIRST_EGG, 1).takeAll(player, lost);

        play.talk(player, TATARU);
        kill(monster, 1);
        play.talk(player, TATARU);

        assertThat(play.pagesOf(player)).containsExactly("30585-08.html", "30585-09.html");
        assertThat(bag.chanceOf(lost)).isEqualTo(1.0);
    }

    /** The killer has no quest, and the draw would fall on the first member, who has enough. */
    @ParameterizedTest(name = "the monster {1} at step {0}")
    @CsvSource({
        "1, 20415, 1619, 1",
        "1, 20478, 1618, 1",
        "1, 20479, 1617, 1",
        "6, 20335, 1625, 3",
        "9, 20038, 1628, 1",
        "9, 20043, 1628, 1"
    })
    void trophy_shouldGoToThePartyMemberWhoStillNeedsIt(int step, int monster, int trophy, long enough) {
        startedAt(step);
        final Player killer = player(12);
        final Player rich = player(13);
        play.startQuest(rich, NAME, step);
        doReturn(enough).when(bag).count(rich, trophy);
        doReturn(true).when(bag).has(rich, trophy);
        join(killer, List.of(killer, rich, player));

        play.kill(killer, monster);

        verify(bag).collect(eq(player), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(rich), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(killer), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @ParameterizedTest(name = "with {0} parasites a draw of {1}")
    @CsvSource({
        "0, 0, false",
        "4, 0, false",
        "5, 0, true",
        "5, 1, false",
        "6, 1, true",
        "6, 2, false",
        "7, 1, true",
        "7, 2, false",
        "8, 9, true",
        "12, 9, true"
    })
    void durka_shouldShowItself_theSoonerTheMoreParasitesThereAre(int parasites, int draw, boolean comes) {
        startedAt(9);
        if (parasites > 0) {
            bag.with(PARASITE, parasites);
        }
        when(random.nextInt(10)).thenReturn(draw);

        play.kill(player, 20_043);

        assertThat(called).hasSize(comes ? 1 : 0);
        assertThat(bag.count(player, PARASITE)).isEqualTo(comes ? 0 : parasites + 1);
        verify(player, times(comes ? 1 : 0)).tell(new SoundPlayed("ItemSound.quest_before_battle"));
    }

    @Test
    void durka_shouldLeaveAfterTenMinutes_andBeFoundAgain() {
        startedAt(9);
        findDurka();

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
        findDurka();
        play.kill(player, called.getLast());

        assertThat(called).extracting(Npc::getId).containsExactly(DURKA, DURKA);
        assertHeldAt(10, BOUND_SPIRIT);
    }

    @Test
    void durka_shouldStillCount_whenItDiesInItsLastSeconds() {
        startedAt(9);
        findDurka();
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        verify(spawns, never()).despawn(any());
        play.kill(player, called.getFirst());

        assertHeldAt(10, BOUND_SPIRIT);
    }

    @Test
    void durka_shouldBelongToWhoHasFoundIt_whoeverOfThePartyKills() {
        startedAt(9);
        final Player other = player(12);
        play.startQuest(other, NAME, 9);
        findDurka();

        play.kill(other, called.getFirst());
        assertThat(bag.content()).isEmpty();
        join(other, List.of(other, player));
        play.kill(other, called.getFirst());

        assertHeldAt(10, BOUND_SPIRIT);
        assertThat(play.stepOf(other, NAME)).isEqualTo(9);
    }

    @Test
    void lostSpirit_shouldBeCapturedAgain() {
        startedAt(10);

        play.talk(player, DUDA_MARA);
        findDurka();
        play.kill(player, called.getFirst());
        play.talk(player, DUDA_MARA);

        assertHeldAt(11, TOTEM_BLOOD);
        assertThat(play.pagesOf(player)).containsExactly("30593-04.html", "30593-05.html");
    }

    @Test
    void leopard_shouldTeachThePartyMember_whoNeedsItsBlood() {
        startedAt(18);
        final Player killer = player(12);
        join(killer, List.of(killer, player));

        play.kill(killer, LEOPARD);

        assertThat(play.stepOf(player, NAME)).isEqualTo(19);
    }

    /** The old quest left them at this step. */
    @Test
    void dudaMara_shouldTakeTheSpirit_fromWhoIsStillAtTheHunt() {
        startedAt(9);
        bag.with(1628, 1);

        play.talk(player, 30593);

        assertThat(play.pagesOf(player)).containsExactly("30593-05.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(11);
    }

    @Test
    void leopard_shouldWhisper_inTwoThirdsOfTheCases() {
        when(random.nextInt(100)).thenReturn(66, 65);

        startedAt(16);
        play.kill(player, LEOPARD);
        verify(speech, never()).say(any(), any(), any());
        startedAt(16);
        final Attackable leopard = play.npc(LEOPARD);
        play.kill(player, leopard);

        verify(speech)
                .say(
                        leopard,
                        NpcStringId
                                .LISTEN_TO_TEJAKAR_GANDI_YOUNG_OROKA_THE_SPIRIT_OF_THE_SLAIN_LEOPARD_IS_CALLING_YOU_S1,
                        "Player");
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 591724, 36388", "19, 456128, 29690", "20, 320534, 22992", "30, 320534, 22992"})
    void umos_shouldPayOnce(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        startedAt(11);
        bag.with(TOTEM_BLOOD, 1);

        play.click(player, UMOS, "30502-07.html");
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, TOTEM_BLOOD);
        play.click(player, UMOS, "30502-07.html");
        play.talk(player, TATARU);

        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 163_800L));
        verify(quests).rewardExperience(player, experience, sp);
        assertThat(play.pagesOf(player)).containsExactly("30502-07.html", "30585-05.htm");
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 295862, 18194", "19, 228064, 14845", "20, 160267, 11496", "30, 160267, 11496"})
    void moira_shouldPayOnce(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        startedAt(21);

        talkTwice(MOIRA);

        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 81_900L));
        verify(quests).rewardExperience(player, experience, sp);
        assertThat(play.pagesOf(player)).containsExactly("31979-03.html", "noquest.htm");
    }

    /** Eight parasites bring it for certain. */
    private void findDurka() {
        bag.with(PARASITE, 8);
        play.kill(player, POISON_SPIDER);
    }

    private static void join(Player killer, List<Player> members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
    }

    private void assertHeldAt(int step, int item) {
        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
        assertThat(step()).isEqualTo(step);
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

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
