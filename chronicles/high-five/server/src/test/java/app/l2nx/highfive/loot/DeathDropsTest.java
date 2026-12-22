/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.partition.WorldLoopExtension;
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

    private final int[] rates = {
        RatesConfig.PLAYER_RATE_DROP,
        RatesConfig.PLAYER_RATE_DROP_ITEM,
        RatesConfig.PLAYER_DROP_LIMIT,
        RatesConfig.KARMA_RATE_DROP,
        RatesConfig.KARMA_RATE_DROP_ITEM,
        RatesConfig.KARMA_DROP_LIMIT,
        PvpConfig.KARMA_PK_LIMIT
    };
    private final int[] kept = PvpConfig.KARMA_LIST_NONDROPPABLE_ITEMS;
    private final int[] keptOfPets = PvpConfig.KARMA_LIST_NONDROPPABLE_PET_ITEMS;
    private final boolean gameMastersLose = PvpConfig.KARMA_DROP_GM;

    @BeforeEach
    void setUp() {
        rates(new int[] {100, 100, 1, 100, 100, 2, 5});
        PvpConfig.KARMA_LIST_NONDROPPABLE_ITEMS = new int[] {scene.stone.getId()};
        PvpConfig.KARMA_LIST_NONDROPPABLE_PET_ITEMS = new int[0];
        PvpConfig.KARMA_DROP_GM = false;
        when(dead.getLevel()).thenReturn(40);
    }

    @AfterEach
    void tearDown() {
        scene.close();
        rates(rates);
        PvpConfig.KARMA_LIST_NONDROPPABLE_ITEMS = kept;
        PvpConfig.KARMA_LIST_NONDROPPABLE_PET_ITEMS = keptOfPets;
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
    }

    @Nested
    class Fall {
        @ParameterizedTest(name = "{0}: {3}")
        @MethodSource("app.l2nx.highfive.loot.DeathDropsTest#deaths")
        void fall_shouldCostAsManyItemsAsTheRulesSay(
                String name, Consumer<DeathDropsTest> death, boolean byAPlayer, int lost) {
            death.accept(DeathDropsTest.this);

            final long left = WorldLoopExtension.callInPass(() -> {
                for (int i = 0; i < 3; i++) {
                    scene.held.hold(bag, scene.ring, 1);
                }
                DeathDrops.fall(dead, byAPlayer ? killer : monster);
                return (long) bag.getItems().size();
            });

            assertThat(3 - left).isEqualTo(lost);
            assertThat(scene.told.stream().filter("YOU_HAVE_DROPPED_S1"::equals))
                    .hasSize(lost);
        }

        @Test
        void fall_shouldLeaveWhatMayNotBeLost() {
            final String left = WorldLoopExtension.callInPass(() -> {
                scene.held.hold(bag, scene.adena, 100);
                scene.held.hold(bag, scene.bound, 1);
                scene.held.hold(bag, scene.stone, 1);

                DeathDrops.fall(dead, monster);

                return scene.outcome(scene.adena.getId(), bag) + " of "
                        + bag.getItems().size();
            });

            assertThat(left).isEqualTo("bag 100: of 3");
        }

        @Test
        void fall_shouldCostNothing_whenNobodyKilled() {
            WorldLoopExtension.runInPass(() -> {
                scene.held.hold(bag, scene.ring, 1);
                DeathDrops.fall(dead, (Creature) null);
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
                death("a monster, on an event", t -> when(t.dead.isOnEvent()).thenReturn(true), false, 0),
                death("a monster, a game master", t -> when(t.dead.isGM()).thenReturn(true), false, 0),
                death("a monster, a murderer", DeathDropsTest::murderer, false, 2),
                death("a player, an innocent", _ -> {}, true, 0),
                death("a player, a murderer", DeathDropsTest::murderer, true, 2),
                death(
                        "a player, karma but few murders",
                        t -> when(t.dead.getKarma()).thenReturn(100),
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
                        2),
                death(
                        "a pet of an enemy clan, an innocent",
                        t -> {
                            final Clan clan = mock(Clan.class);
                            when(clan.isAtWarWith(anyInt())).thenReturn(true);
                            when(t.killer.getClan()).thenReturn(clan);
                            when(t.dead.getClan()).thenReturn(mock(Clan.class));
                            when(t.dead.getClanId()).thenReturn(CLAN_ID);
                            when(t.monster.controller()).thenReturn(t.killer);
                        },
                        false,
                        0));
    }

    private void murderer() {
        when(dead.getKarma()).thenReturn(1_000);
        when(dead.getPkKills()).thenReturn(5);
    }

    private static Arguments death(String name, Consumer<DeathDropsTest> death, boolean byAPlayer, int lost) {
        return Arguments.of(name, death, byAPlayer, lost);
    }
}
