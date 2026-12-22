/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.enums.npc.DropType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** What a monster leaves, taken by itself or laid on the ground. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("PlayerConfig")
class MonsterLootTest {
    private final boolean autoLoot = PlayerConfig.AUTO_LOOT;
    private final boolean autoLootHerbs = PlayerConfig.AUTO_LOOT_HERBS;
    private final LootScene scene = new LootScene();
    private final Player player = scene.player;
    private final PlayerInventory bag = player.getInventory();
    private final Attackable monster = mock(Attackable.class);

    @BeforeEach
    void setUp() {
        when(player.controller()).thenReturn(player);
        doCallRealMethod().when(player).doAutoLoot(any(), any());
        doCallRealMethod().when(player).doAutoLoot(any(), anyInt(), anyLong());
        doCallRealMethod().when(monster).doItemDrop(any(), any());
        doCallRealMethod().when(monster).dropItem(any(), anyInt(), anyLong());
        doCallRealMethod().when(monster).dropItem(any(), any(ItemHolder.class));
    }

    @AfterEach
    void tearDown() {
        scene.close();
        PlayerConfig.AUTO_LOOT = autoLoot;
        PlayerConfig.AUTO_LOOT_HERBS = autoLootHerbs;
    }

    @Nested
    class DoItemDrop {
        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.entity.actor.MonsterLootTest#cases")
        void doItemDrop_shouldEndAsTheTableSays_whenThePlayerTakesItByAutoLoot(Case theCase) {
            assertThat(play(theCase, true)).isEqualTo(theCase.byAutoLoot());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.entity.actor.MonsterLootTest#cases")
        void doItemDrop_shouldEndAsTheTableSays_whenItIsLaidOnTheGround(Case theCase) {
            assertThat(play(theCase, false)).isEqualTo(theCase.onTheGround());
        }
    }

    static Stream<Arguments> cases() {
        return Stream.of(
                row(
                        "an item",
                        _ -> {},
                        t -> new ItemHolder(t.scene.ring.getId(), 1),
                        "bag 1: YOU_HAVE_OBTAINED_S1",
                        "ground 1 protected:"),
                row(
                        "two items that do not stack",
                        _ -> {},
                        t -> new ItemHolder(t.scene.ring.getId(), 2),
                        "bag 2: YOU_HAVE_OBTAINED_S2_S1",
                        "ground 2 protected:"),
                row(
                        "a stack",
                        _ -> {},
                        t -> new ItemHolder(t.scene.potion.getId(), 5),
                        "bag 5: YOU_HAVE_OBTAINED_S2_S1",
                        "ground 5 protected:"),
                row(
                        "adena",
                        _ -> {},
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "bag 100: ADENA_EARNED",
                        "ground 100 protected:"),
                row(
                        "more adena than fits",
                        t -> t.scene.held.hold(t.bag, t.scene.adena, 950),
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "bag 1000: ADENA_EARNED, YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT",
                        "ground 100 protected and bag 950:"),
                row(
                        "adena at the limit",
                        t -> t.scene.held.hold(t.bag, t.scene.adena, LootScene.MAX_ADENA),
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "bag 1000: YOU_HAVE_FAILED_TO_EARN_S1_ADENA,"
                                + " YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT",
                        "ground 100 protected and bag 1000:"),
                row(
                        "no room",
                        t -> t.scene.fill(t.bag),
                        t -> new ItemHolder(t.scene.ring.getId(), 1),
                        "ground 1: YOU_HAVE_OBTAINED_S1, YOU_HAVE_DROPPED_S1",
                        "ground 1 protected:"),
                row(
                        "no room for a stack",
                        t -> t.scene.fill(t.bag),
                        t -> new ItemHolder(t.scene.potion.getId(), 5),
                        "ground 5: YOU_HAVE_OBTAINED_S2_S1, YOU_HAVE_DROPPED_S1",
                        "ground 5 protected:"),
                row(
                        "no room, more of a stack held",
                        t -> {
                            t.scene.held.hold(t.bag, t.scene.potion, 1);
                            t.scene.held.hold(t.bag, t.scene.stone, 1);
                        },
                        t -> new ItemHolder(t.scene.potion.getId(), 5),
                        "bag 6: YOU_HAVE_OBTAINED_S2_S1",
                        "ground 5 protected and bag 1:"),
                row(
                        "room for one of two items that do not stack",
                        t -> t.scene.held.hold(t.bag, t.scene.stone, 1),
                        t -> new ItemHolder(t.scene.ring.getId(), 2),
                        "ground 1 and bag 1: YOU_HAVE_OBTAINED_S2_S1, YOU_HAVE_DROPPED_S1",
                        "ground 2 protected:"),
                row(
                        "a herb",
                        _ -> {},
                        t -> new ItemHolder(t.scene.herb.getId(), 1),
                        "ground 1 protected:",
                        "ground 1 protected:"),
                row(
                        "adena, a party",
                        t -> t.scene.inAParty(PartyDistributionType.RANDOM),
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "bag 50 and member 50: ADENA_EARNED, member: ADENA_EARNED",
                        "ground 100 protected:"),
                row(
                        "more adena than fits one of a party",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.held.hold(t.bag, t.scene.adena, 980);
                        },
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "bag 1000 and member 50: ADENA_EARNED, YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT,"
                                + " member: ADENA_EARNED",
                        "ground 100 protected and bag 980:"),
                row(
                        "no room, a party of finders keepers",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.FINDERS_KEEPERS);
                            t.scene.fill(t.bag);
                        },
                        t -> new ItemHolder(t.scene.ring.getId(), 1),
                        "ground 1: YOU_HAVE_OBTAINED_S1, YOU_HAVE_DROPPED_S1, member: C1_HAS_OBTAINED_S2",
                        "ground 1 protected:"),
                row(
                        "no room, a party that shares",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.fill(t.bag);
                        },
                        t -> new ItemHolder(t.scene.ring.getId(), 1),
                        "member 1: member: YOU_HAVE_OBTAINED_S1, C1_HAS_OBTAINED_S2",
                        "ground 1 protected:"));
    }

    /** The outcomes are those of {@link LootScene#outcome}. */
    record Case(
            String name,
            Consumer<MonsterLootTest> before,
            Function<MonsterLootTest, ItemHolder> loot,
            String byAutoLoot,
            String onTheGround) {}

    private static Arguments row(
            String name,
            Consumer<MonsterLootTest> before,
            Function<MonsterLootTest, ItemHolder> loot,
            String byAutoLoot,
            String onTheGround) {
        return Arguments.of(Named.of(name, new Case(name, before, loot, byAutoLoot, onTheGround)));
    }

    private String play(Case theCase, boolean takenByItself) {
        PlayerConfig.AUTO_LOOT = takenByItself;
        PlayerConfig.AUTO_LOOT_HERBS = false;
        return WorldLoopExtension.callInPass(() -> {
            theCase.before().accept(this);
            scene.told.clear();
            final ItemHolder loot = theCase.loot().apply(this);
            final NpcTemplate template = mock(NpcTemplate.class);
            when(template.calculateDrops(DropType.DROP, monster, player)).thenReturn(new ArrayList<>(List.of(loot)));

            monster.doItemDrop(template, player);

            return scene.outcome(loot.getId(), bag);
        });
    }
}
