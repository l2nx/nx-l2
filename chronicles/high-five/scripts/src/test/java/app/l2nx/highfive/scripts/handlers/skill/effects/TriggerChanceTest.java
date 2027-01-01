/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.handler.ITargetTypeHandler;
import app.l2nx.highfive.handler.TargetHandler;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttackAvoid;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDamageDealt;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDamageReceived;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSkillUse;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** A roll is 0 to 99: 30 of the hundred are below a chance of 30. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TriggerChanceTest {
    private static final int TRIGGERED = 5_561;
    private static final int CAST = 1_262;

    private final Creature owner = creature();
    private final Creature other = creature();
    private final Skill triggered = mock(Skill.class);
    private final Skill cast = mock(Skill.class);

    @BeforeEach
    void setUp() {
        when(cast.getId()).thenReturn(CAST);
    }

    private static Creature creature() {
        final Creature creature = mock(Creature.class);
        when(creature.isCreature()).thenReturn(true);
        when(creature.asCreature()).thenReturn(creature);
        when(creature.getLevel()).thenReturn(80);
        when(creature.getInstanceType()).thenReturn(InstanceType.Creature);
        return creature;
    }

    @ParameterizedTest(name = "a roll of {0}: {1}")
    @CsvSource({"29, 1", "30, 0"})
    void triggerSkillByAvoid(int roll, int casts) {
        happens(
                TriggerSkillByAvoid::new,
                OnCreatureAttackAvoid.builder().attacker(other).target(owner).build(),
                roll);

        verify(owner, times(casts)).makeTriggerCast(triggered, other);
    }

    @ParameterizedTest(name = "a roll of {0}: {1}")
    @CsvSource({"29, 1", "30, 0"})
    void triggerSkillByDamageDealt(int roll, int casts) {
        happens(
                TriggerSkillByDamageDealt::new,
                OnCreatureDamageDealt.builder()
                        .attacker(owner)
                        .target(other)
                        .damage(100)
                        .build(),
                roll);

        verify(owner, times(casts)).makeTriggerCast(triggered, other);
    }

    @ParameterizedTest(name = "a roll of {0}: {1}")
    @CsvSource({"29, 1", "30, 0"})
    void triggerSkillByDamageReceived(int roll, int casts) {
        happens(
                TriggerSkillByDamageReceived::new,
                OnCreatureDamageReceived.builder()
                        .attacker(other)
                        .target(owner)
                        .damage(100)
                        .build(),
                roll);

        verify(owner, times(casts)).makeTriggerCast(triggered, other);
    }

    @ParameterizedTest(name = "a roll of {0}: {1}")
    @CsvSource({"29, 1", "30, 0"})
    void triggerSkillBySkill(int roll, int casts) {
        happens(
                TriggerSkillBySkill::new,
                OnCreatureSkillUse.builder()
                        .caster(owner)
                        .skill(cast)
                        .target(other)
                        .build(),
                roll);

        verify(owner, times(casts)).makeTriggerCast(triggered, other);
    }

    @ParameterizedTest(name = "a roll of {0}: {1}")
    @CsvSource({"29, 1", "30, 0"})
    void runAway(int roll, int flights) {
        final Monster monster = mock(Monster.class);
        final AttackableAI mind = mock(AttackableAI.class);
        when(monster.isAttackable()).thenReturn(true);
        when(monster.getAI()).thenReturn(mind);
        final RunAway effect =
                new RunAway(new StatSet(Map.of("name", "RunAway")), new StatSet(Map.of("power", 30, "time", 10)));

        rolling(roll, () -> effect.onStart(owner, monster, null));

        verify(mind, times(flights)).notifyActionAfraid(owner, true);
    }

    private void happens(BiFunction<StatSet, StatSet, AbstractEffect> kind, IBaseEvent event, int roll) {
        final AbstractEffect effect = kind.apply(
                new StatSet(Map.of("name", "Trigger")),
                new StatSet(Map.of(
                        "chance",
                        30,
                        "skillId",
                        TRIGGERED,
                        "skillLevel",
                        1,
                        "castSkillId",
                        CAST,
                        "targetType",
                        "ONE")));
        final ArgumentCaptor<AbstractEventListener> listener = ArgumentCaptor.forClass(AbstractEventListener.class);
        WorldLoopExtension.runInPass(() -> effect.onStart(owner, owner, null));
        verify(owner).addListener(listener.capture());

        final ITargetTypeHandler one = mock(ITargetTypeHandler.class);
        when(one.getTargetList(any(), any(), anyBoolean(), any())).thenReturn(List.of(other));
        final TargetHandler targets = mock(TargetHandler.class);
        when(targets.getHandler(any())).thenReturn(one);
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(TRIGGERED, 1)).thenReturn(triggered);
        when(other.getTarget()).thenReturn(owner);
        try (MockedStatic<TargetHandler> handlers = mockStatic(TargetHandler.class);
                MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
            handlers.when(TargetHandler::getInstance).thenReturn(targets);
            data.when(SkillData::getInstance).thenReturn(skills);
            rolling(roll, () -> listener.getValue().executeEvent(event, null));
        }
    }

    private static void rolling(int roll, Runnable body) {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(100)).thenReturn(roll);
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(dice);
                body.run();
            }
        });
    }
}
