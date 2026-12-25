/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00503_PursuitOfClanAmbition;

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
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00503_PursuitOfClanAmbitionTest {
    private static final String NAME = "Q00503_PursuitOfClanAmbition";
    private static final int KUSTO = 30512;
    private static final int MARTIEN = 30645;
    private static final int ATHREA = 30758;
    private static final int KALIS = 30759;
    private static final int GUSTAV = 30760;
    private static final int FRITZ = 30761;
    private static final int LUTZ = 30762;
    private static final int KURTZ = 30763;
    private static final int BALTHAZAR = 30764;
    private static final int COFFER = 30765;
    private static final int CLEO = 30766;
    private static final int ERIC = 30868;

    private static final int MIST_EGG = 3839;
    private static final int BLITZ_EGG = 3840;
    private static final int DRAKE_EGG = 3841;
    private static final int THUNDER_EGG = 3842;
    private static final int BROOCH = 3843;
    private static final int KEY = 3847;
    private static final int LETTER_1 = 3866;
    private static final int LETTER_2 = 3867;
    private static final int LETTER_3 = 3868;
    private static final int SCEPTER = 3869;
    private static final int SEAL = 3870;
    private static final int COIN = 3871;
    private static final int RECIPE = 14854;
    private static final int ENERGY = 14855;
    private static final int VENGEANCE = 14856;

    private static final int DRAKE = 20137;
    private static final int GRAVE_GUARD = 20668;
    private static final int SOUL_LEADER = 20974;
    private static final int BLITZ_WYRM = 27178;
    private static final int KEYMASTER = 27179;
    private static final int GRAVEKEEPER = 27181;

    private static final String NOTHING_HERE = "noquest.htm";
    private static final int FAR_AWAY = 100_000;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Clan clan = mock(Clan.class);
    private final List<Attackable> called = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00503_PursuitOfClanAmbition(quests, bag, spawns, ScriptPlay.timers(), speech, ai));
        leader = player(11, clan);
        member = player(12, clan);
        lead(clan, leader);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    private Attackable call(int npcId) {
        final Attackable npc = play.npc(npcId);
        Lives.begin(npc);
        called.add(npc);
        return npc;
    }

    private Player player(int handle, Clan of) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.getClan()).thenReturn(of);
        return player;
    }

    private static void lead(Clan clan, Player leader) {
        when(clan.getLevel()).thenReturn(4);
        when(clan.getLeaderPlayer()).thenReturn(leader);
        when(leader.isClanLeader()).thenReturn(true);
    }

    @ParameterizedTest(name = "a clan of level {0}")
    @CsvSource({"3, 30760-01.html", "4, 30760-04.html", "5, 30760-02.html"})
    void gustav_shouldAskForAClanOfLevel4(int level, String page) {
        when(clan.getLevel()).thenReturn(level);

        play.talk(leader, GUSTAV);
        play.talk(member, GUSTAV);

        assertThat(play.pagesOf(leader)).containsExactly(page);
        assertThat(play.pagesOf(member)).containsExactly("30760-04t.html");
    }

    @Test
    void gustav_shouldNotSendWhoHasTheSeal() {
        bag.with(SEAL, 1);
        play.talk(leader, GUSTAV);
        play.finishQuest(leader, NAME);
        play.talk(leader, GUSTAV);

        assertThat(play.pagesOf(leader)).containsExactly("30760-03.html", "30760-03.html");
    }

    @Test
    void yes_shouldGiveOneLetter_toTheLeaderOnly() {
        play.click(member, GUSTAV, "30760-08.html");
        assertThat(bag.content()).isEmpty();
        clickTwice(GUSTAV, "30760-05.html", "30760-06.html", "30760-07.html");

        clickTwice(GUSTAV, "30760-08.html");

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "30760-05.html",
                        "30760-05.html",
                        "30760-06.html",
                        "30760-06.html",
                        "30760-07.html",
                        "30760-07.html",
                        "30760-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_1, 1L));
        assertThat(step()).isEqualTo(1);
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"1, 3866, 30760-09.html", "4, 3867, 30760-13.html", "7, 3868, 30760-17.html"})
    void lostLetter_shouldBeWrittenAgain(int step, int letter, String page) {
        play.startQuest(leader, NAME, step);

        play.talk(leader, GUSTAV);
        play.talk(leader, GUSTAV);

        assertThat(bag.content()).isEqualTo(Map.of(letter, 1L));
        assertThat(play.pagesOf(leader)).containsExactly(page, page);
    }

    @Test
    void letters_shouldLeadFromStepToStep() {
        play.startQuest(leader, NAME, 1);
        bag.with(LETTER_1, 1);

        play.talk(leader, MARTIEN);
        clickTwice(MARTIEN, "30645-03.html");
        assertThat(step()).isEqualTo(2);
        assertThat(bag.content()).isEmpty();

        play.startQuest(leader, NAME, 3);
        play.talk(leader, GUSTAV);
        clickTwice(GUSTAV, "30760-12.html");
        assertThat(step()).isEqualTo(4);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_2, 1L));
        play.talk(leader, BALTHAZAR);
        clickTwice(BALTHAZAR, "30764-03.html");
        assertThat(step()).isEqualTo(5);
        assertThat(bag.content()).isEmpty();

        play.startQuest(leader, NAME, 6);
        play.talk(leader, GUSTAV);
        clickTwice(GUSTAV, "30760-16.html");
        assertThat(step()).isEqualTo(7);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_3, 1L));
        play.talk(leader, ERIC);
        play.click(leader, ERIC, "30868-03.html");
        clickTwice(ERIC, "30868-04.html");
        assertThat(step()).isEqualTo(8);
        assertThat(bag.content()).isEmpty();

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "30645-02.html",
                        "30645-03.html",
                        "30760-11.html",
                        "30760-12.html",
                        "30764-02.html",
                        "30764-03.html",
                        "30760-15.html",
                        "30760-16.html",
                        "30868-02.html",
                        "30868-03.html",
                        "30868-04.html");
    }

    @ParameterizedTest(name = "the corpse {0}")
    @CsvSource({"30761, 3, 0", "30762, 3, 4"})
    void bag_shouldHoldItsEggsOnce(int corpse, long blitz, long mist) {
        play.startQuest(leader, NAME, 2);

        play.talk(leader, corpse);
        play.click(leader, corpse, corpse + "-02.html");
        play.click(leader, corpse, corpse + "-02.html");

        assertThat(play.pagesOf(leader)).containsExactly(corpse + "-01.html", corpse + "-02.html", corpse + "-03.html");
        assertThat(bag.count(leader, BLITZ_EGG)).isEqualTo(blitz);
        assertThat(bag.count(leader, MIST_EGG)).isEqualTo(mist);
        assertThat(called).extracting(Npc::getId).containsOnly(BLITZ_WYRM).hasSize(4);
        verify(ai, times(4)).attack(any(), eq(leader));
    }

    /** Each corpse is remembered by itself, in whatever order they are found. */
    @Test
    void corpses_shouldBeSearchedInAnyOrder() {
        play.startQuest(leader, NAME, 2);

        play.click(leader, LUTZ, "30762-02.html");
        play.click(leader, KURTZ, "30763-02.html");
        play.click(leader, FRITZ, "30761-02.html");
        play.click(leader, LUTZ, "30762-02.html");

        assertThat(play.pagesOf(leader))
                .containsExactly("30762-02.html", "30763-02.html", "30761-02.html", "30762-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(BLITZ_EGG, 6L, MIST_EGG, 10L, BROOCH, 1L));
    }

    @Test
    void wyrms_shouldNotComeTwice_whileTheyAreThere() {
        play.startQuest(leader, NAME, 2);
        final Attackable fritz = play.npc(FRITZ);

        play.click(leader, fritz, "30761-02.html");
        play.click(leader, fritz, "30761-02.html");
        assertThat(called).hasSize(2);
        for (Attackable wyrm : called) {
            when(wyrm.isDead()).thenReturn(true);
            when(wyrm.isKillUntold()).thenReturn(true);
        }
        play.click(leader, fritz, "30761-02.html");
        assertThat(called).hasSize(2);
        called.forEach(wyrm -> when(wyrm.isKillUntold()).thenReturn(false));
        play.click(leader, fritz, "30761-02.html");

        assertThat(called).hasSize(4);
    }

    @Test
    void corpseAndWyrms_shouldLeaveInTime() {
        play.startQuest(leader, NAME, 2);
        final Attackable fritz = play.npc(FRITZ);
        play.click(leader, fritz, "30761-02.html");
        final Attackable alive = called.getFirst();
        final Attackable dead = called.getLast();
        when(dead.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(9));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(fritz);
        play.pass(Duration.ofSeconds(169));
        verify(spawns, never()).despawn(alive);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(alive);
        verify(spawns, never()).despawn(dead);
        play.kill(leader, dead);
        assertThat(bag.count(leader, BLITZ_EGG)).isEqualTo(4);
    }

    @Test
    void eggOfAWyrm_shouldBeForWhoHasDrawnIt() {
        play.startQuest(leader, NAME, 2);
        final Clan others = mock(Clan.class);
        final Player rival = player(21, others);
        lead(others, rival);
        play.startQuest(rival, NAME, 2);
        play.click(leader, FRITZ, "30761-02.html");

        play.kill(rival, called.getFirst());
        assertThat(bag.count(leader, BLITZ_EGG)).isEqualTo(3);
        play.kill(member, called.getFirst());

        assertThat(bag.count(leader, BLITZ_EGG)).isEqualTo(4);
        verifyCollected(leader, BLITZ_EGG, 1);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20137, 3839, 0.1",
        "20137, 3841, 0.5",
        "20285, 3839, 0.1",
        "20285, 3841, 0.5",
        "20243, 3842, 0.5",
        "20282, 3842, 0.5"
    })
    void egg_shouldComeFromItsMonster_upTo10(int monster, int egg, double chance) {
        play.startQuest(leader, NAME, 2);

        play.kill(leader, monster);
        assertThat(bag.count(leader, egg)).isEqualTo(1);
        for (int kill = 0; kill < 11; kill++) {
            play.kill(leader, monster);
        }

        assertThat(bag.count(leader, egg)).isEqualTo(10);
        assertThat(bag.chanceOf(egg)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "at step {0}: {1}")
    @CsvSource({"1, false", "2, true", "3, false", "10, false"})
    void eggs_shouldBeCollected_atTheirStepOnly(int step, boolean collects) {
        play.startQuest(leader, NAME, step);

        play.kill(leader, DRAKE);

        assertThat(bag.content()).hasSize(collects ? 2 : 0);
    }

    @Test
    void killOfAMember_shouldCountForTheLeaderNearby() {
        play.startQuest(leader, NAME, 2);
        final Player stranger = player(31, null);

        play.kill(stranger, DRAKE);
        when(leader.getX()).thenReturn(FAR_AWAY);
        play.kill(member, DRAKE);
        when(leader.getX()).thenReturn(0);
        when(clan.getLeaderPlayer()).thenReturn(null);
        play.kill(member, DRAKE);
        assertThat(bag.content()).isEmpty();
        when(clan.getLeaderPlayer()).thenReturn(leader);
        when(leader.isDead()).thenReturn(true);
        play.kill(member, DRAKE);

        assertThat(bag.content()).isEqualTo(Map.of(MIST_EGG, 1L, DRAKE_EGG, 1L));
        verifyCollected(leader, DRAKE_EGG, 1);
    }

    @ParameterizedTest(name = "one egg {0} is missing")
    @ValueSource(ints = {MIST_EGG, BLITZ_EGG, DRAKE_EGG, THUNDER_EGG})
    void martien_shouldTakeTenOfEachKind(int missing) {
        play.startQuest(leader, NAME, 2);
        bag.with(MIST_EGG, 10).with(BLITZ_EGG, 10).with(DRAKE_EGG, 10).with(THUNDER_EGG, 10);
        bag.take(leader, missing, 1);

        play.talk(leader, MARTIEN);
        assertThat(bag.count(leader, missing)).isEqualTo(9);
        bag.with(missing, 1);
        play.talk(leader, MARTIEN);
        play.click(leader, MARTIEN, "30645-06.html");
        play.talk(leader, MARTIEN);

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(3);
        assertThat(play.pagesOf(leader))
                .containsExactly("30645-04.html", "30645-05.html", "30645-06.html", "30645-07.html");
    }

    @Test
    void brooch_shouldBringTheRecipe() {
        play.startQuest(leader, NAME, 2);
        play.talk(leader, KUSTO);
        play.click(leader, KUSTO, "30512-03.html");
        final Attackable kurtz = play.npc(KURTZ);
        play.talk(leader, kurtz);

        play.click(leader, kurtz, "30763-02.html");
        verify(spawns).despawn(kurtz);
        play.click(leader, KURTZ, "30763-02.html");
        play.talk(leader, KURTZ);
        assertThat(bag.content()).isEqualTo(Map.of(BROOCH, 1L, MIST_EGG, 6L));
        play.talk(leader, KUSTO);
        clickTwice(KUSTO, "30512-03.html");
        play.talk(leader, KUSTO);
        assertThat(bag.content()).isEqualTo(Map.of(COIN, 1L, MIST_EGG, 6L));
        play.startQuest(leader, NAME, 4);
        bag.with(LETTER_2, 1);
        play.talk(leader, BALTHAZAR);
        play.click(leader, BALTHAZAR, "30764-05.html");
        clickTwice(BALTHAZAR, "30764-06.html");

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "30512-01.html",
                        NOTHING_HERE,
                        "30763-01.html",
                        "30763-02.html",
                        NOTHING_HERE,
                        "30763-03.html",
                        "30512-02.html",
                        "30512-03.html",
                        "30512-03.html",
                        "30512-04.html",
                        "30764-04.html",
                        "30764-05.html",
                        "30764-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(RECIPE, 1L, MIST_EGG, 6L));
        assertThat(step()).isEqualTo(5);
    }

    @Test
    void lostCoin_shouldBeGivenAgain_toWhoHasBroughtTheBrooch() {
        play.startQuest(leader, NAME, 2);
        play.talk(leader, KUSTO);
        assertThat(bag.content()).isEmpty();
        play.click(leader, KURTZ, "30763-02.html");
        play.click(leader, KUSTO, "30512-03.html");
        bag.takeAll(leader, COIN);

        play.talk(leader, KUSTO);
        play.talk(leader, KUSTO);

        assertThat(bag.count(leader, COIN)).isEqualTo(1);
        assertThat(play.pagesOf(leader)).endsWith("30512-04.html", "30512-04.html");
    }

    @Test
    void recipe_shouldNotBeGiven_withoutTheCoin() {
        play.startQuest(leader, NAME, 4);

        play.click(leader, BALTHAZAR, "30764-06.html");

        assertThat(play.pagesOf(leader)).containsExactly(NOTHING_HERE);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "the roll {0}")
    @CsvSource({"0, 14855", "9, 14855", "10, 14856", "59, 14856", "60, 0", "99, 0"})
    void soulLeader_shouldLeaveEnergyOrVengeance(int roll, int item) {
        when(random.nextInt(100)).thenReturn(roll);
        play.startQuest(leader, NAME, 4);
        play.kill(leader, SOUL_LEADER);
        assertThat(bag.content()).isEmpty();
        play.startQuest(leader, NAME, 5);

        for (int kill = 0; kill < 11; kill++) {
            play.kill(member, SOUL_LEADER);
        }

        assertThat(bag.content()).isEqualTo(item == 0 ? Map.of() : Map.of(item, item == ENERGY ? 10L : 11L));
    }

    @Test
    void balthazar_shouldTakeTenEnergies() {
        play.startQuest(leader, NAME, 5);
        bag.with(ENERGY, 9).with(VENGEANCE, 20);

        play.talk(leader, BALTHAZAR);
        bag.with(ENERGY, 1);
        play.talk(leader, BALTHAZAR);
        play.talk(leader, BALTHAZAR);

        assertThat(play.pagesOf(leader)).containsExactly("30764-07a.html", "30764-08a.html", "30764-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(VENGEANCE, 20L));
        assertThat(step()).isEqualTo(6);
    }

    @Test
    void cleo_shouldTellTheRiddle_andHerSistersFollow() {
        play.startQuest(leader, NAME, 8);
        final Attackable cleo = play.npc(CLEO);

        play.talk(leader, cleo);
        play.click(leader, cleo, "30766-03.html");
        play.click(leader, cleo, "30766-04.html");
        play.click(leader, cleo, "30766-04.html");
        verify(speech).say(cleo, NpcStringId.BLOOD_AND_HONOR);
        play.pass(Duration.ofSeconds(4));
        assertThat(called).isEmpty();
        play.pass(Duration.ofSeconds(1));
        assertThat(called).extracting(Npc::getId).containsExactly(ATHREA, KALIS);
        final Attackable athrea = called.getFirst();
        final Attackable kalis = called.getLast();
        verify(speech).say(athrea, NpcStringId.WAR_AND_DEATH);
        verify(speech).say(kalis, NpcStringId.AMBITION_AND_POWER);
        play.talk(leader, athrea);
        play.talk(leader, kalis);
        play.talk(leader, cleo);
        play.pass(Duration.ofSeconds(179));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(athrea);
        verify(spawns).despawn(kalis);
        play.talk(leader, ERIC);
        play.click(leader, ERIC, "30868-06a.html");
        play.talk(leader, ERIC);
        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "30766-02.html",
                        "30766-03.html",
                        "30766-04.html",
                        "30758-01.html",
                        "30759-01.html",
                        "30766-05.html",
                        "30868-06.html",
                        "30868-06a.html",
                        "30868-08.html");
        assertThat(step()).isEqualTo(10);
    }

    @ParameterizedTest(name = "at step {0}: {1}")
    @CsvSource({"5, false", "9, false", "10, true", "11, true", "12, true"})
    void guards_shouldCount_whileTheScepterIsMissing(int step, boolean counts) {
        when(random.nextInt(100)).thenReturn(99);
        play.startQuest(leader, NAME, step);

        killGuards(10);

        assertThat(called).hasSize(counts ? 1 : 0);
    }

    @Test
    void keymaster_shouldComeFromTheFifthGuardOn_atTheTenthForCertain() {
        play.startQuest(leader, NAME, 10);

        when(random.nextInt(100)).thenReturn(0);
        killGuards(4);
        assertThat(called).isEmpty();
        when(random.nextInt(100)).thenReturn(50);
        killGuards(1);
        assertThat(called).isEmpty();
        when(random.nextInt(100)).thenReturn(49);
        killGuards(1);
        assertThat(called).extracting(Npc::getId).containsExactly(KEYMASTER);

        when(random.nextInt(100)).thenReturn(99);
        killGuards(9);
        assertThat(called).hasSize(1);
        killGuards(1);
        assertThat(called).hasSize(2);
    }

    @Test
    void keymaster_shouldHaveAKey_forWhoItCameFor() {
        play.startQuest(leader, NAME, 10);
        final Clan others = mock(Clan.class);
        final Player rival = player(21, others);
        lead(others, rival);
        play.startQuest(rival, NAME, 10);
        when(random.nextInt(100)).thenReturn(99);
        killGuards(10);
        final Attackable keymaster = called.getFirst();

        play.kill(rival, keymaster);
        assertThat(bag.content()).isEmpty();
        for (int kill = 0; kill < 7; kill++) {
            play.kill(member, keymaster);
        }

        assertThat(bag.content()).isEqualTo(Map.of(KEY, 6L));
        assertThat(bag.chanceOf(KEY)).isEqualTo(1.0);
        verifyCollected(leader, KEY, 7);
    }

    @Test
    void keymaster_shouldLeaveAfterTenMinutes() {
        play.startQuest(leader, NAME, 10);
        when(random.nextInt(100)).thenReturn(99);
        killGuards(10);
        final Attackable keymaster = called.getFirst();

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(keymaster);
    }

    @ParameterizedTest(name = "at step {0}")
    @ValueSource(ints = {10, 11, 12})
    void coffer_shouldGiveTheScepterForSixKeys_alsoWhenItWasLost(int step) {
        play.startQuest(leader, NAME, step);
        play.kill(member, GRAVEKEEPER);
        assertThat(called).extracting(Npc::getId).containsExactly(COFFER);
        final Attackable coffer = called.getFirst();
        verify(speech).say(coffer, NpcStringId.CURSE_OF_THE_GODS_ON_THE_ONE_THAT_DEFILES_THE_PROPERTY_OF_THE_EMPIRE);
        bag.with(KEY, 5);

        play.talk(leader, coffer);
        play.click(leader, coffer, "30765-05a.html");
        play.click(leader, coffer, "30765-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(KEY, 5L));
        bag.with(KEY, 1);
        play.talk(leader, coffer);
        play.click(leader, coffer, "30765-04.html");
        bag.with(KEY, 6);
        play.click(leader, coffer, "30765-04.html");
        play.talk(leader, coffer);

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "30765-05.html",
                        "30765-05a.html",
                        NOTHING_HERE,
                        "30765-03.html",
                        "30765-04.html",
                        NOTHING_HERE,
                        "30765-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(SCEPTER, 1L, KEY, 6L));
        assertThat(step()).isEqualTo(step);
        play.kill(leader, GRAVEKEEPER);
        assertThat(called).hasSize(1);
    }

    @Test
    void coffer_shouldLeaveAfterThreeMinutes() {
        play.startQuest(leader, NAME, 10);
        play.kill(leader, GRAVEKEEPER);
        final Attackable coffer = called.getFirst();

        play.pass(Duration.ofMinutes(3).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(coffer);
    }

    @ParameterizedTest(name = "the way to {0} at step {2}")
    @CsvSource({
        "30760, 30760-20.html, 10",
        "30760, 30760-23.html, 10",
        "30760, 30760-20.html, 11",
        "30760, 30760-23.html, 11",
        "30760, 30760-23.html, 12",
        "30766, 30766-08.html, 12"
    })
    void scepter_shouldBeTradedForTheSealOnce(int npc, String page, int step) {
        play.startQuest(leader, NAME, step);
        play.click(leader, npc, page);
        assertThat(step()).isEqualTo(step);
        bag.with(SCEPTER, 1);

        clickTwice(npc, page);
        play.talk(leader, GUSTAV);

        assertThat(play.pagesOf(leader)).containsExactly(NOTHING_HERE, page, "30760-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(SEAL, 1L));
        verify(quests).rewardExperience(leader, 0, 250_000);
        assertThat(step()).isZero();
    }

    @Test
    void leader_shouldKeepTheScepter_andDecideLater() {
        play.startQuest(leader, NAME, 10);
        play.click(leader, ERIC, "30868-10.html");
        play.click(leader, GUSTAV, "30760-22.html");
        assertThat(step()).isEqualTo(10);
        bag.with(SCEPTER, 1);

        play.talk(leader, ERIC);
        play.click(leader, ERIC, "30868-10.html");
        assertThat(step()).isEqualTo(11);
        play.talk(leader, ERIC);
        play.talk(leader, CLEO);
        play.talk(leader, GUSTAV);
        play.click(leader, GUSTAV, "30760-21.html");
        clickTwice(GUSTAV, "30760-22.html");
        assertThat(step()).isEqualTo(12);
        play.talk(leader, GUSTAV);
        play.talk(leader, CLEO);
        bag.takeAll(leader, SCEPTER);
        play.talk(leader, GUSTAV);
        play.talk(leader, CLEO);

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        NOTHING_HERE,
                        NOTHING_HERE,
                        "30868-09.html",
                        "30868-10.html",
                        "30868-11.html",
                        "30766-06.html",
                        "30760-19.html",
                        "30760-21.html",
                        "30760-22.html",
                        "30760-22.html",
                        "30760-24.html",
                        "30766-07.html",
                        "30760-18.html",
                        "30766-06.html");
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({
        "1, 30760-09.html, 30645-01.html, noquest.htm, noquest.htm, noquest.htm",
        "2, 30760-10.html, 30645-04.html, noquest.htm, noquest.htm, noquest.htm",
        "3, 30760-11t.html, 30645-07.html, noquest.htm, noquest.htm, noquest.htm",
        "4, 30760-13.html, 30645-08.html, 30764-01.html, noquest.htm, noquest.htm",
        "5, 30760-14.html, 30645-08.html, 30764-07a.html, noquest.htm, noquest.htm",
        "6, 30760-15t.html, 30645-08.html, 30764-09.html, noquest.htm, noquest.htm",
        "7, 30760-17.html, 30645-08.html, 30764-09.html, 30868-01.html, noquest.htm",
        "8, 30760-18.html, 30645-08.html, 30764-09.html, 30868-05.html, noquest.htm",
        "9, 30760-18.html, 30645-08.html, 30764-09.html, 30868-07.html, noquest.htm",
        "10, 30760-18.html, 30645-08.html, 30764-09.html, 30868-08.html, 30765-01.html"
    })
    void member_shouldHearWhatTheLeaderHasToDo(
            int step, String gustav, String martien, String balthazar, String eric, String coffer) {
        play.startQuest(leader, NAME, step);

        for (int npc : new int[] {GUSTAV, MARTIEN, BALTHAZAR, ERIC, COFFER, KUSTO, CLEO, ATHREA, KALIS}) {
            play.talk(member, npc);
        }

        assertThat(play.pagesOf(member))
                .containsExactly(
                        gustav,
                        martien,
                        balthazar,
                        eric,
                        coffer,
                        "30512-01a.html",
                        "30766-01.html",
                        "30758-01.html",
                        "30759-01.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"10, 30760-19t.html", "11, 30760-19t.html", "12, 30760-24t.html"})
    void member_shouldHearOfTheScepter(int step, String gustav) {
        play.startQuest(leader, NAME, step);
        bag.with(SCEPTER, 1);

        play.talk(member, GUSTAV);
        play.talk(member, ERIC);
        play.talk(member, COFFER);

        assertThat(play.pagesOf(member)).containsExactly(gustav, "30868-11.html", "30765-05.html");
    }

    @Test
    void member_shouldNotOpenTheCoffer_norTradeForTheLeader() {
        play.startQuest(leader, NAME, 10);
        bag.with(KEY, 6);

        play.click(member, COFFER, "30765-02.html");
        play.click(member, COFFER, "30765-04.html");
        play.click(member, GUSTAV, "30760-20.html");

        assertThat(play.pagesOf(member)).containsExactly("30765-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(KEY, 6L));
    }

    @Test
    void whoHasLostTheClan_shouldWaitUntilTheyLeadOneAgain() {
        play.startQuest(leader, NAME, 11);
        bag.with(SCEPTER, 1);
        when(leader.isClanLeader()).thenReturn(false);
        when(leader.getClan()).thenReturn(null);

        play.talk(leader, GUSTAV);
        play.click(leader, GUSTAV, "30760-20.html");
        play.kill(leader, GRAVE_GUARD);
        when(clan.getLeaderPlayer()).thenReturn(member);
        when(leader.getClan()).thenReturn(clan);
        play.talk(leader, GUSTAV);
        when(member.isClanLeader()).thenReturn(true);
        play.startQuest(member, NAME, 5);
        play.talk(leader, BALTHAZAR);
        when(leader.isClanLeader()).thenReturn(true);
        play.click(leader, GUSTAV, "30760-20.html");

        assertThat(play.pagesOf(leader))
                .containsExactly(NOTHING_HERE, NOTHING_HERE, NOTHING_HERE, "30764-07a.html", "30760-20.html");
        assertThat(bag.content()).isEqualTo(Map.of(SEAL, 1L));
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken)
                .containsExactlyInAnyOrder(
                        MIST_EGG,
                        BLITZ_EGG,
                        DRAKE_EGG,
                        THUNDER_EGG,
                        BROOCH,
                        KEY,
                        LETTER_1,
                        LETTER_2,
                        LETTER_3,
                        SCEPTER,
                        COIN,
                        RECIPE,
                        ENERGY,
                        VENGEANCE);
    }

    private void verifyCollected(Player by, int item, int times) {
        verify(bag, times(times))
                .collect(eq(by), any(), eq(item), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, times(times))
                .collect(any(), any(), eq(item), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    private void killGuards(int count) {
        for (int kill = 0; kill < count; kill++) {
            play.kill(member, GRAVE_GUARD);
        }
    }

    private void clickTwice(int npc, String... links) {
        for (String link : links) {
            play.click(leader, npc, link);
            play.click(leader, npc, link);
        }
    }

    private int step() {
        return play.stepOf(leader, NAME);
    }
}
