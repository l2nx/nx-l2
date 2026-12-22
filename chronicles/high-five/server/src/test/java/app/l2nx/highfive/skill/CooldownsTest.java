/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.view.CooldownsShown;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CooldownsTest {
    private static final int GROUP = 4;

    private final Creature creature = mock(Creature.class);
    private final Skill skill = skill(3);

    @Nested
    class Skills {
        @Test
        void isReady_shouldBeFalse_untilTheCooldownIsOver(ManualGameClock clock) {
            WorldLoopExtension.runInPass(() -> Cooldowns.start(creature, skill, 2_000));

            clock.advance(Duration.ofMillis(1_999));
            assertThat(isReady()).isFalse();
            assertThat(left()).isEqualTo(1);
            clock.advance(Duration.ofMillis(1));
            assertThat(isReady()).isTrue();
            assertThat(left()).isZero();
        }

        @Test
        void isReady_shouldBeTrue_forAnotherSkill() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                Cooldowns.start(creature, skill, 2_000);
                return Cooldowns.isReady(creature, skill(4));
            });

            assertThat(actual).isTrue();
        }

        @Test
        void holdBack_shouldKeepTheSkillFromUse_andShowNoCooldown() {
            WorldLoopExtension.runInPass(() -> Cooldowns.holdBack(creature, skill, 500));

            assertThat(isReady()).isFalse();
            assertThat(left()).isZero();
            assertThat(running()).isEmpty();
        }

        @Test
        void holdBack_shouldEndWithItsTime(ManualGameClock clock) {
            WorldLoopExtension.runInPass(() -> Cooldowns.holdBack(creature, skill, 500));

            clock.advance(Duration.ofMillis(500));
            assertThat(isReady()).isFalse();
            clock.advance(Duration.ofMillis(1));
            assertThat(isReady()).isTrue();
        }

        @Test
        void holdBack_shouldLastUntilTheEnd_whenNoTimeIsGiven(ManualGameClock clock) {
            WorldLoopExtension.runInPass(() -> Cooldowns.holdBack(creature, skill));

            clock.advance(Duration.ofDays(30));
            assertThat(isReady()).isFalse();
            WorldLoopExtension.runInPass(() -> Cooldowns.end(creature, skill));
            assertThat(isReady()).isTrue();
        }

        @Test
        void end_shouldMakeReady_whateverKeptTheSkillBack() {
            WorldLoopExtension.runInPass(() -> {
                Cooldowns.start(creature, skill, 2_000);
                Cooldowns.holdBack(creature, skill, 2_000);
                Cooldowns.end(creature, skill);
            });

            assertThat(isReady()).isTrue();
        }

        @Test
        void resume_shouldKeepTheMomentItWasSavedWith(ManualGameClock clock) {
            final Instant end = clock.wallClock().instant().plusSeconds(60);
            final Cooldown actual = WorldLoopExtension.callInPass(() -> {
                Cooldowns.resume(creature, skill, 600_000, end);
                return Cooldowns.of(creature, skill);
            });

            assertThat(actual.wholeMillis()).isEqualTo(600_000);
            assertThat(actual.endsAt()).isEqualTo(end);
            assertThat(left()).isEqualTo(60_000);
        }

        @Test
        void ofSkills_shouldNameThoseThatRun(ManualGameClock clock) {
            WorldLoopExtension.runInPass(() -> {
                Cooldowns.start(creature, skill, 1_000);
                Cooldowns.start(creature, skill(4), 2_000);
            });

            clock.advance(Duration.ofMillis(1_000));

            assertThat(running())
                    .extracting(SkillCooldown::skillId, SkillCooldown::skillLevel)
                    .containsExactly(tuple(4, 1));
        }
    }

    @Nested
    class Items {
        private final Item potion = item(70);

        @Test
        void leftMillisOfGroup_shouldCountForEveryItemOfTheGroup() {
            WorldLoopExtension.runInPass(() -> Cooldowns.start(creature, potion, 5_000));

            assertThat(WorldLoopExtension.<Long>callInPass(() -> Cooldowns.leftMillisOfGroup(creature, GROUP)))
                    .isEqualTo(5_000);
            assertThat(WorldLoopExtension.<Long>callInPass(() -> Cooldowns.leftMillisOfGroup(creature, GROUP + 1)))
                    .isZero();
            assertThat(WorldLoopExtension.<Long>callInPass(() -> Cooldowns.leftMillis(creature, item(71))))
                    .isZero();
        }

        @Test
        void leftMillis_shouldBeZero_forAnotherItemThatGotTheHandle() {
            final Item next = item(71);
            when(next.getObjectId()).thenReturn(70);
            WorldLoopExtension.runInPass(() -> Cooldowns.start(creature, potion, 5_000));

            assertThat(WorldLoopExtension.<Long>callInPass(() -> Cooldowns.leftMillis(creature, next)))
                    .isZero();
        }

        @Test
        void start_shouldForgetTheItemsWhoseCooldownIsOver(ManualGameClock clock) {
            WorldLoopExtension.runInPass(() -> Cooldowns.start(creature, potion, 1_000));
            clock.advance(Duration.ofMillis(1_000));

            final List<ItemCooldown> actual = WorldLoopExtension.callInPass(() -> {
                Cooldowns.start(creature, item(71), 1_000);
                return Cooldowns.ofItems(creature, 0);
            });

            assertThat(actual).extracting(ItemCooldown::itemHandle).containsExactly(71);
        }

        @Test
        void endOfSkills_shouldKeepTheCooldownOfAnItem() {
            final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                Cooldowns.start(creature, potion, 5_000);
                Cooldowns.start(creature, skill, 5_000);
                Cooldowns.endOfSkills(creature);
                return List.of(Cooldowns.leftMillis(creature, potion), Cooldowns.leftMillis(creature, skill));
            });

            assertThat(actual).containsExactly(5_000L, 0L);
        }
    }

    @Test
    void turnSkillsOff_shouldLast_untilTheyAreTurnedOn() {
        WorldLoopExtension.runInPass(() -> Cooldowns.turnSkillsOff(creature));

        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> Cooldowns.areSkillsOff(creature)))
                .isTrue();
        WorldLoopExtension.runInPass(() -> Cooldowns.turnSkillsOn(creature));
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> Cooldowns.areSkillsOff(creature)))
                .isFalse();
    }

    @Test
    void cooldownsShown_shouldTellTheWholeAndWhatIsLeft_ofThoseThatRun(ManualGameClock clock) {
        final Player player = mock(Player.class);
        WorldLoopExtension.runInPass(() -> {
            Cooldowns.start(player, skill, 5_000);
            Cooldowns.holdBack(player, skill(4), 5_000);
        });
        clock.advance(Duration.ofMillis(1_500));

        final CooldownsShown actual = WorldLoopExtension.callInPass(() -> CooldownsShown.of(player));

        assertThat(actual.skills())
                .containsExactly(new CooldownsShown.Entry(3, 1, Duration.ofMillis(5_000), Duration.ofMillis(3_500)));
    }

    private boolean isReady() {
        return WorldLoopExtension.callInPass(() -> Cooldowns.isReady(creature, skill));
    }

    private long left() {
        return WorldLoopExtension.callInPass(() -> Cooldowns.leftMillis(creature, skill));
    }

    private List<SkillCooldown> running() {
        return WorldLoopExtension.callInPass(() -> Cooldowns.ofSkills(creature, ClockBridge.gameMillis()));
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(1);
        when(skill.getReuseHashCode()).thenReturn(id * 1_021 + 1);
        return skill;
    }

    private static Item item(int handle) {
        final Item item = mock(Item.class);
        when(item.getPersistentId()).thenReturn(new UUID(0, handle));
        when(item.getObjectId()).thenReturn(handle);
        when(item.getSharedReuseGroup()).thenReturn(GROUP);
        return item;
    }
}
