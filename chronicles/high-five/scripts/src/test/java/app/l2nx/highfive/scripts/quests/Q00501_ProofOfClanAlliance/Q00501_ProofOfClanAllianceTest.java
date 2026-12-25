/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00501_ProofOfClanAlliance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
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
class Q00501_ProofOfClanAllianceTest {
    private static final String NAME = "Q00501_ProofOfClanAlliance";
    private static final int KRISTOF = 30756;
    private static final int STATUE = 30757;
    private static final int ATHREA = 30758;
    private static final int KALIS = 30759;
    private static final int BOX = 27173;

    private static final int ADENA = 57;
    private static final int HARIT = 3832;
    private static final int VANOR = 3833;
    private static final int OEL_MAHUM = 3834;
    private static final int BLOOD = 3835;
    private static final int ATHREAS_COIN = 3836;
    private static final int SYMBOL = 3837;
    private static final int RECIPE = 3872;
    private static final int VOUCHER = 3873;
    private static final int MANIFESTO = 3874;
    private static final int POTION = 3889;
    private static final int POISON = 4082;
    private static final int DEATH = 4083;

    private static final int BELIEVED = 3;
    private static final int HAS_TO_DIE = 4;
    private static final int HIT = 0;
    private static final int MISS = 1;
    private static final String NOTHING_HERE = "noquest.htm";

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Clan clan = mock(Clan.class);
    private final List<Attackable> boxes = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player leader;
    private Player member;
    private Attackable athrea;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(random.nextInt(1, Integer.MAX_VALUE)).thenReturn(7, 8);
        when(random.nextInt(BOX, BOX + 5)).thenReturn(BOX);
        when(random.nextInt(4)).thenReturn(MISS);
        world = mockStatic(World.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable box = play.npc(call.getArgument(0));
            Lives.begin(box);
            boxes.add(box);
            return box;
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(
                new Q00501_ProofOfClanAlliance(quests, bag, spawns, ScriptPlay.timers(), speech, ai, casting));
        leader = player(11, clan);
        member = player(12, clan);
        when(clan.getLevel()).thenReturn(3);
        when(clan.getLeaderPlayer()).thenReturn(leader);
        when(leader.isClanLeader()).thenReturn(true);
        athrea = play.npc(ATHREA);
    }

    @AfterEach
    void tearDown() {
        play.close();
        world.close();
        clock.close();
    }

