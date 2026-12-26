/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.MonasteryOfSilence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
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
import org.mockito.InOrder;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MonasteryOfSilenceTest {
    private static final int KNIGHT = 18_909;
    private static final int CAPTAIN = 18_910;
    private static final int SCARECROW = 18_912;
    private static final int GUIDE = 22_789;
    private static final int ASCETIC = 22_793;
    private static final int DIVINITY_JUDGE = 22_794;
    private static final SkillHolder LOSS_OF_QUEST = new SkillHolder(6_310, 1);
    private static final SkillHolder SOLINA_BLESS = new SkillHolder(6_313, 1);
    private static final Location PLACE = new Location(120_000, -80_000, -3_000, 500);
    private static final int HITS = 0;
    private static final int MISSES = 99;
    private static final Duration BETWEEN_LOOKS = Duration.ofSeconds(30);
    private static final Duration WATCH = Duration.ofSeconds(20);

    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);

    private int roll = HITS;
    private int line;

    private FixedClockBinding clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void begin() {
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return bound == 100 ? roll : line;
            }
        };
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        play = new ScriptPlay(
                new MonasteryOfSilence(casting, death, neighbours, ai, spawns, speech, ScriptPlay.timers()));
        player = play.player();
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        when(casting.canCast(any(), any())).thenReturn(true);
    }

    @AfterEach
    void end() {
        play.close();
        clock.close();
    }

    @Test
    void scarecrow_shouldNeitherBeHurtNorAct() {
        final Attackable scarecrow = scarecrowBeside();

        verify(death).prevent(scarecrow);
        verify(ai).pause(scarecrow);
    }

    @ParameterizedTest(name = "rolls {0}, fights: {1}: attacks the scarecrow {2} times")
    @CsvSource({"29, false, 1", "30, false, 0", "29, true, 0"})
    void knight_shouldTrainOnTheScarecrow(int rolled, boolean fights, int attacks) {
        final Attackable knight = play.npc(KNIGHT);
        when(knight.isInCombat()).thenReturn(fights);
        final Attackable scarecrow = scarecrowBeside(knight);
        roll = rolled;

        play.pass(BETWEEN_LOOKS.minusSeconds(1));
        verify(ai, never()).attack(any(), any(), anyInt());
        play.pass(Duration.ofSeconds(1));
        verify(ai, times(attacks)).attack(knight, scarecrow, 100);
        play.pass(BETWEEN_LOOKS);
        verify(ai, times(2 * attacks)).attack(knight, scarecrow, 100);
        verifyNoInteractions(speech);
    }

    @ParameterizedTest(name = "rolls {0}, fights: {1}, line {2}: {3}")
    @CsvSource({
        "2, false, 0, PUNISH_ALL_THOSE_WHO_TREAD_FOOTSTEPS_IN_THIS_PLACE",
        "2, false, 1, WE_ARE_THE_SWORD_OF_TRUTH_THE_SWORD_OF_SOLINA",
        "2, false, 2, WE_RAISE_OUR_BLADES_FOR_THE_GLORY_OF_SOLINA",
        "3, false, 0,",
        "2, true, 0,"
    })
    void captain_shouldCryOutAtTheScarecrow(int rolled, boolean fights, int chosen, NpcStringId expected) {
        final Attackable captain = play.npc(CAPTAIN);
        when(captain.isInCombat()).thenReturn(fights);
        scarecrowBeside(captain);
        roll = rolled;
        line = chosen;

        play.pass(BETWEEN_LOOKS);

        if (expected == null) {
            verifyNoInteractions(speech);
        } else {
            verify(speech).say(captain, expected);
        }
        verify(ai, never()).attack(any(), any(), anyInt());
    }

    @Test
    void captain_shouldBeQuiet_forTenSecondsAfterALine() {
        final Attackable captain = play.npc(CAPTAIN);
        scarecrowBeside(captain);
        play.pass(Duration.ofSeconds(9));
        scarecrowBeside(captain);
        play.pass(Duration.ofSeconds(2));
        scarecrowBeside(captain);

        // The clock jumps to the end of each pass, so every look needs a pass of its own.
        play.pass(BETWEEN_LOOKS.minusSeconds(11));
        play.pass(Duration.ofSeconds(9));
        verify(speech, times(1)).say(eq(captain), any());

        play.pass(Duration.ofSeconds(2));
        verify(speech, times(2)).say(eq(captain), any());
    }

    @Test
    void captain_shouldCallAKnight_rightAfterALine() {
        final Attackable captain = weakCaptain();
        scarecrowBeside(captain);
        play.pass(BETWEEN_LOOKS);
        verify(speech).say(eq(captain), any());

        play.attack(player, captain, false);

        verify(spawns).spawn(KNIGHT, PLACE);
    }

    @ParameterizedTest(name = "rolls {0}, {1} of 100 HP, dead: {2}, can bless: {3}: calls {4} knights")
    @CsvSource({
        "19, 49, false, true, 1",
        "19, 49, false, false, 1",
        "20, 49, false, true, 0",
        "19, 50, false, true, 0",
        "19, 0, true, true, 0"
    })
    void captain_shouldCallAKnight_whenStruck(int rolled, double hp, boolean dead, boolean blesses, int knights) {
        final Attackable captain = weakCaptain();
        when(captain.getCurrentHp()).thenReturn(hp);
        when(captain.isDead()).thenReturn(dead);
        when(casting.canCast(captain, SOLINA_BLESS)).thenReturn(blesses);
        final Attackable knight = play.npc(KNIGHT);
        when(spawns.spawn(KNIGHT, PLACE)).thenReturn(knight);
        roll = rolled;

        play.attack(player, captain, false);

        verify(casting, times(blesses ? knights : 0)).cast(captain, captain, SOLINA_BLESS);
        verify(speech, times(knights)).sayInGeneralChat(captain, NpcStringId.FOR_THE_GLORY_OF_SOLINA);
        verify(ai, times(knights)).attack(knight, player);
    }

    @Test
    void captain_shouldCallOneKnightInHisLife_evenIfHeCriesOutLater() {
        final Attackable captain = weakCaptain();
        play.attack(player, captain, false);
        scarecrowBeside(captain);
        play.pass(BETWEEN_LOOKS);
        verify(speech).say(eq(captain), any());

        play.pass(Duration.ofSeconds(11));
        play.attack(player, captain, false);

        verify(spawns, times(1)).spawn(KNIGHT, PLACE);
    }

    @Test
    void captain_shouldCallAgain_whenHeIsAnotherOneOrHasRespawned() {
        final Attackable captain = weakCaptain();
        play.attack(player, captain, false);

        play.attack(player, weakCaptain(), false);
        verify(spawns, times(2)).spawn(KNIGHT, PLACE);

        WorldLoopExtension.runInPass(() -> Lives.end(captain));
        play.attack(player, captain, false);
        verify(spawns, times(3)).spawn(KNIGHT, PLACE);
    }

    @ParameterizedTest(name = "{0} rolls {2}, hates the player most: {3}, can: {4}: casts {1} {6} times")
    @CsvSource({
        "18909, 6311, 9, true, true, false, 1",
        "18909, 6311, 10, true, true, false, 0",
        "18909, 6311, 9, false, true, false, 0",
        "18909, 6311, 9, true, false, false, 0",
        "22789, 6303, 2, true, true, false, 1",
        "22789, 6303, 3, true, true, false, 0",
        "22789, 6303, 2, false, true, false, 0",
        "22789, 6303, 2, true, false, false, 0",
        "22790, 6305, 32, true, true, true, 1",
        "22790, 6305, 33, true, true, true, 0",
        "22790, 6305, 32, false, true, true, 0",
        "22790, 6305, 32, true, false, true, 0"
    })
    void solina_shouldStrikeBack_whenThePlayerItHatesMostStrikes(
            int npcId, int skillId, int rolled, boolean hates, boolean can, boolean onItself, int casts) {
        final Attackable solina = play.npc(npcId);
        final Player enemy = hates ? player : play.player();
        when(ai.enemyOf(solina)).thenReturn(enemy);
        when(casting.canCast(any(), any())).thenReturn(can);
        roll = rolled;

        play.attack(player, solina, false);

        verify(casting, times(casts)).cast(solina, onItself ? solina : player, new SkillHolder(skillId, 1));
        verify(casting, times(casts)).cast(any(), any(), any());
    }

    @Test
    void ascetic_shouldNotWatch_whenItHatesSomebodyElseMore() {
        final Attackable ascetic = play.npc(ASCETIC);
        final Player enemy = play.player();
        when(ai.enemyOf(ascetic)).thenReturn(enemy);

        play.attack(player, ascetic, false);
        play.pass(WATCH);

        verify(casting, never()).cast(any(), any(), any());
    }

    @Test
    void ascetic_shouldWatchOncePerTry() {
        final Attackable ascetic = struckAscetic();
        play.pass(Duration.ofSeconds(10));
        play.attack(player, ascetic, false);
        play.pass(Duration.ofSeconds(10));
        play.pass(Duration.ofSeconds(10));

        verify(casting, times(1)).cast(ascetic, player, LOSS_OF_QUEST);
    }

    @ParameterizedTest(name = "rolls {0}, can: {1}: casts {2} times in two watches")
    @CsvSource({"2, true, 2", "2, false, 1", "3, true, 1"})
    void ascetic_shouldWatchAgain_afterEveryTry(int rolled, boolean can, int casts) {
        final Attackable ascetic = struckAscetic();
        when(casting.canCast(ascetic, LOSS_OF_QUEST)).thenReturn(can);
        roll = rolled;
        play.pass(WATCH.minusSeconds(1));
        verify(casting, never()).cast(any(), any(), any());
        play.pass(Duration.ofSeconds(1));

        when(casting.canCast(ascetic, LOSS_OF_QUEST)).thenReturn(true);
        roll = HITS;
        play.attack(player, ascetic, false);
        play.pass(WATCH);

        verify(casting, times(casts)).cast(ascetic, player, LOSS_OF_QUEST);
    }

    @Test
    void ascetic_shouldWatchTheNextVisitor_whenTheFirstLeavesTheGame() {
        final Attackable ascetic = struckAscetic();
        final Player next = play.player();
        WorldLoopExtension.runInPass(() -> {
            Lives.end(player);
            Lives.begin(next);
        });
        play.pass(WATCH);
        verify(casting, never()).cast(any(), any(), any());

        when(ai.enemyOf(ascetic)).thenReturn(next);
        play.attack(next, ascetic, false);
        play.pass(WATCH);

        verify(casting).cast(ascetic, next, LOSS_OF_QUEST);
    }

    @Test
    void ascetic_shouldWatch_whenItIsAnotherOneOrHasRespawned() {
        final Attackable ascetic = struckAscetic();
        final Attackable other = struckAscetic();
        WorldLoopExtension.runInPass(() -> Lives.end(ascetic));
        play.attack(player, ascetic, false);

        play.pass(WATCH);

        verify(casting, times(1)).cast(ascetic, player, LOSS_OF_QUEST);
        verify(casting, times(1)).cast(other, player, LOSS_OF_QUEST);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {22_789, 22_790, 22_791, 22_793})
    void solina_shouldAttackOnSight_onlyWhoCarriesAWeapon(int npcId) {
        final Attackable solina = play.npc(npcId);
        assertThat(play.attacksOnSight(solina, player)).as("unarmed").isFalse();

        arm();
        assertThat(play.attacksOnSight(solina, player)).as("armed").isTrue();
    }

    @ParameterizedTest(name = "{0} rolls {2}, can: {3}: casts {1} {4} times")
    @CsvSource({
        "22789, 6304, 2, true, 1",
        "22789, 6304, 3, true, 0",
        "22789, 6304, 2, false, 0",
        "22790, 6306, 99, true, 1",
        "22790, 6306, 99, false, 0",
        "22791, 6308, 99, true, 1",
        "22791, 6308, 99, false, 0",
        "22793, 6310, 2, true, 1",
        "22793, 6310, 3, true, 0",
        "22793, 6310, 2, false, 0"
    })
    void solina_shouldAttackAnArmedVisitor(int npcId, int skillId, int rolled, boolean can, int casts) {
        final Attackable solina = play.npc(npcId);
        when(casting.canCast(any(), any())).thenReturn(can);
        arm();
        roll = rolled;

        play.approach(player, solina, false);

        final InOrder order = inOrder(casting, speech, ai);
        order.verify(casting, times(casts)).cast(solina, player, new SkillHolder(skillId, 1));
        order.verify(speech).say(solina, NpcStringId.YOU_CANNOT_CARRY_A_WEAPON_WITHOUT_AUTHORIZATION);
        order.verify(ai).attack(solina, player);
        verify(casting, times(casts)).cast(any(), any(), any());
    }

    @Test
    void solina_shouldAttackThePlayer_whenTheirSummonComesNear() {
        final Attackable guide = play.npc(GUIDE);
        arm();

        play.approach(player, guide, true);

        verify(ai).attack(guide, player);
    }

    @Test
    void solina_shouldSayNothing_whenItFightsAlready() {
        final Attackable guide = play.npc(GUIDE);
        when(guide.isInCombat()).thenReturn(true);
        arm();

        play.approach(player, guide, false);

        verifyNoInteractions(speech);
        verify(ai).attack(guide, player);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {22_789, 22_790, 22_791, 22_793})
    void solina_shouldLetAnUnarmedVisitorPass(int npcId) {
        play.approach(player, play.npc(npcId), false);
        play.pass(WATCH);

        verifyNoInteractions(casting, speech, ai);
    }

    @Test
    void ascetic_shouldWatchAnArmedVisitor() {
        final Attackable ascetic = play.npc(ASCETIC);
        arm();
        roll = MISSES;
        play.approach(player, ascetic, false);
        verify(casting, never()).cast(any(), any(), any());

        roll = HITS;
        play.pass(WATCH);
        verify(casting).cast(ascetic, player, LOSS_OF_QUEST);
    }

    @ParameterizedTest(name = "{0} says {2}")
    @CsvSource({
        "22794, 0, S1_WHY_WOULD_YOU_CHOOSE_THE_PATH_OF_DARKNESS",
        "22795, 1, S1_HOW_DARE_YOU_DEFY_THE_WILL_OF_EINHASAD"
    })
    void divinity_shouldAttackWhoProvokesIt(int npcId, int chosen, NpcStringId expected) {
        final Attackable divinity = play.npc(npcId);
        line = chosen;

        play.cast(player, divinity, skill(true));

        verify(speech).say(divinity, expected, "Player");
        verify(ai).attack(divinity, player);
    }

    @Test
    void divinity_shouldNotCare_whenAnotherOneIsProvokedOrTheSkillProvokesNobody() {
        final Attackable divinity = play.npc(DIVINITY_JUDGE);

        play.castBeside(player, divinity, play.npc(DIVINITY_JUDGE), skill(true));
        play.cast(player, divinity, skill(false));

        verifyNoInteractions(speech, ai);
    }

    private Attackable scarecrowBeside(Npc... others) {
        final Attackable scarecrow = play.npc(SCARECROW);
        when(neighbours.of(scarecrow, 400, KNIGHT, CAPTAIN)).thenReturn(List.of(others));
        play.spawn(scarecrow);
        return scarecrow;
    }

    private Attackable weakCaptain() {
        final Attackable captain = play.npc(CAPTAIN);
        when(captain.getMaxHp()).thenReturn(100);
        when(captain.getCurrentHp()).thenReturn(49.0);
        when(captain.getLocation()).thenReturn(PLACE);
        return captain;
    }

    private Attackable struckAscetic() {
        final Attackable ascetic = play.npc(ASCETIC);
        when(ai.enemyOf(ascetic)).thenReturn(player);
        play.attack(player, ascetic, false);
        return ascetic;
    }

    private void arm() {
        final Item weapon = mock(Item.class);
        when(player.getActiveWeaponInstance()).thenReturn(weapon);
    }

    private static Skill skill(boolean provokes) {
        final Skill skill = mock(Skill.class);
        when(skill.hasEffectType(EffectType.AGGRESSION)).thenReturn(provokes);
        return skill;
    }
}
