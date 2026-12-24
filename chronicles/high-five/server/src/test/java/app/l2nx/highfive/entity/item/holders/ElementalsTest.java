/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.holders;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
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
class ElementalsTest {
    @Nested
    class OwnershipCheck {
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
        @ParameterizedTest(name = "element {0}, armor {1} -> {2}")
        @CsvSource({"0, false, FIRE_POWER", "0, true, FIRE_RES", "5, false, DARK_POWER", "4, true, HOLY_RES"})
        void modifier_shouldAddTheStatOfTheElement(byte element, boolean armor, Stat expected) {
            final Modifier actual = WorldLoopExtension.callInPass(() -> new Elementals(element, 150).modifier(armor));

            assertThat(actual).isEqualTo(Modifier.always(expected, Op.ADD, 150));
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
