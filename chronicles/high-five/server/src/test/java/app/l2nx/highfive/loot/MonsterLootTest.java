/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.npc.DropType;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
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
        @MethodSource("app.l2nx.highfive.loot.MonsterLootTest#cases")
        void doItemDrop_shouldEndAsTheTableSays_whenThePlayerTakesItByAutoLoot(Case theCase) {
            assertThat(play(theCase.before(), theCase.loot(), true)).isEqualTo(theCase.byAutoLoot());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.loot.MonsterLootTest#cases")
        void doItemDrop_shouldEndAsTheTableSays_whenItIsLaidOnTheGround(Case theCase) {
            assertThat(play(theCase.before(), theCase.loot(), false)).isEqualTo(theCase.onTheGround());
        }

        @Test
        void doItemDrop_shouldFillTheBagAboveItsLimit_whenTheSettingSaysSo() {
            PlayerConfig.AUTO_LOOT_SLOT_LIMIT = false;

            assertThat(play(t -> t.scene.fill(t.bag), t -> new ItemHolder(t.scene.ring.getId(), 1), true))
                    .isEqualTo("bag 1: YOU_HAVE_OBTAINED_S1");
        }

        @Test
        void doItemDrop_shouldUseAHerbAtOnce_whenHerbsAreLootedToo() {
            final Skill effect = mock(Skill.class);
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(2278, 1)).thenReturn(effect);
            scene.bind(SkillData.class, SkillData::getInstance, skills);
            final EtcItem herb = scene.held.template(20_000_067, "ex_immediate_effect", true, "item_skill", "2278-1");
            PlayerConfig.AUTO_LOOT_HERBS = true;

            assertThat(play(t -> t.scene.fill(t.bag), _ -> new ItemHolder(herb.getId(), 1), true))
                    .isEqualTo("nowhere: YOU_HAVE_OBTAINED_S1");
            verify(player).doSimultaneousCast(effect);
        }

        @Test
        void autoLoot_shouldSaveWhoGetsTheLootOfAnEpicAtOnce() {
            WorldLoopExtension.runInPass(() -> {
                scene.inAParty(PartyDistributionType.RANDOM);
                Loot.autoLoot(player, scene.adena.getId(), 100, mock(RaidBoss.class));
                assertThat(isStoredAtOnce(player)).isFalse();
                Loot.autoLoot(player, scene.adena.getId(), 100, mock(GrandBoss.class));
                assertThat(isStoredAtOnce(player)).isTrue();
                assertThat(isStoredAtOnce(scene.member)).isTrue();
            });
        }

        private static boolean isStoredAtOnce(Player receiver) {
            return WorldPartition.writeBehind()
                    .isLinked(receiver.getItemHolding().characterId());
        }

        /** A crowd that sees it makes each item cost a part of the pass. */
        @Test
        void doItemDrop_shouldLayTheRestInLaterPasses_whenThePassHasNoMoreTimeForIt() {
            final long[] nanos = new long[1];
            final MassWork previous = MassWork.swap(
                    new MassWork(() -> nanos[0] += Duration.ofMillis(3).toNanos()));
            try {
                PlayerConfig.AUTO_LOOT = false;
                final NpcTemplate template = mock(NpcTemplate.class);
                final List<ItemHolder> loot = List.of(
                        new ItemHolder(scene.ring.getId(), 1),
                        new ItemHolder(scene.potion.getId(), 7),
                        new ItemHolder(scene.stone.getId(), 1));
                when(template.calculateDrops(DropType.DROP, monster, player)).thenReturn(new ArrayList<>(loot));

                WorldLoopExtension.runInPass(() -> {
                    monster.doItemDrop(template, player);
                    assertThat(lying()).containsExactlyInAnyOrder(scene.ring.getId(), scene.potion.getId());
                });
                WorldLoopExtension.passAfter(Duration.ofMillis(25));

                assertThat(WorldLoopExtension.callInPass(MonsterLootTest::lying))
                        .containsExactlyInAnyOrder(scene.ring.getId(), scene.potion.getId(), scene.stone.getId());
            } finally {
                MassWork.swap(previous);
            }
        }

        /** Each piece costs the pass as much as an item of its own. */
        @Test
        void doItemDrop_shouldLayThePiecesOfOneItemOneByOne_whenTheyDoNotStack() {
            final long[] nanos = new long[1];
            final MassWork previous = MassWork.swap(
                    new MassWork(() -> nanos[0] += Duration.ofMillis(5).toNanos()));
            try {
                GeneralConfig.MULTIPLE_ITEM_DROP = true;
                PlayerConfig.AUTO_LOOT = false;
                final NpcTemplate template = mock(NpcTemplate.class);
                when(template.calculateDrops(DropType.DROP, monster, player))
                        .thenReturn(new ArrayList<>(List.of(new ItemHolder(scene.ring.getId(), 3))));

                WorldLoopExtension.runInPass(() -> {
                    monster.doItemDrop(template, player);
                    assertThat(lying()).hasSize(1);
                });
                WorldLoopExtension.passAfter(Duration.ofMillis(25));
                WorldLoopExtension.passAfter(Duration.ofMillis(25));

                assertThat(WorldLoopExtension.callInPass(MonsterLootTest::lying))
                        .hasSize(3);
            } finally {
                MassWork.swap(previous);
            }
        }

        @Test
        void doItemDrop_shouldKeepTheEnchantOfTheTemplate_whenItFallsOutOfAFullBag() {
            final EtcItem sword = scene.held.template(20_000_068, "enchanted", 15);

            play(t -> t.scene.fill(t.bag), _ -> new ItemHolder(sword.getId(), 1), true);

            WorldLoopExtension.runInPass(() -> assertThat(LootScene.onTheGround())
                    .singleElement()
                    .extracting(ground -> ground.item().getEnchantLevel())
                    .isEqualTo(15));
        }
    }

    private static List<Integer> lying() {
        return LootScene.onTheGround().map(GroundItem::getId).toList();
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
                        "ground 100 protected and bag 950:"
                                + " YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT, YOU_HAVE_DROPPED_S1",
                        "ground 100 protected and bag 950:"),
                row(
                        "adena at the limit",
                        t -> t.scene.held.hold(t.bag, t.scene.adena, LootScene.MAX_ADENA),
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "ground 100 protected and bag 1000:"
                                + " YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT, YOU_HAVE_DROPPED_S1",
                        "ground 100 protected and bag 1000:"),
                row(
                        "no room",
                        t -> t.scene.fill(t.bag),
                        t -> new ItemHolder(t.scene.ring.getId(), 1),
                        "ground 1 protected: YOU_HAVE_OBTAINED_S1, YOU_HAVE_DROPPED_S1",
                        "ground 1 protected:"),
                row(
                        "no room for a stack",
                        t -> t.scene.fill(t.bag),
                        t -> new ItemHolder(t.scene.potion.getId(), 5),
                        "ground 5 protected: YOU_HAVE_OBTAINED_S2_S1, YOU_HAVE_DROPPED_S1",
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
                        "no room, an item that may not be dropped",
                        t -> t.scene.fill(t.bag),
                        t -> new ItemHolder(t.scene.bound.getId(), 1),
                        "bag 1: YOU_HAVE_OBTAINED_S1",
                        "ground 1 protected:"),
                row(
                        "a bag above its limit, more of a stack held",
                        t -> {
                            t.scene.held.hold(t.bag, t.scene.potion, 1);
                            t.scene.fill(t.bag);
                        },
                        t -> new ItemHolder(t.scene.potion.getId(), 5),
                        "bag 6: YOU_HAVE_OBTAINED_S2_S1",
                        "ground 5 protected and bag 1:"),
                row(
                        "room for one of three items that do not stack",
                        t -> t.scene.held.hold(t.bag, t.scene.stone, 1),
                        t -> new ItemHolder(t.scene.ring.getId(), 3),
                        "ground 2 protected and bag 1: YOU_HAVE_OBTAINED_S2_S1, YOU_HAVE_DROPPED_S1",
                        "ground 3 protected:"),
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
                        "more adena than fits anybody of a party",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.held.hold(t.bag, t.scene.adena, 980);
                            t.scene.held.hold(t.scene.member.getInventory(), t.scene.adena, 980);
                        },
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "ground 100 protected and bag 980 and member 980:"
                                + " YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT,"
                                + " member: YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT, YOU_HAVE_DROPPED_S1",
                        "ground 100 protected and bag 980 and member 980:"),
                row(
                        "more adena than fits one of a party",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.held.hold(t.bag, t.scene.adena, 980);
                        },
                        t -> new ItemHolder(t.scene.adena.getId(), 100),
                        "bag 980 and member 100: YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT,"
                                + " member: ADENA_EARNED",
                        "ground 100 protected and bag 980:"),
                row(
                        "no room, a party of finders keepers",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.FINDERS_KEEPERS);
                            t.scene.fill(t.bag);
                        },
                        t -> new ItemHolder(t.scene.ring.getId(), 1),
                        "ground 1 protected: YOU_HAVE_OBTAINED_S1, YOU_HAVE_DROPPED_S1, member: C1_HAS_OBTAINED_S2",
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
        return Arguments.of(Named.of(name, new Case(before, loot, byAutoLoot, onTheGround)));
    }

    private String play(
            Consumer<MonsterLootTest> before, Function<MonsterLootTest, ItemHolder> left, boolean takenByItself) {
        PlayerConfig.AUTO_LOOT = takenByItself;
        return WorldLoopExtension.callInPass(() -> {
            before.accept(this);
            scene.told.clear();
            final ItemHolder loot = left.apply(this);
            final NpcTemplate template = mock(NpcTemplate.class);
            when(template.calculateDrops(DropType.DROP, monster, player)).thenReturn(new ArrayList<>(List.of(loot)));

            monster.doItemDrop(template, player);

            return scene.outcome(loot.getId(), bag);
        });
    }
}
