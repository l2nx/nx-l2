/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.view.CastCancelled;
import app.l2nx.highfive.skill.view.CastLaunched;
import app.l2nx.highfive.skill.view.CastPaid;
import app.l2nx.highfive.skill.view.CastStarted;
import app.l2nx.highfive.world.casting.CastRules;
import app.l2nx.highfive.world.casting.PressedSkills;
import app.l2nx.highfive.world.combat.CreatureDied;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
class CastsTest {
    private static final int CAST_MILLIS = 1_000;

    private final RecordingPort port = new RecordingPort();
    private final Player caster = WorldTestObjects.player(1);
    private final PlayerAI mind = mock(PlayerAI.class);

    @BeforeEach
    void stand() {
        final PlayerInventory bag = mock(PlayerInventory.class);
        when(bag.spendTalisman(any())).thenReturn(true);
        when(bag.hasEnergyFor(any())).thenReturn(true);
        when(caster.getInventory()).thenReturn(bag);
        when(caster.getAI()).thenReturn(mind);
        when(caster.getStat()).thenReturn(mock(PlayerStat.class));
        when(caster.getStatus()).thenReturn(mock(PlayerStatus.class));
        when(caster.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(caster.getPort()).thenReturn(port);
        when(caster.asCreature()).thenReturn(caster);
        when(caster.isSpawned()).thenReturn(true);
        when(caster.isInWorldWith(any())).thenReturn(true);
        when(caster.checkDoCastConditions(any())).thenReturn(true);
    }

    @Nested
    class Start {
        @Test
        void start_shouldHitAfterItsTime_andTellTheMindOnce() {
            final Skill skill = skill(1, CAST_MILLIS);

            assertThat(start(skill)).isTrue();
            assertThat(isCasting()).isTrue();
            assertThat(port.events).hasExactlyElementsOfTypes(CastStarted.class, CastLaunched.class);

            let(CAST_MILLIS - 100);
            verify(skill, never()).activateSkill(any(Creature.class), any());
            let(100);
            verify(skill).activateSkill(caster, List.of(caster));
            let(0);
            assertThat(isCasting()).isFalse();
            verify(mind).notifyActionFinishCasting();
            verify(caster).tellScriptsOfTheSkill(skill, caster);
        }

        @Test
        void start_shouldTakeAndShowNothing_whenTheCasterMayNot() {
            when(caster.checkDoCastConditions(any())).thenReturn(false);

            assertThat(start(skill(1, CAST_MILLIS))).isFalse();

            assertThat(isCasting()).isFalse();
            assertThat(port.events).isEmpty();
            verify(caster, never()).getStatus();
            verify(caster, never()).getInventory();
        }

        /** Who is still thinking would miss the end of a skill that works at once. */
        @Test
        void start_shouldTellTheMindOnlyAfterItself_whenTheSkillWorksAtOnce() {
            final Skill skill = skill(1, 0);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Casts.start(caster, skill, false)).isTrue();
                verify(skill).activateSkill(caster, List.of(caster));
                assertThat(Casts.isCasting(caster)).isFalse();
                verify(mind, never()).notifyActionFinishCasting();
            });

