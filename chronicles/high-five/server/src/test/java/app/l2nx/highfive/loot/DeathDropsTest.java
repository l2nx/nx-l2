/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.loot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Every chance is 100 %, so that what falls is decided by the rules alone. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("PlayerConfig")
@ResourceLock("PvpConfig")
@ResourceLock("RatesConfig")
class DeathDropsTest {
    private static final int CLAN_ID = 268_400_001;

    private final LootScene scene = new LootScene();
    private final Player dead = scene.player;
    private final PlayerInventory bag = dead.getInventory();
    private final Player killer = scene.member;
    private final Npc monster = mock(Npc.class);
    private final Trap trap = mock(Trap.class);

    private final int[] rates = {
        RatesConfig.PLAYER_RATE_DROP,
        RatesConfig.PLAYER_RATE_DROP_ITEM,
        RatesConfig.PLAYER_DROP_LIMIT,
        RatesConfig.KARMA_RATE_DROP,
        RatesConfig.KARMA_RATE_DROP_ITEM,
        RatesConfig.KARMA_DROP_LIMIT,
        PvpConfig.KARMA_PK_LIMIT,
        RatesConfig.PLAYER_RATE_DROP_EQUIP,
        RatesConfig.PLAYER_RATE_DROP_EQUIP_WEAPON
    };
    private final int[] nonDroppable = PvpConfig.KARMA_LIST_NONDROPPABLE_ITEMS;
    private final int[] nonDroppableOfPets = PvpConfig.KARMA_LIST_NONDROPPABLE_PET_ITEMS;
    private final boolean gameMastersLose = PvpConfig.KARMA_DROP_GM;

    @BeforeEach
    void setUp() {
        rates(new int[] {100, 100, 1, 100, 100, 2, 5, 100, 100});
        PvpConfig.KARMA_LIST_NONDROPPABLE_ITEMS = new int[] {scene.stone.getId()};
        PvpConfig.KARMA_LIST_NONDROPPABLE_PET_ITEMS = new int[0];
        PvpConfig.KARMA_DROP_GM = false;
        when(dead.getLevel()).thenReturn(40);
    }

    @AfterEach
    void tearDown() {
        scene.close();
        rates(rates);
        PvpConfig.KARMA_LIST_NONDROPPABLE_ITEMS = nonDroppable;
        PvpConfig.KARMA_LIST_NONDROPPABLE_PET_ITEMS = nonDroppableOfPets;
        PvpConfig.KARMA_DROP_GM = gameMastersLose;
    }

    private static void rates(int[] rates) {
        RatesConfig.PLAYER_RATE_DROP = rates[0];
        RatesConfig.PLAYER_RATE_DROP_ITEM = rates[1];
        RatesConfig.PLAYER_DROP_LIMIT = rates[2];
        RatesConfig.KARMA_RATE_DROP = rates[3];
        RatesConfig.KARMA_RATE_DROP_ITEM = rates[4];
        RatesConfig.KARMA_DROP_LIMIT = rates[5];
        PvpConfig.KARMA_PK_LIMIT = rates[6];
        RatesConfig.PLAYER_RATE_DROP_EQUIP = rates[7];
        RatesConfig.PLAYER_RATE_DROP_EQUIP_WEAPON = rates[8];
    }

    @Nested
    class TakeFrom {
        @ParameterizedTest(name = "{0}: {3}")
        @MethodSource("app.l2nx.highfive.loot.DeathDropsTest#deaths")
        void takeFrom_shouldCostAsManyItemsAsTheRulesSay(
                String name, Consumer<DeathDropsTest> death, boolean byAPlayer, int lost) {
            death.accept(DeathDropsTest.this);

            final int left = WorldLoopExtension.callInPass(() -> {
                for (int i = 0; i < 3; i++) {
                    scene.held.hold(bag, scene.ring, 1);
                }
                DeathDrops.takeFrom(dead, byAPlayer ? killer : monster);
                return bag.getItems().size();
            });

            assertThat(left).isEqualTo(3 - lost);
            assertThat(scene.told.stream().filter("YOU_HAVE_DROPPED_S1"::equals))
                    .hasSize(lost);
        }

        /** A trap is an NPC with a player behind it. */
        @ParameterizedTest
        @CsvSource({"true, 1", "false, 0"})
        void takeFrom_shouldSpareAnInnocent_whenATrapOfAnEnemyClanKilled(boolean atWar, int left) {
            final Clan clan = mock(Clan.class);
            when(clan.isAtWarWith(CLAN_ID)).thenReturn(atWar);
            when(killer.getClan()).thenReturn(clan);
            when(dead.getClan()).thenReturn(mock(Clan.class));
            when(dead.getClanId()).thenReturn(CLAN_ID);
            when(trap.controller()).thenReturn(killer);

            WorldLoopExtension.runInPass(() -> {
                scene.held.hold(bag, scene.ring, 1);
                DeathDrops.takeFrom(dead, trap);
                assertThat(bag.getItems()).hasSize(left);
            });
        }

