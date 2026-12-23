/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.holders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ElementalsTest {
    private final Player player = mock(Player.class);

    @BeforeEach
    void giveStats() {
        final Stats stats = new Stats();
        when(player.getStats()).thenReturn(stats);
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Elementals> call) {
            final Elementals elementals = new Elementals(Elementals.FIRE, 150);

            assertThatThrownBy(() -> call.accept(elementals))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Elementals>>> ownerCheckedCalls() {
            final Player player = mock(Player.class);
            return Stream.of(
                    Named.of("getElement (accessor)", Elementals::getElement),
                    Named.of("getValue (accessor)", Elementals::getValue),
                    Named.of("setElement", e -> e.setElement(Elementals.WATER)),
                    Named.of("setValue", e -> e.setValue(10)),
                    Named.of("applyBonus", e -> e.applyBonus(player, false)),
                    Named.of("removeBonus", e -> e.removeBonus(player)),
                    Named.of("updateBonus", e -> e.updateBonus(player, false)),
                    Named.of("getElementName", e -> Elementals.getElementName(Elementals.FIRE)),
                    Named.of("getOppositeElement", e -> Elementals.getOppositeElement(Elementals.FIRE)),
                    Named.of("weaponValue", e -> Elementals.weaponValue(1)),
                    Named.of("armorValue", e -> Elementals.armorValue(1)));
        }

        @Test
        void toString_shouldNotCheckTheOwner() {
            final String actual = new Elementals(Elementals.FIRE, 150).toString();

            assertThat(actual).isEqualTo("Fire +150");
        }
    }

    @Nested
    class MaxValues {
        @ParameterizedTest(name = "level {0} -> weapon {1}, armor {2}")
        @CsvSource({"0, 0, 0", "3, 150, 60", "6, 300, 120", "12, 600, 240"})
        void weaponValue_shouldAnswerTheValueOfTheLevel(int level, int weapon, int armor) {
            final List<Integer> actual = WorldLoopExtension.callInPass(
                    () -> List.of(Elementals.weaponValue(level), Elementals.armorValue(level)));

            assertThat(actual).containsExactly(weapon, armor);
        }
    }

    @Nested
    class Bonus {
        private double read(Stat stat) {
            return WorldLoopExtension.callInPass(
                    () -> player.getStats().get(stat, 0, null, (_, _, sum) -> sum, player));
        }

        @ParameterizedTest(name = "element {0}, armor {1} -> {2}")
        @CsvSource({"0, false, FIRE_POWER", "0, true, FIRE_RES", "5, false, DARK_POWER", "4, true, HOLY_RES"})
        void applyBonus_shouldAddTheStatOfTheElement(byte element, boolean armor, Stat expected) {
            final Elementals elementals = new Elementals(element, 150);

            WorldLoopExtension.runInPass(() -> elementals.applyBonus(player, armor));

            assertThat(read(expected)).isEqualTo(150);
        }

        @Test
        void applyBonus_shouldAddTheBonusOnce_whenAppliedTwice() {
            final Elementals elementals = new Elementals(Elementals.FIRE, 150);

            WorldLoopExtension.runInPass(() -> {
                elementals.applyBonus(player, false);
                elementals.applyBonus(player, false);
            });

            assertThat(read(Stat.FIRE_POWER)).isEqualTo(150);
        }

        @Test
        void removeBonus_shouldDoNothing_whenNoBonusIsApplied() {
            final Elementals elementals = new Elementals(Elementals.FIRE, 150);

            WorldLoopExtension.runInPass(() -> elementals.removeBonus(player));

            assertThat(read(Stat.FIRE_POWER)).isZero();
        }

        @Test
        void updateBonus_shouldApplyTheNewValue() {
            final Elementals elementals = new Elementals(Elementals.FIRE, 150);

            WorldLoopExtension.runInPass(() -> {
                elementals.applyBonus(player, false);
                elementals.setValue(175);
                elementals.updateBonus(player, false);
            });

            assertThat(read(Stat.FIRE_POWER)).isEqualTo(175);
        }
    }

    @Nested
    class TemplateAttributes {
        // The item parse pool adds modifiers to templates off the loop, so it may not read an Elementals.
        @Test
        void addModifier_shouldKeepTheLastValueOfAnElement_whenCalledOffTheLoop() {
            final EtcItem template = new EtcItem(new StatSet(Map.of("item_id", 57, "name", "x")));

            template.addModifier(new ModifierTemplate(null, null, Stat.FIRE_RES, Op.ADD, 10));
            template.addModifier(new ModifierTemplate(null, null, Stat.WATER_RES, Op.ADD, 20));
            template.addModifier(new ModifierTemplate(null, null, Stat.FIRE_RES, Op.ADD, 30));

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> List.of(
                    template.getElementals().length,
                    template.getElemental(Elementals.FIRE).getValue(),
                    template.getElemental(Elementals.WATER).getValue()));

            assertThat(actual).containsExactly(2, 30, 20);
        }
    }
}
