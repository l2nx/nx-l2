/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.Q00350_EnhanceYourWeapon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.AbsorbCrystalType;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.LevelingSoulCrystalInfo;
import app.l2nx.highfive.item.SoulCrystal;
import app.l2nx.highfive.item.SoulCrystals;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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
class Q00350_EnhanceYourWeaponTest {
    private static final String NAME = "Q00350_EnhanceYourWeapon";
    private static final int JUREK = 30115;
    private static final int SKILL = 2096;

    private static final int RED_0 = 4629;
    private static final int RED_1 = 4630;
    private static final int RED_2 = 4631;
    private static final int RED_3 = 4632;
    private static final int RED_10 = 4639;
    private static final int GREEN_0 = 4640;
    private static final int BLUE_0 = 4651;
    private static final int RED_11 = 5577;
    private static final int RED_12 = 5580;
    private static final int RED_17 = 15541;
    private static final int RED_18 = 15826;

    /** A soul for the stages 0 and 1 with 9 percent, for who has applied the crystal. */
    private static final int TIMAK_ORC = 20583;
    /** For the stages 10 and 11, one of the party, 5 percent. */
    private static final int BOSS_FOR_ONE = 25540;
    /** For the stages 10 and 11, the whole party, 50 percent. */
    private static final int BOSS_FOR_ALL = 29028;
    /** For the stages 10 and 11, one after the other of the party, 50 percent. */
    private static final int BOSS_FOR_SOME = 29045;

    private static final int WITHOUT_A_SOUL = 20001;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bags bags = new Bags();
    private final Parties parties = mock(Parties.class);
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    /** One bag for each player. */
    private static final class Bags extends Items {
        private final Map<Player, Bag> bags = new HashMap<>();

        private Bag of(Player player) {
            return bags.computeIfAbsent(player, _ -> new Bag());
        }

        @Override
        public long count(Player player, int itemId) {
            return of(player).count(player, itemId);
        }

        @Override
        public boolean has(Player player, int itemId) {
            return of(player).has(player, itemId);
        }

        @Override
        public Item give(Player player, int itemId, long count) {
            return of(player).give(player, itemId, count);
        }

        @Override
        public Exchanged exchange(Player player, List<ItemHolder> cost, List<ItemHolder> goods) {
            return of(player).exchange(player, cost, goods);
        }
    }

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(parties.partyOf(any())).thenAnswer(call -> List.of(call.<Player>getArgument(0)));
        play = new ScriptPlay(new Q00350_EnhanceYourWeapon(new Quests(), bags, parties, soulCrystals()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0} at level {1}")
    @CsvSource({
        "30115, 39, -lvl.htm, -lvl.htm",
        "30115, 40, -01.htm, -04.htm",
        "30194, 39, -lvl.htm, -lvl.htm",
        "30194, 40, -01.htm, -04.htm",
        "30856, 39, -lvl.htm, -lvl.htm",
        "30856, 40, -01.htm, -04.htm"
    })
    void giver_shouldAskForLevel40(int giver, int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, giver);
        play.click(player, giver, giver + "-04.htm");

        assertThat(play.pagesOf(player)).containsExactly(giver + offer, giver + answer);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {30115, 30194, 30856})
    void giver_shouldLeadFromTheOfferToACrystal_pageByPage(int giver) {
        when(player.getLevel()).thenReturn(40);

        play.talk(player, giver);
        final List<String> pages = Stream.of("02", "04", "05", "06", "07", "08", "09")
                .map(page -> giver + "-" + page + ".htm")
                .toList();
        pages.forEach(page -> play.click(player, giver, page));

        assertThat(play.pagesOf(player)).startsWith(giver + "-01.htm").endsWith(pages.toArray(String[]::new));
        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
    }