        /** Only one of the three chances is above 0. */
        @ParameterizedTest
        @CsvSource({"100, 0, 0, Helmet", "0, 100, 0, Sword", "0, 0, 100, Ring"})
        void takeFrom_shouldAskTheChanceOfWhereAnItemIs(int worn, int weapon, int carried, String lost) {
            RatesConfig.PLAYER_RATE_DROP_EQUIP = worn;
            RatesConfig.PLAYER_RATE_DROP_EQUIP_WEAPON = weapon;
            RatesConfig.PLAYER_RATE_DROP_ITEM = carried;
            RatesConfig.PLAYER_DROP_LIMIT = 3;
            final Armor helmet = scene.held.known(
                    new Armor(new StatSet(Map.of("item_id", 20_000_081, "name", "Helmet", "bodypart", "head"))));
            final Weapon sword = scene.held.known(
                    new Weapon(new StatSet(Map.of("item_id", 20_000_082, "name", "Sword", "bodypart", "rhand"))));
            final EtcItem ring =
                    scene.held.known(new EtcItem(new StatSet(Map.of("item_id", 20_000_083, "name", "Ring"))));

            WorldLoopExtension.runInPass(() -> {
                scene.held.hold(bag, helmet, 1).setItemLocation(ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_HEAD);
                scene.held.hold(bag, sword, 1).setItemLocation(ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_RHAND);
                scene.held.hold(bag, ring, 1);

                DeathDrops.takeFrom(dead, monster);

                assertThat(bag.getItems())
                        .extracting(item -> item.getTemplate().getName())
                        .hasSize(2)
                        .doesNotContain(lost);
            });
        }

        @Test
        void takeFrom_shouldLeaveWhatMayNotBeLost() {
            final String left = WorldLoopExtension.callInPass(() -> {
                scene.held.hold(bag, scene.adena, 100);
                scene.held.hold(bag, scene.bound, 1);
                scene.held.hold(bag, scene.stone, 1);

                DeathDrops.takeFrom(dead, monster);

                return scene.outcome(scene.adena.getId(), bag) + " of "
                        + bag.getItems().size();
            });

            assertThat(left).isEqualTo("bag 100: of 3");
        }

        @Test
        void takeFrom_shouldCostNothing_whenNobodyKilled() {
            WorldLoopExtension.runInPass(() -> {
                scene.held.hold(bag, scene.ring, 1);
                DeathDrops.takeFrom(dead, null);
                assertThat(bag.getItems()).hasSize(1);
            });
        }
    }

    static Stream<Arguments> deaths() {
        return Stream.of(
                death("a monster", _ -> {}, false, 1),
                death("a monster, a beginner", t -> when(t.dead.getLevel()).thenReturn(4), false, 0),
                death(
                        "a monster, in the festival",
                        t -> when(t.dead.isFestivalParticipant()).thenReturn(true),
                        false,
                        0),
                death(
                        "a monster, on an event",
                        t -> WorldLoopExtension.runInPass(() -> EventPlayers.enter(t.dead)),
                        false,
                        0),
                death("a monster, a game master", t -> when(t.dead.isGM()).thenReturn(true), false, 0),
                death("a monster, a murderer", DeathDropsTest::murderer, false, 2),
                death("a player, an innocent", _ -> {}, true, 0),
                death("a player, a murderer", DeathDropsTest::murderer, true, 2),
                death(
                        "a player, karma but few murders",
                        t -> WorldLoopExtension.runInPass(() -> Karma.set(t.dead, 100)),
                        true,
                        0),
                death(
                        "a player, a murderer in a zone for fights",
                        t -> {
                            t.murderer();
                            when(t.dead.isInsideZone(ZoneId.PVP)).thenReturn(true);
                        },
                        true,
                        0),
                death(
                        "a monster, a murderer in a zone for fights",
                        t -> {
                            t.murderer();
                            when(t.dead.isInsideZone(ZoneId.PVP)).thenReturn(true);
                        },
                        false,
                        2));
    }

    private void murderer() {
        WorldLoopExtension.runInPass(() -> Karma.set(dead, 1_000));
        WorldLoopExtension.runInPass(() -> Kills.setMurders(dead, 5));
    }

    private static Arguments death(String name, Consumer<DeathDropsTest> death, boolean byAPlayer, int lost) {
        return Arguments.of(name, death, byAPlayer, lost);
    }
}