    private Player player(int handle, Clan of) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.getClan()).thenReturn(of);
        when(player.getLevel()).thenReturn(40);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        world.when(() -> World.getPlayer(handle)).thenReturn(player);
        return player;
    }

    @ParameterizedTest(name = "a clan of level {0}")
    @CsvSource({"2, 30756-01.html", "3, 30756-04.html", "4, 30756-02.html"})
    void kristof_shouldAskForAClanOfLevel3(int level, String page) {
        when(clan.getLevel()).thenReturn(level);

        play.talk(leader, KRISTOF);
        play.talk(member, KRISTOF);

        assertThat(play.pagesOf(leader)).containsExactly(page);
        assertThat(play.pagesOf(member)).containsExactly("30756-05.html");
    }

    @Test
    void witch_shouldSendTheLeaderForThreeSymbols() {
        play.click(leader, KRISTOF, "30756-06.html");
        play.click(leader, KRISTOF, "30756-08.html");
        play.click(leader, KRISTOF, "30756-07.html");
        play.talk(leader, KRISTOF);
        play.talk(leader, KALIS);
        play.click(leader, KALIS, "30759-02.html");
        play.click(leader, KALIS, "30759-04.html");
        play.click(leader, KALIS, "30759-03.html");
        play.click(leader, KALIS, "30759-03.html");
        assertThat(step()).isEqualTo(2);
        bag.with(SYMBOL, 2);
        play.talk(leader, KALIS);
        play.click(leader, KALIS, "30759-07.html");
        assertThat(step()).isEqualTo(2);
        bag.with(SYMBOL, 1);
        play.talk(leader, KALIS);
        play.click(leader, KALIS, "30759-07.html");
        play.click(leader, KALIS, "30759-07.html");

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "30756-06.html",
                        "30756-08.html",
                        "30756-07.html",
                        "30756-10.html",
                        "30759-01.html",
                        "30759-02.html",
                        "30759-04.html",
                        "30759-03.html",
                        "30759-05.html",
                        NOTHING_HERE,
                        "30759-06.html",
                        "30759-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(RECIPE, 1L));
        assertThat(step()).isEqualTo(3);
        verify(casting).cast(any(), eq(leader), hasId(POISON));
    }

    @ParameterizedTest(name = "the leader at step {0}, a member of level {1}")
    @CsvSource({
        "1, 40, 30757-06.html, 30757-06.html",
        "2, 39, 30757-02.html, 30757-01a.html",
        "2, 40, 30757-01.html, 30757-01a.html",
        "3, 40, 30757-06.html, 30757-06.html"
    })
    void statue_shouldAskMembers_whileTheLeaderNeedsSymbols(int step, int level, String page, String toTheLeader) {
        play.startQuest(leader, NAME, step);
        when(member.getLevel()).thenReturn(level);
        final Player stranger = player(31, null);

        play.talk(member, STATUE);
        play.talk(leader, STATUE);
        play.talk(stranger, STATUE);
        play.click(stranger, STATUE, "30757-04.html");
        play.click(leader, STATUE, "30757-04.html");

        assertThat(play.pagesOf(member)).containsExactly(page);
        assertThat(play.pagesOf(leader)).containsExactly(toTheLeader, toTheLeader);
        assertThat(play.pagesOf(stranger)).containsExactly("30757-06.html", "30757-06.html");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void fourOfTen_shouldBeBelievedAtOnce() {
        callForSacrifice();
        when(random.nextInt(10)).thenReturn(BELIEVED);

        play.click(member, STATUE, "30757-04.html");
        play.click(member, STATUE, "30757-04.html");
        play.talk(member, STATUE);

        assertThat(play.pagesOf(member)).containsExactly("30757-04.html", "30757-01b.html", "30757-01b.html");
        assertThat(bag.content()).isEqualTo(Map.of(SYMBOL, 1L));
        verify(casting, never()).cast(any(), any(), any());
    }

    @Test
    void theOthers_shouldBeDeadFourSecondsLater() {
        callForSacrifice();
        when(random.nextInt(10)).thenReturn(HAS_TO_DIE);

        play.click(member, STATUE, "30757-04.html");
        play.click(member, STATUE, "30757-04.html");
        verify(casting, times(2)).cast(any(), eq(member), hasId(DEATH));
        when(member.isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(3));
        assertThat(bag.content()).isEmpty();
        play.pass(Duration.ofSeconds(1));

        assertThat(play.pagesOf(member)).containsExactly("30757-03.html", "30757-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(SYMBOL, 1L));
    }

    @Test
    void whoSurvives_shouldTryAgain() {
        callForSacrifice();
        when(random.nextInt(10)).thenReturn(HAS_TO_DIE);
        play.click(member, STATUE, "30757-04.html");
        play.pass(Duration.ofSeconds(4));
        assertThat(bag.content()).isEmpty();

        play.talk(member, STATUE);
        play.click(member, STATUE, "30757-04.html");
        when(member.isDead()).thenReturn(true);
        when(clan.getLeaderPlayer()).thenReturn(null);
        play.pass(Duration.ofSeconds(4));

        assertThat(play.pagesOf(member)).containsExactly("30757-03.html", "30757-01.html", "30757-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(SYMBOL, 1L));
    }

    @Test
    void offering_shouldBeMadeOnce_alsoForALeaderFromBeforeTheCallsHadNumbers() {
        play.startQuest(leader, NAME, 2);
        when(random.nextInt(10)).thenReturn(BELIEVED);

        play.click(member, STATUE, "30757-04.html");
        play.click(member, STATUE, "30757-04.html");

        assertThat(play.pagesOf(member)).containsExactly("30757-04.html", "30757-01b.html");
        assertThat(bag.content()).isEqualTo(Map.of(SYMBOL, 1L));
    }

    @Test
    void secondTry_shouldAskTheSameMemberAgain() {
        callForSacrifice();
        when(random.nextInt(10)).thenReturn(BELIEVED);
        play.click(member, STATUE, "30757-04.html");
        bag.with(SYMBOL, 2);
        play.click(leader, KALIS, "30759-07.html");
        play.talk(leader, KALIS);
        assertThat(step()).isEqualTo(1);
        assertThat(bag.content()).isEmpty();
        play.talk(leader, KALIS);

        play.click(leader, KALIS, "30759-03.html");
        play.talk(member, STATUE);
        play.click(member, STATUE, "30757-04.html");
        play.talk(member, STATUE);

        assertThat(play.pagesOf(leader))
                .containsExactly("30759-03.html", "30759-07.html", "30759-09.html", "30759-01.html", "30759-03.html");
        assertThat(play.pagesOf(member))
                .containsExactly("30757-04.html", "30757-01.html", "30757-04.html", "30757-01b.html");
        assertThat(bag.content()).isEqualTo(Map.of(SYMBOL, 1L));
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"20576, 3834", "20644, 3832", "20685, 3833"})
    void herb_shouldComeFromItsMonster_whileTheLeaderIsPoisoned(int monster, int herb) {
        play.startQuest(leader, NAME, 2);
        play.kill(member, monster);
        play.kill(player(31, null), monster);
        assertThat(bag.content()).isEmpty();
        play.startQuest(leader, NAME, 3);

        play.kill(member, monster);
        play.kill(leader, monster);

        assertThat(bag.content()).isEqualTo(Map.of(herb, 2L));
        assertThat(bag.chanceOf(herb)).isEqualTo(0.1);
        verifyCollected(member, herb);
        verifyCollected(leader, herb);
    }

    @Test
    void herb_shouldGoToTheClanInTheParty() {
        play.startQuest(leader, NAME, 3);
        final Player stranger = player(31, null);
        final Party party = mock(Party.class);
        when(stranger.getParty()).thenReturn(party);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(stranger, member)))
                .when(party)
                .collectMembers(any());

        play.kill(stranger, 20576);

        verify(random).nextInt(1);
        verifyCollected(member, OEL_MAHUM);
    }

    @Test
    void whoBreaksAllBoxes_shouldWinWithTheLastFour() {
        play.startQuest(leader, NAME, 3);
        play.talk(member, athrea);
        play.click(member, athrea, "30758-02.html");
        play.click(member, athrea, "30758-04.html");
        play.click(member, athrea, "30758-03.html");
        assertThat(boxes).hasSize(16);
        verify(random, times(16)).nextInt(27173, 27178);
        verify(ai, times(16)).pause(any());

        breakBoxes(0, 12);
        verify(speech, never()).say(any(), any());
        breakBoxes(12, 16);
        for (Attackable box : boxes.subList(12, 16)) {
            verify(speech).say(box, NpcStringId.BINGO);
        }
        play.talk(member, athrea);
        play.talk(member, athrea);
        play.click(member, athrea, "30758-07.html");
        play.click(member, athrea, "30758-03.html");

        assertThat(play.pagesOf(member))
                .containsExactly(
                        "30758-01.html",
                        "30758-02.html",
                        "30758-04.html",
                        "30758-03.html",
                        "30758-08.html",
                        "30758-09.html",
                        "30758-09.html",
                        "30758-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(BLOOD, 1L));
    }

    @Test
    void oneOfFour_shouldBeAHit_untilTheFourth() {
        play.startQuest(leader, NAME, 3);
        play.click(leader, athrea, "30758-03.html");
        when(random.nextInt(4)).thenReturn(HIT);

        breakBoxes(0, 3);
        play.talk(leader, athrea);
        breakBoxes(3, 6);
        play.talk(leader, athrea);

        verify(speech, times(4)).say(any(), eq(NpcStringId.BINGO));
        assertThat(play.pagesOf(leader)).containsExactly("30758-03.html", "30758-05.html", "30758-08.html");
    }

    /** With hits before, the sure ones come later. */
    @ParameterizedTest(name = "after {0} hits the box {1} is the first sure one")
    @CsvSource({"1, 14", "2, 15", "3, 16"})
    void sureHits_shouldBeAsManyAsAreMissing(int hits, int firstSure) {
        play.startQuest(leader, NAME, 3);
        play.click(member, athrea, "30758-03.html");
        when(random.nextInt(4)).thenReturn(HIT);
        breakBoxes(0, hits);
        when(random.nextInt(4)).thenReturn(MISS);

        breakBoxes(hits, firstSure - 1);
        verify(speech, times(hits)).say(any(), eq(NpcStringId.BINGO));
        breakBoxes(firstSure - 1, firstSure);

        verify(speech, times(hits + 1)).say(any(), eq(NpcStringId.BINGO));
    }

    @Test
    void lostGame_shouldBePlayedAgain_forItsPrice() {
        play.startQuest(leader, NAME, 3);
        bag.with(ADENA, 9_999);
        play.click(member, athrea, "30758-03.html");
        breakBoxes(0, 1);
        when(boxes.get(1).isDead()).thenReturn(true);
        play.pass(Duration.ofMinutes(5).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns, times(14)).despawn(any());

        play.talk(member, athrea);
        play.click(member, athrea, "30758-03.html");
        play.click(member, athrea, "30758-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 9_999L));
        bag.with(ADENA, 10_001);
        play.click(member, athrea, "30758-07.html");
        play.click(member, athrea, "30758-07.html");
        play.talk(member, athrea);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 10_000L));
        play.click(member, athrea, "30758-03.html");
        assertThat(boxes).hasSize(32);
        breakBoxes(16, 32);
        play.talk(member, athrea);

        assertThat(play.pagesOf(member))
                .containsExactly(
                        "30758-03.html",
                        "30758-05.html",
                        "30758-05.html",
                        "30758-06.html",
                        "30758-07.html",
                        "30758-07.html",
                        "30758-07.html",
                        "30758-03.html",
                        "30758-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 10_000L, BLOOD, 1L));
    }

    @Test
    void fourBoxes_shouldKeepTheNextGameWaiting_withoutPayment() {
        play.startQuest(leader, NAME, 3);
        bag.with(ADENA, 10_000);
        play.click(member, athrea, "30758-03.html");
        final Clan others = mock(Clan.class);
        final Player rival = player(21, others);
        when(others.getLeaderPlayer()).thenReturn(rival);
        play.startQuest(rival, NAME, 3);
        breakBoxes(0, 12);

        play.click(rival, athrea, "30758-03.html");
        play.click(member, athrea, "30758-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 10_000L));
        breakBoxes(12, 13);
        play.click(rival, athrea, "30758-03.html");
        assertThat(boxes).hasSize(32);
        breakBoxes(13, 16);
        play.talk(member, athrea);
        play.talk(rival, athrea);

        assertThat(play.pagesOf(rival)).containsExactly("30758-03a.html", "30758-03.html", "30758-05.html");
        assertThat(play.pagesOf(member)).containsExactly("30758-03.html", "30758-03a.html", "30758-08.html");
    }

    @Test
    void boxesOfTheLastGame_shouldNotCountInTheNext() {
        play.startQuest(leader, NAME, 3);
        bag.with(ADENA, 10_000);
        play.click(member, athrea, "30758-03.html");
        breakBoxes(0, 13);
        verify(speech).say(any(), eq(NpcStringId.BINGO));
        play.click(member, athrea, "30758-07.html");
        play.click(member, athrea, "30758-03.html");

        breakBoxes(13, 16);

        verify(speech).say(any(), eq(NpcStringId.BINGO));
    }

    @Test
    void game_shouldGoOn_whenTheLeaderComesBack_orAStrangerBreaksABox() {
        play.startQuest(leader, NAME, 3);
        play.click(member, athrea, "30758-03.html");
        breakBoxes(0, 11);
        world.when(() -> World.getPlayer(11)).thenReturn(null);
        breakBoxes(11, 12);
        world.when(() -> World.getPlayer(11)).thenReturn(leader);

        when(boxes.get(12).isDead()).thenReturn(true);
        play.kill(player(31, null), boxes.get(12));
        breakBoxes(13, 16);
        play.talk(member, athrea);

        verify(speech, times(4)).say(any(), eq(NpcStringId.BINGO));
        assertThat(play.pagesOf(member)).containsExactly("30758-03.html", "30758-08.html");
    }

    @Test
    void athrea_shouldHaveNothing_whileTheLeaderIsAwayOrElsewhere() {
        final Player stranger = player(31, null);
        play.talk(stranger, athrea);
        play.startQuest(leader, NAME, 2);
        play.talk(member, athrea);
        play.click(member, athrea, "30758-03.html");
        play.startQuest(leader, NAME, 3);
        when(clan.getLeaderPlayer()).thenReturn(null);
        play.talk(member, athrea);
        play.click(member, athrea, "30758-07.html");

        assertThat(play.pagesOf(stranger)).containsExactly(NOTHING_HERE);
        assertThat(play.pagesOf(member)).containsExactly(NOTHING_HERE, NOTHING_HERE, NOTHING_HERE, NOTHING_HERE);
        assertThat(boxes).isEmpty();
    }

    @ParameterizedTest(name = "without the ingredient {0}")
    @ValueSource(ints = {HARIT, VANOR, OEL_MAHUM, BLOOD})
    void antidote_shouldNeedEveryIngredient(int missing) {
        play.startQuest(leader, NAME, 3);
        when(casting.levelOn(leader, POISON)).thenReturn(1);
        bag.with(RECIPE, 1).with(HARIT, 2).with(VANOR, 1).with(OEL_MAHUM, 1).with(BLOOD, 1);
        play.talk(leader, KALIS);
        assertThat(step()).as("before the game is won").isEqualTo(3);
        play.click(leader, athrea, "30758-03.html");
        breakBoxes(0, 16);
        play.talk(leader, athrea);
        final long held = bag.count(leader, missing);
        bag.takeAll(leader, missing);

        play.talk(leader, KALIS);
        assertThat(bag.content()).hasSize(4);
        bag.with(missing, held);
        play.talk(leader, KALIS);
        play.talk(leader, KALIS);

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "30759-10.html",
                        "30758-03.html",
                        "30758-08.html",
                        "30759-10.html",
                        "30759-08.html",
                        "30759-11.html");
        assertThat(bag.content()).isEqualTo(Map.of(VOUCHER, 1L, POTION, 1L));
        assertThat(step()).isEqualTo(4);
    }

    @Test
    void whoIsNoLongerPoisoned_shouldBeginAgain() {
        play.startQuest(leader, NAME, 3);
        bag.with(RECIPE, 1).with(HARIT, 1).with(VANOR, 1).with(OEL_MAHUM, 1).with(BLOOD, 1);

        play.talk(leader, KALIS);
        play.talk(leader, KALIS);

        assertThat(play.pagesOf(leader)).containsExactly("30759-09.html", "30759-01.html");
        assertThat(bag.content()).doesNotContainKey(RECIPE).hasSize(4);
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void kristof_shouldPayForTheVoucherOnce() {
        play.startQuest(leader, NAME, 4);
        play.talk(leader, KRISTOF);
        assertThat(step()).isEqualTo(4);
        play.talk(leader, KALIS);
        play.talk(leader, KALIS);
        assertThat(bag.content()).isEqualTo(Map.of(VOUCHER, 1L));

        play.talk(leader, KRISTOF);
        play.talk(leader, KRISTOF);

        assertThat(play.pagesOf(leader))
                .containsExactly("30756-10.html", "30759-11.html", "30759-11.html", "30756-09.html", "30756-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(MANIFESTO, 1L));
        verify(quests).rewardExperience(leader, 0, 120_000);
    }

    @Test
    void witch_shouldSendMembersForTheirLeader() {
        play.talk(member, KALIS);
        play.startQuest(leader, NAME, 1);
        play.talk(member, KALIS);

        assertThat(play.pagesOf(member)).containsExactly(NOTHING_HERE, "30759-12.html");
    }

    /** Begun before a call had a number. */
    @Test
    void offering_shouldBePossible_withoutANumberOfTheCall() {
        play.startQuest(leader, NAME, 2);
        when(random.nextInt(10)).thenReturn(BELIEVED);

        play.talk(member, STATUE);
        play.click(member, STATUE, "30757-04.html");

        assertThat(play.pagesOf(member)).containsExactly("30757-01.html", "30757-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(SYMBOL, 1L));
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken)
                .containsExactlyInAnyOrder(RECIPE, VOUCHER, HARIT, VANOR, OEL_MAHUM, BLOOD, ATHREAS_COIN, SYMBOL);
    }

    private void callForSacrifice() {
        play.startQuest(leader, NAME, 1);
        play.click(leader, KALIS, "30759-03.html");
    }

    private void breakBoxes(int from, int to) {
        for (Attackable box : List.copyOf(boxes.subList(from, to))) {
            when(box.isDead()).thenReturn(true);
            play.kill(member, box);
        }
    }

    private void verifyCollected(Player by, int item) {
        verify(bag).collect(eq(by), any(), eq(item), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    private static SkillHolder hasId(int skillId) {
        return argThat(skill -> skill.getSkillId() == skillId);
    }

    private int step() {
        return play.stepOf(leader, NAME);
    }
}