            let(0);
            verify(mind).notifyActionFinishCasting();
        }

        @Test
        void start_shouldEnd_whenTheHitFails() {
            final Skill skill = skill(1, CAST_MILLIS);
            doThrow(new IllegalStateException("a broken effect")).when(skill).activateSkill(any(Creature.class), any());

            start(skill);
            let(CAST_MILLIS);
            let(0);

            assertThat(isCasting()).isFalse();
            verify(mind).notifyActionFinishCasting();
        }

        @Test
        void start_shouldEnd_whenItsFirstStepFails() {
            final Skill skill = skill(1, CAST_MILLIS);
            when(skill.hasEffects(EffectScope.START)).thenThrow(new IllegalStateException("a broken effect"));

            assertThat(start(skill)).isFalse();

            assertThat(isCasting()).isFalse();
        }

        /** A script that casts when the skill hits: the first skill has worked, and the scripts wait for its end. */
        @Test
        void start_shouldTellTheScriptsOfASkill_whoseHitBeganTheNextOne() {
            final Skill first = skill(1, CAST_MILLIS);
            final Skill next = skill(2, CAST_MILLIS);
            doAnswer(_ -> Casts.start(caster, next, false)).when(first).activateSkill(any(Creature.class), any());

            start(first);
            let(CAST_MILLIS);

            verify(caster).tellScriptsOfTheSkill(first, caster);
            verify(mind, never()).notifyActionFinishCasting();
            assertThat(isCasting()).isTrue();
        }

        @Test
        void start_shouldBreakOff_whenTheTargetHasLeft() {
            final Skill skill = skill(1, CAST_MILLIS);
            start(skill);
            when(caster.isInWorldWith(any())).thenReturn(false);

            let(CAST_MILLIS);

            verify(skill, never()).activateSkill(any(Creature.class), any());
            assertThat(isCasting()).isFalse();
            assertThat(port.events).last().isInstanceOf(CastCancelled.class);
        }

        @Test
        void start_shouldHitThoseThatAreLeft() {
            final Skill skill = skill(1, CAST_MILLIS);
            final WorldObject gone = mock(WorldObject.class);
            when(skill.getTargetList(caster)).thenReturn(List.of(caster, gone));
            start(skill);
            when(caster.isInWorldWith(gone)).thenReturn(false);

            let(CAST_MILLIS);

            verify(skill).activateSkill(caster, List.of(caster));
        }
    }

    @Nested
    class BreakOff {
        @Test
        void breakOff_shouldEndTheCastOnce_andNotHit() {
            final Skill skill = skill(1, CAST_MILLIS);
            start(skill);

            WorldLoopExtension.runInPass(() -> {
                Casts.breakOff(caster);
                Casts.breakOff(caster);
                verify(mind, never()).notifyActionFinishCasting();
            });
            let(CAST_MILLIS);

            verify(skill, never()).activateSkill(any(Creature.class), any());
            verify(caster).tell(ActionCancelled.INSTANCE);
            verify(mind).notifyActionFinishCasting();
            assertThat(port.events).filteredOn(CastCancelled.class::isInstance).hasSize(1);
        }

        @Test
        void breakOff_shouldTellTheMindNothing_whenThePlayerHasPressedTheNextSkill() {
            start(skill(1, CAST_MILLIS));

            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster));
            when(mind.isAboutToCast()).thenReturn(true);
            let(0);

            verify(mind, never()).notifyActionFinishCasting();
        }

        /** A skill on cooldown or without MP is refused, and the move saved during the cast must still begin. */
        @Test
        void breakOff_shouldTellTheMind_whenTheNextSkillWasRefused() {
            start(skill(1, CAST_MILLIS));

            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster));
            // Pressed while the cast before was ending.
            final Skill next = skill(2, CAST_MILLIS);
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<CastRules> rules = mockStatic(CastRules.class)) {
                    PressedSkills.use(caster, next, false, false);
                }
            });
            let(0);

            verify(mind).notifyActionFinishCasting();
            assertThat(WorldLoopExtension.<SkillUseHolder>callInPass(() -> PressedSkills.current(caster))
                            .getSkillId())
                    .isEqualTo(2);
        }

        /** Else a stunned monster would look for its next target at once. */
        @Test
        void breakOff_shouldTellTheMindOfAMonsterNothing() {
            final Monster monster = mock(Monster.class);
            final CreatureAI thoughts = mock(CreatureAI.class);
            when(monster.getAI()).thenReturn(thoughts);
            when(monster.getStat()).thenReturn(mock(NpcStat.class));
            when(monster.asCreature()).thenReturn(monster);
            when(monster.checkDoCastConditions(any())).thenReturn(true);
            final Skill skill = skill(1, CAST_MILLIS);
            when(skill.getTargetList(monster)).thenReturn(List.of(monster));

            WorldLoopExtension.runInPass(() -> {
                Casts.start(monster, skill, false);
                Casts.breakOff(monster);
            });
            let(0);

            verify(thoughts, never()).notifyActionFinishCasting();
        }

        /** Who has lost a duel stands frozen: a cast that breaks off gives him nothing back. */
        @Test
        void breakOff_shouldLeaveTheSkillsOff_whenSomethingElseHasTurnedThemOff() {
            start(skill(1, CAST_MILLIS));
            WorldLoopExtension.runInPass(() -> {
                Cooldowns.turnSkillsOff(caster);
                Casts.breakOff(caster);
            });

            assertThat(areSkillsOff()).isTrue();
        }

        /** The mind of one that lies there takes no action, so the cast must not leave its end to it. */
        @Test
        void start_shouldEnd_whenTheCasterFeignsDeath() {
            final Skill skill = skill(1, CAST_MILLIS);
            start(skill);
            when(skill.isStatic()).thenReturn(false);
            when(caster.isAlikeDead()).thenReturn(true);

            let(CAST_MILLIS);

            assertThat(isCasting()).isFalse();
            verify(skill, never()).activateSkill(any(Creature.class), any());
            verify(mind).notifyActionCancel();
        }

        @Test
        void on_shouldEndTheCastOfTheDead() {
            start(skill(1, CAST_MILLIS));

            WorldLoopExtension.runInPass(() -> new DeathOfACaster().on(new CreatureDied(caster, null)));

            assertThat(isCasting()).isFalse();
        }

        @Test
        void breakOff_shouldEndOnlyTheCastOfTheSkillThatIsLost() {
            start(skill(1, CAST_MILLIS));

            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster, 2));
            assertThat(isCasting()).isTrue();
            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster, 1));
            assertThat(isCasting()).isFalse();
        }

        /** As the skill does that ends the transformation it comes from. */
        @Test
        void breakOff_shouldLetACastEnd_whoseHitTakesItsOwnSkillAway() {
            final Skill skill = skill(1, CAST_MILLIS);
            doAnswer(_ -> {
                        Casts.breakOff(caster, 1);
                        return null;
                    })
                    .when(skill)
                    .activateSkill(any(Creature.class), any());
            start(skill);

            let(CAST_MILLIS);
            let(0);

            assertThat(isCasting()).isFalse();
            assertThat(port.events).noneMatch(CastCancelled.class::isInstance);
        }

        @ParameterizedTest(name = "magic {0}: still casting {1}")
        @CsvSource({"true, false", "false, true"})
        void breakByDamage_shouldBreakMagicAlone(boolean magic, boolean casting) {
            final Skill skill = skill(1, CAST_MILLIS);
            when(skill.isMagic()).thenReturn(magic);
            start(skill);
            when(skill.isStatic()).thenReturn(false);

            WorldLoopExtension.runInPass(() -> Casts.breakByDamage(caster));

            assertThat(isCasting()).isEqualTo(casting);
        }
    }

    /** Pressed before the cast under way is done. */
    @Nested
    class TheSkillThatWaits {
        private final Skill waiting = skill(2, CAST_MILLIS);
        private final Skill newer = skill(3, CAST_MILLIS);
        private MockedStatic<CastRules> rules;

        @BeforeEach
        void pressBoth() {
            rules = mockStatic(CastRules.class);
            rules.when(() -> CastRules.allow(any(), any(), anyBoolean(), anyBoolean()))
                    .thenAnswer(call -> !call.<Player>getArgument(0).isDead());
            when(caster.isCastingNow()).thenAnswer(_ -> Casts.isCasting(caster));
            when(caster.useMagic(any(), anyBoolean(), anyBoolean()))
                    .thenAnswer(call ->
                            PressedSkills.use(caster, call.getArgument(0), call.getArgument(1), call.getArgument(2)));
            final Skill first = skill(1, CAST_MILLIS);
            press(first);
            start(first);
            press(waiting);
        }

        @AfterEach
        void close() {
            rules.close();
        }

        private void press(Skill skill) {
            WorldLoopExtension.runInPass(() -> caster.useMagic(skill, false, false));
        }

        /** Up to the pass in which it ends. */
        private void endTheCast() {
            for (int passed = 0; passed < CAST_MILLIS; passed += 100) {
                WorldLoopExtension.passAfter(Duration.ofMillis(100));
            }
            while (isCasting()) {
                nextPass();
            }
            verify(mind, never()).setIntentionCast(eq(waiting), any());
        }

        private void nextPass() {
            WorldLoopExtension.passAfter(Duration.ofMillis(1));
        }

        @Test
        void finish_shouldBeginItOnceInTheNextPass() {
            endTheCast();
            nextPass();
            nextPass();

            verify(mind).setIntentionCast(eq(waiting), any());
        }

        @Test
        void finish_shouldBeginItAtTheTargetOfThatMoment() {
            final Npc before = mock(Npc.class);
            final Npc now = mock(Npc.class);
            when(waiting.getTargetType()).thenReturn(TargetType.ONE);
            when(waiting.getFirstOfTargetList(caster)).thenReturn(before);
            endTheCast();

            when(waiting.getFirstOfTargetList(caster)).thenReturn(now);
            nextPass();

            verify(mind).setIntentionCast(waiting, now);
            verify(mind, never()).setIntentionCast(waiting, before);
        }

        @Test
        void finish_shouldBeginOnlyTheNewer_whenItIsPressedBeforeItsTurn() {
            endTheCast();
            press(newer);
            nextPass();
            nextPass();

            verify(mind).setIntentionCast(eq(newer), any());
            verify(mind, never()).setIntentionCast(eq(waiting), any());
        }

        @Test
        void finish_shouldBeginNothing_whenItIsDroppedBeforeItsTurn() {
            endTheCast();
            WorldLoopExtension.runInPass(() -> PressedSkills.forgetNext(caster));
            nextPass();

            verify(mind, never()).setIntentionCast(eq(waiting), any());
        }

        /** It has left the game, or a teleport has taken it: there it must not begin either. */
        @Test
        void finish_shouldBeginNothing_whenTheCasterIsOutOfTheWorldAtItsTurn() {
            endTheCast();
            when(caster.isSpawned()).thenReturn(false);
            nextPass();
            when(caster.isSpawned()).thenReturn(true);
            nextPass();

            verify(mind, never()).setIntentionCast(eq(waiting), any());
            assertThat(WorldLoopExtension.<SkillUseHolder>callInPass(() -> PressedSkills.next(caster)))
                    .isNull();
        }

        @Test
        void finish_shouldBeginNothing_whenTheCasterDiesBeforeItsTurn() {
            endTheCast();
            when(caster.isDead()).thenReturn(true);
            nextPass();

            verify(mind, never()).setIntentionCast(eq(waiting), any());
        }
    }

    @Nested
    class Beside {
        @Test
        void start_shouldRunBesideTheMainCast() {
            start(skill(1, CAST_MILLIS));
            startBeside(skill(2, 4_000));

            let(CAST_MILLIS);
            let(0);

            assertThat(isCasting()).isFalse();
            assertThat(isCastingBeside()).isTrue();
        }

        @Test
        void start_shouldWorkAtOnce_whileAScrollIsCast() {
            final Skill scroll = skill(2, 4_000);
            final Skill potion = skill(3, 0);
            startBeside(scroll);

            assertThat(startBeside(potion)).isTrue();

            verify(potion).activateSkill(caster, List.of(caster));
            assertThat(isCastingBeside()).isTrue();
            let(4_000);
            verify(scroll).activateSkill(caster, List.of(caster));
        }

        @Test
        void start_shouldBeRefused_whileAnotherScrollIsCast() {
            final Skill second = skill(3, 4_000);
            startBeside(skill(2, 4_000));

            assertThat(startBeside(second)).isFalse();

            let(8_000);
            verify(second, never()).activateSkill(any(Creature.class), any());
        }

        /** The event names no skill, so the client would end the gesture that goes on. */
        @Test
        void breakOff_shouldNotBeShown_whileTheMainCastGoesOn() {
            start(skill(1, CAST_MILLIS));
            startBeside(skill(2, 4_000));

            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster, 2));

            assertThat(isCasting()).isTrue();
            assertThat(port.events).noneMatch(CastCancelled.class::isInstance);
        }
    }

    @Nested
    class Reach {
        private final Creature enemy = mock(Creature.class);
        private final Skill skill = skill(1, CAST_MILLIS);

        @BeforeEach
        void aim() {
            when(enemy.asCreature()).thenReturn(enemy);
            when(enemy.isCreature()).thenReturn(true);
            when(caster.getTemplate()).thenReturn(mock(PlayerTemplate.class));
            when(skill.getTargetList(caster)).thenReturn(List.of(enemy));
            when(skill.getEffectRange()).thenReturn(600);
            when(skill.hasNegativeEffect()).thenReturn(true);
        }

        @ParameterizedTest(name = "in range {0}, seen {1}, at peace {2}: {3}")
        @CsvSource({
            "true, true, false, ",
            "false, true, false, THE_DISTANCE_IS_TOO_FAR_AND_SO_THE_CASTING_HAS_BEEN_STOPPED",
            "true, false, false, CANNOT_SEE_TARGET",
            "true, true, true, A_MALICIOUS_SKILL_CANNOT_BE_USED_IN_A_PEACE_ZONE",
            "false, false, true, THE_DISTANCE_IS_TOO_FAR_AND_SO_THE_CASTING_HAS_BEEN_STOPPED"
        })
        void start_shouldHitOnlyWhomItStillReaches(boolean near, boolean seen, boolean peaceful, MessageKey refusal) {
            when(caster.isInsideRadius3D(anyInt(), anyInt(), anyInt(), anyInt()))
                    .thenReturn(near);
            when(enemy.isInsidePeaceZone(caster)).thenReturn(peaceful);

            try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                geo.when(() -> Geo.canSee(caster, enemy)).thenReturn(seen);
                start(skill);
                let(CAST_MILLIS);
            }

            verify(skill, times(refusal == null ? 1 : 0)).activateSkill(any(Creature.class), any());
            if (refusal != null) {
                verify(caster).tell(refusal);
            }
        }
    }

    /** Whoever jumps away from an enemy does so whether the blow reached anybody or not. */
    @Nested
    class AroundTheCaster {
        private final Creature enemy = mock(Creature.class);
        private final Skill skill = skill(1, CAST_MILLIS);

        @BeforeEach
        void surround() {
            when(caster.getTemplate()).thenReturn(mock(PlayerTemplate.class));
            when(skill.getTargetType()).thenReturn(TargetType.AURA);
            when(skill.getEffectRange()).thenReturn(150);
            when(skill.hasEffects(EffectScope.SELF)).thenReturn(true);
        }

        @Test
        void start_shouldWorkAtTheCaster_whenNobodyIsThere() {
            when(skill.getTargetList(caster)).thenReturn(List.of());
            start(skill);

            let(CAST_MILLIS);

            assertWorkedAtTheCasterAlone();
        }

        @Test
        void start_shouldWorkAtTheCaster_whenTheLastEnemyStepsBack() {
            when(skill.getTargetList(caster)).thenReturn(List.of(enemy));
            start(skill);

            let(CAST_MILLIS);

            assertWorkedAtTheCasterAlone();
            verify(caster, never()).tell(any(MessageKey.class));
        }

        @Test
        void start_shouldWorkAtTheCaster_whenTheLastEnemyLeavesTheWorld() {
            when(skill.getTargetList(caster)).thenReturn(List.of(enemy));
            start(skill);
            when(caster.isInWorldWith(enemy)).thenReturn(false);

            let(CAST_MILLIS);

            assertWorkedAtTheCasterAlone();
        }

        @Test
        void start_shouldBreakOff_whenTheOnlyTargetOfAnAimedSkillStepsBack() {
            when(skill.getTargetType()).thenReturn(TargetType.ONE);
            when(skill.getTargetList(caster)).thenReturn(List.of(enemy));
            when(caster.getTarget()).thenReturn(enemy);
            when(enemy.asCreature()).thenReturn(enemy);
            start(skill);

            let(CAST_MILLIS);

            verify(skill, never()).activateAtSelf(any());
            verify(caster).tell(MessageKey.THE_DISTANCE_IS_TOO_FAR_AND_SO_THE_CASTING_HAS_BEEN_STOPPED);
        }

        private void assertWorkedAtTheCasterAlone() {
            verify(skill).activateAtSelf(caster);
            verify(skill, never()).activateSkill(any(Creature.class), any());
            verify(mind).notifyActionFinishCasting();
        }
    }

    @Nested
    class Price {
        @Test
        void start_shouldNotHit_whenTheMpIsGoneByThen() {
            final Skill skill = skill(1, CAST_MILLIS);
            when(caster.getStat().getMpConsume(skill)).thenReturn(50);
            when(caster.getCurrentMp()).thenReturn(100.0);
            start(skill);
            when(caster.getCurrentMp()).thenReturn(49.0);

            let(CAST_MILLIS);

            verify(caster).tell(MessageKey.NOT_ENOUGH_MP);
            verify(skill, never()).activateSkill(any(Creature.class), any());
            assertThat(isCasting()).isFalse();
        }

        @Test
        void start_shouldTakeTheMpWithTheHit_andTellWhatIsLeft() {
            final Skill skill = skill(1, CAST_MILLIS);
            when(caster.getStat().getMpConsume(skill)).thenReturn(50);
            when(caster.getCurrentMp()).thenReturn(100.0);

            start(skill);
            let(CAST_MILLIS);

            verify(caster.getStatus()).reduceMp(50);
            verify(caster).tell(new CastPaid(1, 100, null));
        }

        @Test
        void start_shouldBreakOff_whenItsItemIsGone() {
            final Skill skill = skill(1, CAST_MILLIS);
            when(skill.getItemConsumeId()).thenReturn(57);
            when(caster.asPlayable()).thenReturn(caster);

            assertThat(start(skill)).isFalse();

            assertThat(isCasting()).isFalse();
            assertThat(port.events).isEmpty();
        }
    }

    @Nested
    class Hold {
        private final Runnable action = mock(Runnable.class);

        @Test
        void hold_shouldKeepTheSkillsOff_untilTheAction() {
            hold();
            assertThat(isCasting()).isTrue();
            assertThat(areSkillsOff()).isTrue();

            let(CAST_MILLIS);

            verify(action).run();
            assertThat(areSkillsOff()).isFalse();
        }

        @Test
        void hold_shouldGiveTheSkillsBack_whenItIsBrokenOff() {
            hold();

            WorldLoopExtension.runInPass(() -> Casts.breakByDamage(caster));
            let(CAST_MILLIS);

            verify(action, never()).run();
            assertThat(areSkillsOff()).isFalse();
        }

        @Test
        void hold_shouldGiveTheSkillsBack_whenAnotherCastTakesItsPlace() {
            hold();

            start(skill(1, CAST_MILLIS));

            assertThat(areSkillsOff()).isFalse();
        }

        /** The end of the first gives the skills back, and the second must still have them off. */
        @Test
        void hold_shouldKeepTheSkillsOff_whenItTakesThePlaceOfAnotherHold() {
            hold();
            hold();

            assertThat(areSkillsOff()).isTrue();
        }

        private void hold() {
            WorldLoopExtension.runInPass(() -> Casts.hold(caster, CAST_MILLIS, action));
        }
    }

    @Nested
    class WaitFor {
        private final Runnable action = mock(Runnable.class);

        @Test
        void waitFor_shouldCountAsCasting_untilTheActionBegins() {
            waitFor();
            assertThat(isCasting()).isTrue();

            let(500);

            verify(action).run();
            assertThat(isCasting()).isFalse();
        }

        /** Nobody has seen a cast begin. */
        @Test
        void waitFor_shouldNeverBegin_whenItIsBrokenOff() {
            waitFor();

            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster));
            let(500);

            verify(action, never()).run();
            verify(caster).tell(ActionCancelled.INSTANCE);
            assertThat(port.events).isEmpty();
        }

        @Test
        void waitFor_shouldLeaveACastAlone_thatHasBegun() {
            final Skill begun = skill(2, CAST_MILLIS);
            start(begun);

            waitFor();
            let(CAST_MILLIS);

            verify(begun).activateSkill(caster, List.of(caster));
            verify(action, never()).run();
        }

        private void waitFor() {
            final Skill skill = skill(1, CAST_MILLIS);
            WorldLoopExtension.runInPass(() -> Casts.waitFor(caster, skill, 500, action));
        }
    }

    private boolean start(Skill skill) {
        return WorldLoopExtension.callInPass(() -> Casts.start(caster, skill, false));
    }

    private boolean startBeside(Skill skill) {
        return WorldLoopExtension.callInPass(() -> Casts.start(caster, skill, true));
    }

    private boolean isCasting() {
        return WorldLoopExtension.callInPass(() -> Casts.isCasting(caster));
    }

    private boolean areSkillsOff() {
        return WorldLoopExtension.callInPass(() -> Cooldowns.areSkillsOff(caster));
    }

    private boolean isCastingBeside() {
        return WorldLoopExtension.callInPass(() -> Casts.isCastingBeside(caster));
    }

    /** Step by step, since a cast plans each of its steps from the one before. */
    private static void let(int millis) {
        for (int passed = 0; passed < millis; passed += 100) {
            WorldLoopExtension.passAfter(Duration.ofMillis(100));
        }
        // A step planned for "now" runs in the next pass of a later moment.
        WorldLoopExtension.passAfter(Duration.ofMillis(1));
    }

    /** At the caster itself; static, so its time is the one given. */
    private Skill skill(int id, int millis) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getTargetType()).thenReturn(TargetType.SELF);
        when(skill.getTargetList(caster)).thenReturn(List.of(caster));
        when(skill.getHitTime()).thenReturn(millis);
        when(skill.isStatic()).thenReturn(true);
        return skill;
    }

    private static final class RecordingPort implements ClientPort {
        private final List<ViewEvent> events = new ArrayList<>();

        @Override
        public void emit(ViewEvent event) {
            events.add(event);
        }

        @Override
        public void emitAndClose(ViewEvent event) {
            events.add(event);
        }
    }
}
