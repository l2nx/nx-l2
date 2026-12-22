/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.view.CastCancelled;
import app.l2nx.highfive.skill.view.CastLaunched;
import app.l2nx.highfive.skill.view.CastStarted;
import app.l2nx.highfive.world.combat.CreatureDied;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
            verify(caster, never()).callSkill(any(), any());
            let(100);
            verify(caster).callSkill(skill, List.of(caster));
            let(0);
            assertThat(isCasting()).isFalse();
            verify(mind).notifyActionFinishCasting();
            verify(caster).tellScriptsOfTheSkill(skill, caster);
        }

        /** Who is still thinking would miss the end of a skill that works at once. */
        @Test
        void start_shouldTellTheMindOnlyAfterItself_whenTheSkillWorksAtOnce() {
            final Skill skill = skill(1, 0);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Casts.start(caster, skill, false)).isTrue();
                verify(caster).callSkill(skill, List.of(caster));
                assertThat(Casts.isCasting(caster)).isFalse();
                verify(mind, never()).notifyActionFinishCasting();
            });

            let(0);
            verify(mind).notifyActionFinishCasting();
        }

        @Test
        void start_shouldEnd_whenTheHitFails() {
            doThrow(new IllegalStateException("a broken effect")).when(caster).callSkill(any(), any());

            start(skill(1, CAST_MILLIS));
            let(CAST_MILLIS);
            let(0);

            assertThat(isCasting()).isFalse();
            verify(mind).notifyActionFinishCasting();
        }

        @Test
        void start_shouldBreakOff_whenTheTargetHasLeft() {
            start(skill(1, CAST_MILLIS));
            when(caster.isInWorldWith(any())).thenReturn(false);

            let(CAST_MILLIS);

            verify(caster, never()).callSkill(any(), any());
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

            verify(caster).callSkill(skill, List.of(caster));
        }
    }

    @Nested
    class BreakOff {
        @Test
        void breakOff_shouldEndTheCastOnce_andNotHit() {
            start(skill(1, CAST_MILLIS));

            WorldLoopExtension.runInPass(() -> {
                Casts.breakOff(caster);
                Casts.breakOff(caster);
                verify(mind, never()).notifyActionFinishCasting();
            });
            let(CAST_MILLIS);

            verify(caster, never()).callSkill(any(), any());
            verify(caster).tell(ActionCancelled.INSTANCE);
            verify(mind).notifyActionFinishCasting();
            assertThat(port.events).filteredOn(CastCancelled.class::isInstance).hasSize(1);
        }

        @Test
        void breakOff_shouldTellTheMindNothing_whenThePlayerHasPressedTheNextSkill() {
            start(skill(1, CAST_MILLIS));

            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster));
            when(caster.getCurrentSkill()).thenReturn(mock(SkillUseHolder.class));
            let(0);

            verify(mind, times(0)).notifyActionFinishCasting();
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

        /** Who has lost a duel is held by that: his cast that ends in time gives him nothing back. */
        @Test
        void breakOff_shouldTurnTheSkillsOn_butAFinishedCastShouldNot() {
            start(skill(1, 0));
            WorldLoopExtension.runInPass(() -> Cooldowns.turnSkillsOff(caster));
            start(skill(1, 0));
            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> Cooldowns.areSkillsOff(caster)))
                    .isTrue();

            start(skill(1, CAST_MILLIS));
            WorldLoopExtension.runInPass(() -> Casts.breakOff(caster));

            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> Cooldowns.areSkillsOff(caster)))
                    .isFalse();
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

            verify(caster).callSkill(potion, List.of(caster));
            assertThat(isCastingBeside()).isTrue();
            let(4_000);
            verify(caster).callSkill(scroll, List.of(caster));
        }

        @Test
        void start_shouldBeRefused_whileAnotherScrollIsCast() {
            final Skill second = skill(3, 4_000);
            startBeside(skill(2, 4_000));

            assertThat(startBeside(second)).isFalse();

            let(8_000);
            verify(caster, never()).callSkill(eq(second), any());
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

        @Override
        public void legacy(LegacyPacket packet) {}

        @Override
        public void legacyAndClose(LegacyPacket packet) {}
    }
}
