/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.stat;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.TraitType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.EFFECTS")
class CreatureStatTest {
    private static final int NPC_ID = 20_545;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class CalcStat {
        @Test
        void calcStat_shouldApplyTheModifiers() {
            final double actual = WorldLoopExtension.callInPass(() -> {
                final Creature creature = creature();
                StatChanges.put(creature, new Object(), List.of(Modifier.always(Stat.BONUS_EXP, Op.ADD, 10)));
                return creature.calcStat(Stat.BONUS_EXP, 5);
            });

            assertThat(actual).isEqualTo(15);
        }
    }

    @Nested
    class GetMCriticalHit {
        private final int most = PlayerConfig.MAX_MCRIT_RATE;

        @BeforeEach
        void allow() {
            PlayerConfig.MAX_MCRIT_RATE = 200;
        }

        @AfterEach
        void restore() {
            PlayerConfig.MAX_MCRIT_RATE = most;
        }

        @ParameterizedTest(name = "WIT {0}")
        @CsvSource({"20, 100", "21, 105", "22, 110", "23, 116", "50, 200"})
        void getMCriticalHit_shouldKeepTheTenthOfAPercent(int wit, int expected) {
            final int actual =
                    WorldLoopExtension.callInPass(() -> creature(wit).getStat().getMCriticalHit(null, null));

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class AttackTraits {
        @Test
        void addAttackTrait_shouldMultiplyTheTraitAndCountIt() {
            final float[] actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.addAttackTrait(TraitType.SWORD, 1.5f);
                stat.addAttackTrait(TraitType.SWORD, 2f);
                return new float[] {stat.getAttackTrait(TraitType.SWORD), stat.hasAttackTrait(TraitType.SWORD) ? 1 : 0};
            });

            assertThat(actual).containsExactly(3f, 1f);
        }

        @Test
        void removeAttackTrait_shouldRestoreTheTrait_whenEveryAddIsRemoved() {
            final float[] actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.addAttackTrait(TraitType.SWORD, 2f);
                stat.removeAttackTrait(TraitType.SWORD, 2f);
                return new float[] {stat.getAttackTrait(TraitType.SWORD), stat.hasAttackTrait(TraitType.SWORD) ? 1 : 0};
            });

            assertThat(actual).containsExactly(1f, 0f);
        }

        @Test
        void removeAttackTrait_shouldKeepTheTrait_whenItWasNeverAdded() {
            final float actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.removeAttackTrait(TraitType.SWORD, 2f);
                return stat.getAttackTrait(TraitType.SWORD);
            });

            assertThat(actual).isEqualTo(1f);
        }
    }

    @Nested
    class DefenceTraits {
        @Test
        void removeDefenceTrait_shouldRestoreTheTrait_whenEveryAddIsRemoved() {
            final float[] actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.addDefenceTrait(TraitType.BLUNT, 1.25f);
                final float added = stat.getDefenceTrait(TraitType.BLUNT);
                stat.removeDefenceTrait(TraitType.BLUNT, 1.25f);
                stat.removeDefenceTrait(TraitType.BLUNT, 1.25f);
                return new float[] {added, stat.getDefenceTrait(TraitType.BLUNT)};
            });

            assertThat(actual).containsExactly(1.25f, 1f);
        }

        @Test
        void removeTraitInvul_shouldNotGoBelowZero_whenRemovedMoreThanAdded() {
            final boolean[] actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.removeTraitInvul(TraitType.BLUNT);
                stat.addTraitInvul(TraitType.BLUNT);
                final boolean invul = stat.isTraitInvul(TraitType.BLUNT);
                stat.removeTraitInvul(TraitType.BLUNT);
                return new boolean[] {invul, stat.isTraitInvul(TraitType.BLUNT)};
            });

            assertThat(actual).containsExactly(true, false);
        }
    }

    @Nested
    class AddMaxBuffCount {
        @Test
        void addMaxBuffCount_shouldRestoreTheBaseCount_whenAddedAndRemoved() {
            final int[] actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.addMaxBuffCount(4);
                final int added = stat.getMaxBuffCount();
                stat.addMaxBuffCount(-4);
                return new int[] {added, stat.getMaxBuffCount()};
            });

            assertThat(actual).containsExactly(24, 20);
        }

        @Test
        void addMaxBuffCount_shouldNotGoBelowZero_whenRemovedMoreThanTheBase() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.addMaxBuffCount(-24);
                return stat.getMaxBuffCount();
            });

            assertThat(actual).isZero();
        }

        @Test
        void getMaxBuffCount_shouldFollowTheSetting_alsoForACreatureThatIsThere() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                final CreatureStat stat = creature().getStat();
                stat.addMaxBuffCount(4);
                try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.EFFECTS, "buffs=30")) {
                    return stat.getMaxBuffCount();
                }
            });

            assertThat(actual).isEqualTo(34);
        }
    }

    private static Creature creature() {
        return creature(0);
    }

    private static Creature creature(int wit) {
        final NpcTemplate template =
                new NpcTemplate(new StatSet(Map.of("id", NPC_ID, "baseHpMax", 1_000, "baseWIT", wit)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        return new Attackable(template);
    }
}
