/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.ownership;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.item.ItemTransfers;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class ItemMovesArchitectureTest {
    private static final Set<String> MOVES = Set.of(
            "addItem", "addAdena", "destroyItem", "destroyItemByItemId", "destroyAllItems", "dropItem", "transferItem");

    // TODO: loot, pick up and drop leave the list when they are moved. Nothing joins it.
    private static final Set<String> LEFT = Set.of(
            "ClanTable.destroyClan",
            "Pet.dropItemHere",
            "Pet.pickUp",
            "Player.addAdena",
            "Player.addItem",
            "Player.dropItem",
            "Summon.deleteMe");

    @ArchTest
    static void items_shouldMoveThroughItemTransfers(JavaClasses classes) {
        final Set<String> actual = classes.stream()
                .filter(type -> Stream.of(ItemTransfers.class, ItemContainer.class)
                        .noneMatch(owner -> (type.getPackageName() + ".").startsWith(owner.getPackageName() + ".")))
                .flatMap(type -> type.getAccessesFromSelf().stream())
                .filter(ItemMovesArchitectureTest::changesAContainer)
                .map(ItemMovesArchitectureTest::origin)
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(actual)
                .as("who changes an ItemContainer past ItemTransfers, which takes all of a price or nothing, never"
                        + " refuses a reward and names who acted")
                .containsExactlyInAnyOrderElementsOf(LEFT);
    }

    private static boolean changesAContainer(JavaAccess<?> access) {
        return access.getTargetOwner().isAssignableTo(ItemContainer.class) && MOVES.contains(access.getName());
    }

    private static String origin(JavaAccess<?> access) {
        final JavaClass owner = access.getOriginOwner();
        return owner.getSimpleName() + "." + access.getOrigin().getName();
    }
}