    @Test
    void giver_shouldTellWhereTheSoulsAre_toWhoHasACrystal() {
        started(player, RED_0);

        play.talk(player, JUREK);
        IntStream.rangeClosed(12, 20).forEach(page -> play.click(player, JUREK, "30115-" + page + ".htm"));

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30115-03.htm",
                        "30115-12.htm",
                        "30115-13.htm",
                        "30115-14.htm",
                        "30115-15.htm",
                        "30115-16.htm",
                        "30115-17.htm",
                        "30115-18.htm",
                        "30115-19.htm",
                        "30115-20.htm");
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        "30115, 09, 4629",
        "30115, 10, 4640",
        "30115, 11, 4651",
        "30194, 09, 4629",
        "30194, 10, 4640",
        "30194, 11, 4651",
        "30856, 09, 4629",
        "30856, 10, 4640",
        "30856, 11, 4651"
    })
    void crystal_shouldBeGivenOnce_inTheColorOfTheChoice(int giver, String choice, int crystal) {
        started(player);

        play.talk(player, giver);
        play.click(player, giver, giver + "-" + choice + ".htm");
        play.click(player, giver, giver + "-" + choice + ".htm");
        play.click(player, giver, giver + "-09.htm");

        assertThat(play.pagesOf(player))
                .containsExactly(giver + "-21.htm", giver + "-" + choice + ".htm", "noquest.htm", "noquest.htm");
        assertThat(content(player)).isEqualTo(Map.of(crystal, 1L));
    }

    @ParameterizedTest(name = "with the crystal {0}")
    @ValueSource(ints = {RED_0, RED_10, RED_11, RED_18, 4662, 4663, 4664})
    void crystal_shouldNotBeGiven_toWhoHasOneOfAnyStage(int held) {
        started(player, held);

        play.talk(player, JUREK);
        play.click(player, JUREK, "30115-10.htm");

        assertThat(play.pagesOf(player)).containsExactly("30115-03.htm", "noquest.htm");
        assertThat(content(player)).isEqualTo(Map.of(held, 1L));
    }

    @Test
    void crystal_shouldNotBeGiven_withoutTheQuest() {
        play.click(player, JUREK, "30115-09.htm");

        assertThat(content(player)).isEmpty();
    }

    @Test
    void quitting_shouldTakeNothing_andLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(40);
        started(player);
        final Attackable jurek = play.npc(JUREK);
        when(jurek.getName()).thenReturn("Jurek");
        play.write("exit.htm", "Goodbye from %npcname%");

        play.talk(player, jurek);
        play.click(player, jurek, "exit.htm");
        play.talk(player, jurek);
        play.click(player, jurek, "30115-04.htm");

        assertThat(play.pagesOf(player))
                .containsExactly("30115-21.htm", "Goodbye from Jurek", "30115-01.htm", "30115-04.htm");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"0, 4630", "9, 4630", "10, 4629", "99, 4629"})
    void crystal_shouldGrow_withTheChanceOfTheMonster(int draw, int crystal) {
        started(player, RED_0);
        when(random.nextInt(100)).thenReturn(draw);

        killTouched(player, TIMAK_ORC);

        assertThat(content(player)).isEqualTo(Map.of(crystal, 1L));
        verify(player)
                .tell(
                        crystal == RED_1
                                ? MessageKey.THE_SOUL_CRYSTAL_SUCCEEDED_IN_ABSORBING_A_SOUL
                                : MessageKey.THE_SOUL_CRYSTAL_WAS_NOT_ABLE_TO_ABSORB_THE_SOUL);
    }

    @Test
    void crystal_shouldGrowStageByStage_untilTheMonsterIsTooWeakForIt() {
        started(player, RED_0);

        killTouched(player, TIMAK_ORC);
        assertThat(content(player)).isEqualTo(Map.of(RED_1, 1L));
        killTouched(player, TIMAK_ORC);
        assertThat(content(player)).isEqualTo(Map.of(RED_2, 1L));
        killTouched(player, TIMAK_ORC);

        assertThat(content(player)).isEqualTo(Map.of(RED_2, 1L));
        verify(player).tell(MessageKey.THE_SOUL_CRYSTAL_IS_REFUSING_TO_ABSORB_THE_SOUL);
    }

    @ParameterizedTest(name = "beside it {0}")
    @ValueSource(ints = {RED_0, GREEN_0, BLUE_0, RED_10})
    void crystal_shouldNotGrow_besideAnotherOne(int other) {
        started(player, RED_0);
        bags.of(player).with(other, 1);
        final Map<Integer, Long> held = content(player);

        killTouched(player, TIMAK_ORC);

        assertThat(content(player)).isEqualTo(held);
        verify(player, never()).tell(any(MessageKey.class));
    }

    @Test
    void crystal_shouldNotGrow_withoutTheQuest() {
        bags.of(player).with(RED_0, 1);

        killTouched(player, TIMAK_ORC);

        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
    }

    @ParameterizedTest(name = "{0} of 1000 left at the touch")
    @CsvSource({"500, 4630", "501, 4629"})
    void touch_shouldCount_fromHalfOfTheHealthOn(double health, int crystal) {
        started(player, RED_0);
        final Attackable orc = monster(TIMAK_ORC, health);

        play.cast(player, orc, skill(SKILL));
        play.kill(player, orc);

        assertThat(content(player)).isEqualTo(Map.of(crystal, 1L));
    }

    @Test
    void touch_shouldCountAnew_withEachCast() {
        started(player, RED_0);
        final Attackable orc = monster(TIMAK_ORC, 900);

        play.cast(player, orc, skill(SKILL));
        when(orc.getCurrentHp()).thenReturn(100.0);
        play.cast(player, orc, skill(SKILL));
        play.kill(player, orc);

        assertThat(content(player)).isEqualTo(Map.of(RED_1, 1L));
    }

    @Test
    void crystal_shouldNotGrow_whenItWasNotApplied() {
        started(player, RED_0);

        play.kill(player, monster(TIMAK_ORC, 100));

        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
    }

    @Test
    void monster_shouldTakeNoNote_whenTheCrystalIsAppliedToAnother() {
        started(player, RED_0);
        final Attackable witness = monster(TIMAK_ORC, 100);
        final Attackable target = monster(TIMAK_ORC, 100);

        play.castBeside(player, witness, target, skill(SKILL));
        play.kill(player, witness);

        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
    }

    @Test
    void monster_shouldTakeNoNote_ofAnotherSkill() {
        started(player, RED_0);
        final Attackable orc = monster(TIMAK_ORC, 100);

        play.cast(player, orc, skill(SKILL + 1));
        play.kill(player, orc);

        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
    }

    @Test
    void monster_shouldTakeNoNote_whenItIsDead() {
        started(player, RED_0);
        final Attackable orc = monster(TIMAK_ORC, 0);
        when(orc.isDead()).thenReturn(true);

        play.cast(player, orc, skill(SKILL));
        play.kill(player, orc);

        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
    }

    @Test
    void monster_shouldTakeNoNote_ofADeadPlayer() {
        started(player, RED_0);
        final Attackable orc = monster(TIMAK_ORC, 100);
        when(player.isDead()).thenReturn(true);

        play.cast(player, orc, skill(SKILL));
        play.kill(player, orc);

        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
    }

    @Test
    void monsterWithoutASoul_shouldChangeNothing() {
        started(player, RED_0);
        final Attackable other = monster(WITHOUT_A_SOUL, 100);

        play.cast(player, other, skill(SKILL));
        play.kill(player, other);

        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
        verify(player, never()).tell(any(MessageKey.class));
    }

    @Test
    void lastHit_shouldFeedOnlyWhoStruckLast_andHasAppliedTheCrystal() {
        final Player friend = player(12);
        started(player, RED_0);
        started(friend, RED_0);
        together(player, friend);

        final Attackable touchedByTheFriend = monster(TIMAK_ORC, 100);
        play.cast(friend, touchedByTheFriend, skill(SKILL));
        play.kill(player, touchedByTheFriend);
        assertThat(content(player)).isEqualTo(Map.of(RED_0, 1L));
        assertThat(content(friend)).isEqualTo(Map.of(RED_0, 1L));
        killTouched(player, TIMAK_ORC);

        assertThat(content(player)).isEqualTo(Map.of(RED_1, 1L));
        assertThat(content(friend)).isEqualTo(Map.of(RED_0, 1L));
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"5, 5577", "6, 4639"})
    void bossForOne_shouldFeedWhoIsAlone_withoutATouch(int draw, int crystal) {
        started(player, RED_10);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, monster(BOSS_FOR_ONE, 0));

        assertThat(content(player)).isEqualTo(Map.of(crystal, 1L));
    }

    @ParameterizedTest(name = "the member {0} is drawn")
    @CsvSource({"0, 5577, 4639", "1, 4639, 5577", "2, 4639, 4639"})
    void bossForOne_shouldFeedTheDrawnMember_whoeverHasACrystal(int drawn, int ofTheKiller, int ofTheFriend) {
        final Player friend = player(12);
        final Player withoutACrystal = player(13);
        started(player, RED_10);
        started(friend, RED_10);
        started(withoutACrystal);
        together(player, friend, withoutACrystal);
        when(random.nextInt(3)).thenReturn(drawn);

        play.kill(player, monster(BOSS_FOR_ONE, 0));

        assertThat(content(player)).isEqualTo(Map.of(ofTheKiller, 1L));
        assertThat(content(friend)).isEqualTo(Map.of(ofTheFriend, 1L));
        assertThat(content(withoutACrystal)).isEmpty();
    }

    @Test
    void bossForAll_shouldFeedEveryMember_byTheStageOfTheirCrystal() {
        final Player second = player(12);
        final Player tooLow = player(13);
        final Player withTwo = player(14);
        started(player, RED_10);
        started(second, RED_11);
        started(tooLow, RED_2);
        started(withTwo, RED_10);
        bags.of(withTwo).with(RED_11, 1);
        together(player, second, tooLow, withTwo);

        play.kill(player, monster(BOSS_FOR_ALL, 0));

        assertThat(content(player)).isEqualTo(Map.of(RED_11, 1L));
        assertThat(content(second)).isEqualTo(Map.of(RED_12, 1L));
        assertThat(content(tooLow)).isEqualTo(Map.of(RED_2, 1L));
        verify(tooLow).tell(MessageKey.THE_SOUL_CRYSTAL_IS_REFUSING_TO_ABSORB_THE_SOUL);
        assertThat(content(withTwo)).isEqualTo(Map.of(RED_10, 1L, RED_11, 1L));
    }

    /** The killer needs no quest for the others. */
    @Test
    void bossForAll_shouldFeedTheParty_ofAKillerWithoutTheQuest() {
        final Player friend = player(12);
        bags.of(player).with(RED_10, 1);
        started(friend, RED_10);
        together(player, friend);

        play.kill(player, monster(BOSS_FOR_ALL, 0));

        assertThat(content(player)).isEqualTo(Map.of(RED_10, 1L));
        assertThat(content(friend)).isEqualTo(Map.of(RED_11, 1L));
    }

    @Test
    void bossForAll_shouldPassOver_whoIsFarAwayOrHasLeft() {
        final Player farAway = player(12);
        final Player gone = player(13);
        started(player, RED_10);
        started(farAway, RED_10);
        started(gone, RED_10);
        when(farAway.getX()).thenReturn(100_000);
        when(gone.isOnline()).thenReturn(false);
        together(player, farAway, gone);

        play.kill(player, monster(BOSS_FOR_ALL, 0));

        assertThat(content(player)).isEqualTo(Map.of(RED_11, 1L));
        assertThat(content(farAway)).isEqualTo(Map.of(RED_10, 1L));
        assertThat(content(gone)).isEqualTo(Map.of(RED_10, 1L));
    }

    @ParameterizedTest(name = "a crystal {0}")
    @ValueSource(ints = {RED_0, RED_2, RED_17})
    void bossForAll_shouldSayNothing_whenItHasASoulForNobody(int crystal) {
        started(player, crystal);

        play.kill(player, monster(BOSS_FOR_ALL, 0));

        assertThat(content(player)).isEqualTo(Map.of(crystal, 1L));
        verify(player, never()).tell(any(MessageKey.class));
    }

    /** One more member with 33 percent, again and again, and then the crystal of each grows with 50. */
    @ParameterizedTest(name = "draws of {0}")
    @CsvSource({"33, 0", "32 33 50, 1", "32 33 51, 0", "32 32 50 50, 2", "32 32 51 50, 1"})
    void bossForSome_shouldFeedAsManyAsTheDiceSay(String dice, int fed) {
        final Player friend = player(12);
        started(player, RED_10);
        started(friend, RED_10);
        together(player, friend);
        final Integer[] draws = Stream.of(dice.split(" ")).map(Integer::valueOf).toArray(Integer[]::new);
        when(random.nextInt(100)).thenReturn(draws[0], Arrays.copyOfRange(draws, 1, draws.length));

        play.kill(player, monster(BOSS_FOR_SOME, 0));

        assertThat(Stream.of(player, friend)
                        .filter(member -> bags.has(member, RED_11))
                        .count())
                .isEqualTo(fed);
    }

    private static SoulCrystals soulCrystals() {
        final Map<Integer, Map<Integer, LevelingSoulCrystalInfo>> souls = Map.of(
                TIMAK_ORC,
                Map.of(0, soul(AbsorbCrystalType.LAST_HIT, true, 9), 1, soul(AbsorbCrystalType.LAST_HIT, true, 9)),
                BOSS_FOR_ONE,
                soulsForHighStages(AbsorbCrystalType.PARTY_ONE_RANDOM, 5),
                BOSS_FOR_ALL,
                soulsForHighStages(AbsorbCrystalType.FULL_PARTY, 50),
                BOSS_FOR_SOME,
                soulsForHighStages(AbsorbCrystalType.PARTY_RANDOM, 50));
        final SoulCrystals crystals = mock(SoulCrystals.class);
        when(crystals.all())
                .thenReturn(List.of(
                        crystal(0, RED_0, RED_1),
                        crystal(1, RED_1, RED_2),
                        crystal(2, RED_2, RED_3),
                        crystal(10, RED_10, RED_11),
                        crystal(11, RED_11, RED_12),
                        crystal(17, RED_17, RED_18),
                        crystal(0, GREEN_0, 4641),
                        crystal(0, BLUE_0, 4652)));
        when(crystals.monstersWithASoul()).thenReturn(souls.keySet());
        when(crystals.soulsOf(anyInt())).thenAnswer(call -> souls.getOrDefault(call.<Integer>getArgument(0), Map.of()));
        return crystals;
    }

    private static Map<Integer, LevelingSoulCrystalInfo> soulsForHighStages(AbsorbCrystalType way, int chance) {
        return Map.of(10, soul(way, false, chance), 11, soul(way, false, chance));
    }

    private static LevelingSoulCrystalInfo soul(AbsorbCrystalType way, boolean skillNeeded, int chance) {
        return LevelingSoulCrystalInfo.builder()
                .absorbCrystalType(way)
                .skillNeeded(skillNeeded)
                .chance(chance)
                .build();
    }

    private static SoulCrystal crystal(int stage, int id, int next) {
        return SoulCrystal.builder().level(stage).itemId(id).leveledItemId(next).build();
    }

    private void together(Player... members) {
        when(parties.partyOf(player)).thenReturn(List.of(members));
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void started(Player who, int... crystals) {
        play.startQuest(who, NAME, 1);
        IntStream.of(crystals).forEach(crystal -> bags.of(who).with(crystal, 1));
    }

    private Attackable monster(int id, double health) {
        final Attackable monster = play.npc(id);
        when(monster.getMaxHp()).thenReturn(1_000);
        when(monster.getCurrentHp()).thenReturn(health);
        return monster;
    }

    private void killTouched(Player who, int id) {
        final Attackable monster = monster(id, 100);
        play.cast(who, monster, skill(SKILL));
        play.kill(who, monster);
    }

    private Map<Integer, Long> content(Player who) {
        return bags.of(who).content();
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }
}
