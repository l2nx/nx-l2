/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CursedWeaponsAggregate;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.shape.Shapes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CursedWeaponTest {
    private static final int ZARICHE = 8190;
    private static final int SKILL_ID = 3603;
    private static final int SKILL_MAX_LEVEL = 10;

    private static CursedWeapon weapon() {
        final SkillData skills = mock(SkillData.class);
        when(skills.getMaxLevel(SKILL_ID)).thenReturn(SKILL_MAX_LEVEL);
        try (MockedStatic<SkillData> skillData = mockStatic(SkillData.class)) {
            skillData.when(SkillData::getInstance).thenReturn(skills);
            return new CursedWeapon(ZARICHE, SKILL_ID, "Zariche");
        }
    }

    @Nested
    class GetLevel {
        @ParameterizedTest(name = "{0} kills -> level {1}")
        @CsvSource({"0, 0", "25, 2", "100, 10", "500, 10"})
        void getLevel_shouldFollowTheKillsUpToTheSkillMaximum(int kills, int expected) {
            final CursedWeapon weapon = weapon();

            final int actual = WorldLoopExtension.callInPass(() -> {
                weapon.setStageKills(10);
                weapon.setNbKills(kills);
                return weapon.getLevel();
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class IsActive {
        @Test
        void isActive_shouldFollowTheActivatedAndDroppedStates() {
            final CursedWeapon weapon = weapon();

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final boolean idle = weapon.isActive();
                weapon.setDropped(true);
                final boolean dropped = weapon.isActive();
                weapon.setDropped(false);
                weapon.setActivated(true);
                return List.of(idle, dropped, weapon.isActive());
            });

            assertThat(actual).containsExactly(false, true, true);
        }
    }

    @Nested
    class DoTransform {
        private final Player holder = mock(Player.class);
        private final TransformData forms = mock(TransformData.class);

        /** The holder was transformed before, so the form of the weapon comes half a second later. */
        private void transform(Consumer<CursedWeapon> meanwhile) {
            WorldLoopExtension.runInPass(() -> Shapes.set(holder, mock(Transform.class)));
            final CursedWeapon weapon = weapon();
            try (MockedStatic<TransformData> transformData = mockStatic(TransformData.class)) {
                transformData.when(TransformData::getInstance).thenReturn(forms);
                WorldLoopExtension.runInPass(() -> {
                    weapon.setPlayer(holder);
                    weapon.setActivated(true);
                    weapon.doTransform();
                    meanwhile.accept(weapon);
                });
                WorldLoopExtension.passAfter(Duration.ofMillis(500));
            }
        }

        @Test
        void doTransform_shouldGiveTheFormOfTheWeapon_whenItIsStillHeld() {
            transform(_ -> {});

            verify(forms).transformPlayer(301, holder);
        }

        @Test
        void doTransform_shouldLeaveTheHolderAsItIs_whenTheWeaponHasFallenMeanwhile() {
            transform(weapon -> weapon.setActivated(false));

            verify(forms, never()).transformPlayer(anyInt(), any());
        }

        @Test
        void doTransform_shouldLeaveBothAsTheyAre_whenSomebodyElseHoldsTheWeapon() {
            transform(weapon -> weapon.setPlayer(mock(Player.class)));

            verify(forms, never()).transformPlayer(anyInt(), any());
        }
    }

    @Nested
    class DropIt {
        @ParameterizedTest(name = "a chance of {0}, a roll of {1}: vanishes {2}")
        @CsvSource({"50, 49, true", "50, 50, false", "0, 0, false"})
        void dropIt_shouldLetTheWeaponVanish_byItsChance(int chance, int roll, boolean vanishes) {
            final CursedWeapon weapon = spy(weapon());
            final WriteBehind writeBehind = mock(WriteBehind.class);
            final RandomGenerator dice = mock(RandomGenerator.class);
            when(dice.nextInt(100)).thenReturn(roll);

            try (MockedStatic<WorldPartition> world = mockStatic(WorldPartition.class);
                    MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                world.when(WorldPartition::writeBehind).thenReturn(writeBehind);
                clock.when(ClockBridge::random).thenReturn(dice);
                doNothing().when(weapon).endOfLife();
                weapon.setDisapearChance(chance);
                weapon.dropIt(mock(Player.class));
            }

            verify(weapon, times(vanishes ? 1 : 0)).endOfLife();
            verify(writeBehind, times(vanishes ? 0 : 1)).move(any(Runnable.class));
        }
    }

    @Nested
    class EndOfLife {
        private final HeldItems items = new HeldItems();

        @AfterEach
        void releaseTheItems() {
            items.close();
        }

        @Test
        void endOfLife_shouldTakeTheWeaponInOneMove_withTheWeaponsJoiningIt() {
            new CursedWeaponsManager(
                    mock(CursedWeaponRepository.class),
                    mock(CharacterRepository.class),
                    mock(ItemRepository.class),
                    mock(ItemManager.class),
                    mock(TransactionTemplate.class),
                    mock(JdbcAggregateOperations.class),
                    mock(BackgroundQueries.class));
            final Player holder = items.player(80, 20, 1_000);
            final PlayerInventory inventory = spy(holder.getInventory());
            when(holder.getInventory()).thenReturn(inventory);
            final Item blade = WorldLoopExtension.callInPass(() -> items.hold(inventory, items.template(ZARICHE), 1));
            final List<Boolean> destroyedInMove = new ArrayList<>();
            doAnswer(call -> {
                        destroyedInMove.add(WorldPartition.writeBehind().isMoving());
                        return call.callRealMethod();
                    })
                    .when(inventory)
                    .destroyItem(ItemProcessType.NONE, blade, 1, holder, null);
            final CursedWeapon weapon = weapon();
            final UUID weaponsId = AggregateIds.named(CursedWeaponsAggregate.TYPE);

            final boolean linked = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().register(new CursedWeaponsAggregate(weaponsId, List.of()));
                weapon.setPlayer(holder);
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    weapon.endOfLife();
                });
                final boolean joined = WorldPartition.writeBehind().isLinked(weaponsId);
                WorldPartition.writeBehind().unregister(weaponsId);
                return joined;
            });

            assertThat(destroyedInMove).containsExactly(true);
            assertThat(linked).isTrue();
        }
    }
}
