/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FreyaSkillsTest {
    private static final int ON_THE_THRONE = 29_177;
    private static final int HERSELF = 29_179;
    private static final int HERSELF_HARD = 29_180;

    private static final int HINDER_STRIDER = 4_258;
    private static final int ICE_BALL = 6_278;
    private static final int SUMMON_SPIRITS = 6_277;
    private static final int ATTACK_NEARBY_RANGE = 6_279;
    private static final int REFLECT_MAGIC = 6_282;
    private static final int MISS = 9_999;

    private record Spell(int skillId, Creature target) {}

    private final Dice dice = new Dice();
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final List<Spell> cast = new ArrayList<>();
    private FixedClockBinding clock;
    private MockedStatic<Mounts> mounts;
    private ScriptPlay play;
    private Player striker;
    private Player hated;

    private static final class Dice implements RandomGenerator {
        /** One for each row that is asked. */
        private final Deque<Integer> rolls = new ArrayDeque<>();

        private boolean forTheStriker;

        @Override
        public int nextInt(int bound) {
            if (bound == 2) {
                return forTheStriker ? 0 : 1;
            }
            assertThat(bound).isEqualTo(10_000);
            return rolls.remove();
        }

        @Override
        public long nextLong() {
            throw new IllegalStateException("No number without a bound");
        }
    }

    private final class Battle implements Script {
        private final FreyaSkills skills = new FreyaSkills(ai, casting);

        @Override
        public void register(ScriptRegistration on) {
            on.npc(ON_THE_THRONE, HERSELF, HERSELF_HARD).attack(skills::answer);
        }
    }

    @BeforeEach
    void setUp() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        mounts = mockStatic(Mounts.class);
        play = new ScriptPlay(new Battle());
        striker = play.player();
        hated = play.player();
        when(ai.enemyOf(any())).thenReturn(hated);
        when(casting.canCast(any(), any())).thenReturn(true);
        doAnswer(call -> {
                    cast.add(new Spell(call.<SkillHolder>getArgument(2).getSkillId(), call.getArgument(1)));
                    when(call.<Attackable>getArgument(0).isCastingNow()).thenReturn(true);
                    return null;
                })
                .when(casting)
                .cast(any(), any(), any());
    }

    @AfterEach
    void tearDown() {
        play.close();
        mounts.close();
        clock.close();
    }

    private void roll(Integer... numbers) {
        dice.rolls.addAll(List.of(numbers));
    }

    private Attackable strike(int shape) {
        final Attackable freya = play.npc(shape);
        play.attack(striker, freya, false);
        return freya;
    }

    @ParameterizedTest(name = "{0} rolls {1} {2} {3} {4}")
    @CsvSource({
        "29177, 3332, , , , 6278",
        "29177, 3333, 799, , , 6277",
        "29177, 3333, 800, 1499, , 6279",
        "29177, 3333, 800, 1500, , ",
        "29179, 3332, , , , 6278",
        "29179, 3333, 1332, , , 6277",
        "29179, 3333, 1333, 1499, , 6279",
        "29179, 3333, 1333, 1500, 1332, 6282",
        "29179, 3333, 1333, 1500, 1333, ",
        "29180, 3333, 1333, 1500, 1332, 6282"
    })
    void answer_shouldBeTheFirstRowWhoseRollHits(
            int shape, Integer first, Integer second, Integer third, Integer fourth, Integer skillId) {
        for (Integer roll : new Integer[] {first, second, third, fourth}) {
            if (roll != null) {
                roll(roll);
            }
        }

        final Attackable freya = strike(shape);

        assertThat(dice.rolls).isEmpty();
        if (skillId == null) {
            assertThat(cast).isEmpty();
        } else {
            final boolean atHer = (skillId == ATTACK_NEARBY_RANGE) || (skillId == REFLECT_MAGIC);
            assertThat(cast).containsExactly(new Spell(skillId, atHer ? freya : hated));
        }
    }

    @ParameterizedTest(name = "the skill {0} at {1}")
    @CsvSource({"6278, 800, 1", "6278, 801, 0", "6277, 800, 1", "6277, 801, 0"})
    void answer_shouldReachTheStrikerOrWhomSheHates_onlyWhenTheyAreNear(int skillId, int distance, int casts) {
        for (Player target : List.of(striker, hated)) {
            cast.clear();
            dice.forTheStriker = target == striker;
            if (skillId == SUMMON_SPIRITS) {
                roll(MISS);
            }
            roll(0);
            final Attackable freya = play.npc(HERSELF);
            when(freya.calculateDistance3D(target)).thenReturn((double) distance);

            play.attack(striker, freya, false);

            assertThat(cast).hasSize(casts).allMatch(spell -> spell.equals(new Spell(skillId, target)));
        }
    }

    @Test
    void answer_shouldBeSpent_whenSheHatesNobodyOrSomebodyDead() {
        roll(0);
        when(hated.isDead()).thenReturn(true);
        strike(HERSELF);

        roll(0);
        when(ai.enemyOf(any())).thenReturn(null);
        strike(HERSELF);

        assertThat(cast).isEmpty();
        assertThat(dice.rolls).isEmpty();
    }

    @Test
    void answer_shouldBeSpent_whileSheCastsOrTheSkillIsNotReady() {
        final Attackable freya = play.npc(HERSELF);
        when(freya.isCastingNow()).thenReturn(true);
        roll(0);
        play.attack(striker, freya, false);

        when(casting.canCast(any(), any())).thenReturn(false);
        roll(0);
        strike(HERSELF);

        assertThat(cast).isEmpty();
        assertThat(dice.rolls).isEmpty();
    }

    @Test
    void reflectMagic_shouldNotBeCastAgain_whileItIsOnHer() {
        final Attackable freya = play.npc(HERSELF);
        when(freya.isAffectedBySkill(REFLECT_MAGIC)).thenReturn(true);
        roll(MISS, MISS, MISS, 0);

        play.attack(striker, freya, false);

        assertThat(cast).isEmpty();
    }

    @ParameterizedTest(name = "on a {0}, hindered: {1}, ready: {2}, casting: {3}")
    @CsvSource({
        "STRIDER, false, true, false, 1",
        "STRIDER, true, true, false, 0",
        "STRIDER, false, false, false, 0",
        "STRIDER, false, true, true, 0",
        "WYVERN, false, true, false, 0"
    })
    void rider_shouldBeHindered(MountType mount, boolean hindered, boolean ready, boolean isCasting, int casts) {
        mounts.when(() -> Mounts.typeOf(striker)).thenReturn(mount);
        when(striker.isAffectedBySkill(HINDER_STRIDER)).thenReturn(hindered);
        when(casting.canCast(any(), argThat(skill -> (skill != null) && (skill.getSkillId() == HINDER_STRIDER))))
                .thenReturn(ready);
        final Attackable freya = play.npc(ON_THE_THRONE);
        when(freya.isCastingNow()).thenReturn(isCasting);
        roll(MISS, MISS, MISS);

        play.attack(striker, freya, false);

        assertThat(cast).hasSize(casts).allMatch(spell -> spell.equals(new Spell(HINDER_STRIDER, striker)));
    }

    /** She is at one spell already. */
    @Test
    void rider_shouldBeHinderedInPlaceOfAnotherAnswer() {
        mounts.when(() -> Mounts.typeOf(striker)).thenReturn(MountType.STRIDER);
        roll(0);

        strike(HERSELF);

        assertThat(cast).containsExactly(new Spell(HINDER_STRIDER, striker));
    }

    @Test
    void blowOfAServitor_shouldCountAsOneOfItsOwner() {
        dice.forTheStriker = true;
        roll(0);

        play.attack(striker, play.npc(HERSELF), true);

        assertThat(cast).containsExactly(new Spell(ICE_BALL, striker));
    }

    @Test
    void lastBlow_shouldNotBeAnswered() {
        mounts.when(() -> Mounts.typeOf(striker)).thenReturn(MountType.STRIDER);
        final Attackable freya = play.npc(HERSELF);
        when(freya.isDead()).thenReturn(true);

        play.attack(striker, freya, false);

        assertThat(cast).isEmpty();
    }
}
