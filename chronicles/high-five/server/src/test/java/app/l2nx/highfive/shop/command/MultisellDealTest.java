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
package app.l2nx.highfive.shop.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.fame.FameSettings;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.multisell.Entry;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.shop.MultisellGood;
import app.l2nx.highfive.shop.MultisellOffer;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.Points;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.ShopTestObjects;
import app.l2nx.highfive.shop.view.MultisellShown;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("CommunityBoardConfig")
@ResourceLock("GeneralConfig")
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
@ResourceLock("GameSettings.FAME")
class MultisellDealTest {
    private static final int LIST_ID = 1;
    private static final int TOKEN_ID = 20_000_060;
    private static final int SWORD_ID = 20_000_061;
    private static final int MADE_ID = 20_000_062;
    private static final int BLADE_ID = 20_000_063;
    private static final int NPC_HANDLE = 268_435_603;
    private static final int NPC_ID = 30_001;
    private static final int CLAN_ID = 268_439_090;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 100_000);
    private final PlayerInventory inventory = player.getInventory();
    private final EtcItem token = items.template(TOKEN_ID, "is_stackable", true, "weight", 5_000);
    private final Weapon sword = items.weapon(SWORD_ID);
    private final Castle castle = mock(Castle.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final Npc npc = mock(Npc.class);
    private final MultisellData lists = mock(MultisellData.class);
    private final Multisells multisells = ShopTestObjects.multisells();
    private final List<String> actual = new ArrayList<>();
    private final long amountLimit = GeneralConfig.MULTISELL_AMOUNT_LIMIT;
    private ListContainer list;
    private MockedStatic<MultisellData> data;
    private MockedStatic<World> world;

    private final ChangedSetting<FameSettings> maxFame = ChangedSetting.of(GameSettings.FAME, "most=1000");

    @BeforeEach
    void playerFacesAnNpc() {
        GeneralConfig.MULTISELL_AMOUNT_LIMIT = 10_000;
        items.adena();
        items.template(MADE_ID);
        items.weapon(BLADE_ID);
        when(player.isOnline()).thenReturn(true);
        when(limits.admits(PacketLimit.MULTISELL)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);

        when(npc.getObjectId()).thenReturn(NPC_HANDLE);
        when(npc.getId()).thenReturn(NPC_ID);
        when(npc.getCastle()).thenReturn(castle);
        when(npc.canInteract(player)).thenReturn(true);
        when(npc.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE)).thenReturn(true);
        world = mockStatic(World.class, CALLS_REAL_METHODS);
        world.when(() -> World.findObject(NPC_HANDLE)).thenReturn(npc);
        data = mockStatic(MultisellData.class);
        data.when(MultisellData::getInstance).thenReturn(lists);
        WorldLoopExtension.runInPass(() -> items.hold(inventory, token, 5));
    }

    @AfterEach
    void tearDown() {
        data.close();
        world.close();
        items.close();
        GeneralConfig.MULTISELL_AMOUNT_LIMIT = amountLimit;
        maxFame.close();
    }

    @Nested
    class Exchange {
        @Test
        void exchange_shouldTakeThePriceAndPayTheCastleTax_inOneMove() {
            when(npc.isInTown()).thenReturn(true);
            when(castle.getOwnerId()).thenReturn(1);
            when(castle.getTaxRate()).thenReturn(0.1);
            doAnswer(_ -> actual.add(
                            "tax paid, moving " + WorldPartition.writeBehind().isMoving()))
                    .when(castle)
                    .depositTax(30L);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, items.adena(), 1_000);
                offers(List.of(price(TOKEN_ID, 1), adena(100, false), adena(100, true)), List.of(product(TOKEN_ID, 1)));
                list.setApplyTaxes(true);
                open();
                choose(100_000, 3);
                assertThat(inventory.getAdena()).isEqualTo(670);
                assertThat(count(TOKEN_ID)).isEqualTo(5);
            });

            assertThat(actual).containsExactly("tax paid, moving true");
        }

        @Test
        void exchange_shouldCommitTheFamePaidWithTheClanReputationBought_inOneTransaction() {
            final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
            when(transactions.getTransaction(any())).thenAnswer(_ -> {
                actual.add("begin");
                return mock(TransactionStatus.class);
            });
            doAnswer(_ -> actual.add("commit")).when(transactions).commit(any());
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    mock(JdbcTemplate.class), transactions, Runnable::run, new SimpleMeterRegistry()));
            final UUID characterId = EntityIds.next();
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                    .register(new Character(
                            characterId,
                            List.of(new AggregatePart<>(
                                    "fame",
                                    Map.of("fame", 100),
                                    () -> Map.of("fame", 0),
                                    new Recording(),
                                    held -> Map.of())))));
            when(player.getItemHolding()).thenReturn(new ItemHolding(() -> characterId, _ -> {}));
            WorldLoopExtension.runInPass(() -> Fame.set(player, 100));
            final Clan clan = mock(Clan.class);
            doAnswer(_ -> {
                        WorldPartition.writeBehind().linkUnheld(List.of(), new UnheldRow() {
                            @Override
                            public UUID id() {
                                return UUID.randomUUID();
                            }

                            @Override
                            public Write freeze(boolean reconcile) {
                                return () -> {
                                    actual.add("clan");
                                    return () -> {};
                                };
                            }
                        });
                        return null;
                    })
                    .when(clan)
                    .addReputationScore(50);
            when(player.getClan()).thenReturn(clan);
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(Points.FAME.getId(), 100)), List.of(product(Points.CLAN_REPUTATION.getId(), 50)));
                open();
                choose();
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(actual).containsExactly("begin", "character", "clan", "commit");
        }
    }

    @Nested
    class Right {
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"gone", "far", "teleported"})
        void window_shouldBeGone_onceThePlayerHasLeftTheNpc(String reason) {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of());
                open();
                choose();
                assertThat(count(TOKEN_ID)).as("the NPC is there").isEqualTo(4);

                switch (reason) {
                    case "gone" ->
                        world.when(() -> World.findObject(NPC_HANDLE)).thenReturn(null);
                    case "teleported" -> NpcServices.closeAll(player);
                    default ->
                        when(npc.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE))
                                .thenReturn(false);
                }
                choose();
                world.when(() -> World.findObject(NPC_HANDLE)).thenReturn(npc);
                when(npc.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE)).thenReturn(true);
                choose();

                assertThat(count(TOKEN_ID)).isEqualTo(4);
                verify(player, times(2)).tell(ServerText.TALK_TO_THE_NPC_AGAIN);
            });
        }

        /** A cast, a seat, an exchange: the player is still there. */
        @Test
        void window_shouldStay_whileTheNpcOnlyWaits() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of());
                open();
                when(npc.canInteract(player)).thenReturn(false);
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(5);

                when(npc.canInteract(player)).thenReturn(true);
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(4);
            });
        }

        @Test
        void aGameMastersWindow_shouldNeedAGameMaster() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of());
                when(player.isGM()).thenReturn(true);
                multisells.open(null, player, LIST_ID, false);
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(4);

                when(player.isGM()).thenReturn(false);
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(4);
            });
        }

        /** What a member of the clan has open when the castle or fortress is taken, or they lose their rank or their clan. */
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "CASTLE_BLACKSMITH, castle",
            "CASTLE_BLACKSMITH, rank",
            "CASTLE_BLACKSMITH, clan",
            "CASTLE_BLACKSMITH, npc",
            "COURT_MAGICIAN, castle",
            "COURT_MAGICIAN, clan",
            "COURT_MAGICIAN, npc",
            "SUPPORT_UNIT_CAPTAIN, castle",
            "SUPPORT_UNIT_CAPTAIN, clan",
            "SUPPORT_UNIT_CAPTAIN, npc"
        })
        void theRightToTheListOfAResidence_shouldBeAskedAtEachDeal(ShopTerms terms, String lost) {
            when(castle.getOwnerId()).thenReturn(CLAN_ID);
            when(player.getClan()).thenReturn(mock(Clan.class));
            when(player.getClanId()).thenReturn(CLAN_ID);
            when(player.hasAccess(ClanAccess.CASTLE_MANOR)).thenReturn(true);
            final Clan owners = mock(Clan.class);
            when(owners.getId()).thenAnswer(_ -> castle.getOwnerId());
            final Fort fort = mock(Fort.class);
            when(fort.getOwnerClan()).thenAnswer(_ -> castle.getOwnerId() == 0 ? null : owners);
            when(npc.getFort()).thenReturn(fort);

            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of());
                assertThat(multisells.open(npc, player, LIST_ID, false, terms)).isTrue();
                choose();
                assertThat(count(TOKEN_ID)).as("with the right").isEqualTo(4);

                switch (lost) {
                    case "castle" -> when(castle.getOwnerId()).thenReturn(CLAN_ID + 1);
                    case "rank" -> when(player.hasAccess(any())).thenReturn(false);
                    case "clan" -> {
                        when(player.getClan()).thenReturn(null);
                        when(player.getClanId()).thenReturn(0);
                        when(castle.getOwnerId()).thenReturn(0);
                    }
                    default -> world.when(() -> World.findObject(NPC_HANDLE)).thenReturn(null);
                }
                choose();

                assertThat(count(TOKEN_ID)).isEqualTo(4);
                verify(player).tell(ServerText.TALK_TO_THE_NPC_AGAIN);
                if (!lost.equals("npc")) {
                    assertThat(multisells.open(npc, player, LIST_ID, false, terms))
                            .isFalse();
                }
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(4);
            });
        }

        @ParameterizedTest(name = "allowed NPC {0}, game master {1}")
        @CsvSource({"30001, false, 4", "30002, false, 5", "30002, true, 4"})
        void open_shouldShowTheListsOfThisNpc_andAllToAGameMaster(int allowed, boolean gameMaster, int left) {
            when(player.isGM()).thenReturn(gameMaster);

            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of());
                final ListContainer ofOneNpc = new ListContainer(LIST_ID);
                ofOneNpc.allowNpc(allowed);
                ofOneNpc.getEntries().addAll(list.getEntries());
                when(lists.getList(LIST_ID)).thenReturn(ofOneNpc);
                open();
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(left);
            });
        }

        @ParameterizedTest(name = "fights: {0}")
        @CsvSource({"true, 5", "false, 4"})
        void aListOfTheBoard_shouldObeyTheRulesOfTheBoard(boolean fights, int left) {
            final boolean board = CommunityBoardConfig.CUSTOM_CB_ENABLED;
            final boolean shops = CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS;
            final boolean combatDisabled = CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED;
            CommunityBoardConfig.CUSTOM_CB_ENABLED = true;
            CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS = true;
            CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED = true;
            try {
                WorldLoopExtension.runInPass(() -> {
                    offers(List.of(price(TOKEN_ID, 1)), List.of());
                    multisells.open(null, player, LIST_ID, false);
                    when(player.isInCombat()).thenReturn(fights);
                    choose();
                    assertThat(count(TOKEN_ID)).isEqualTo(left);
                });
            } finally {
                CommunityBoardConfig.CUSTOM_CB_ENABLED = board;
                CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS = shops;
                CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED = combatDisabled;
            }
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"new tax", "lists reloaded"})
        void window_shouldComeAnew_whenItIsOld(String change) {
            when(npc.isInTown()).thenReturn(true);
            when(castle.getOwnerId()).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1), adena(100, true)), List.of());
                list.setApplyTaxes(true);
                open();
                if (change.equals("new tax")) {
                    when(castle.getTaxRate()).thenReturn(0.1);
                } else {
                    offers(List.of(price(TOKEN_ID, 2)), List.of());
                }

                choose();

                assertThat(count(TOKEN_ID)).isEqualTo(5);
                verify(player).tell(ServerText.STORE_HAS_CHANGED);
                verify(player, times(2)).tell(isA(MultisellShown.class));
            });
        }
    }

    @Nested
    class Refusal {
        @Test
        void exchange_shouldDoNothingAndKeepTheWindow_whenThePlayerIsDead() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 5)), List.of());
                open();
                when(player.isAlikeDead()).thenReturn(true);
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(5);

                when(player.isAlikeDead()).thenReturn(false);
                choose();
                assertThat(count(TOKEN_ID)).isZero();
            });
        }

        @Test
        void exchange_shouldAskForTheWholeWeight_whenItIsMoreThanAnIntHolds() {
            exchange(List.of(price(TOKEN_ID, 5)), List.of(product(TOKEN_ID, 1_000_000)));

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT);
        }

        @Test
        void exchange_shouldTakeNothing_whenTheAdenaItSellsWouldPassTheLimit() {
            final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=100");
            try {
                exchange(List.of(price(TOKEN_ID, 5)), List.of(product(Inventory.ADENA_ID, 101)));
            } finally {
                maxAdena.close();
            }

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        }

        /** Ten thousand swords would be as many transfers to plan. */
        @ParameterizedTest(name = "{0} of what stacks: {1}")
        @CsvSource({"10000, false", "2, false", "10001, true"})
        void exchange_shouldPlanNothing_forMoreThanCanBeHad(long amount, boolean stacks) {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of(product(stacks ? TOKEN_ID : MADE_ID, 1)));
                open();
                choose(100_000, amount);
                assertThat(count(TOKEN_ID)).isEqualTo(5);
            });

            verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
        }

        @Test
        void exchange_shouldTakeNothing_forALineThatIsNotThere() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of());
                open();
                choose(200_000, 1);
                assertThat(count(TOKEN_ID)).isEqualTo(5);
            });

            verify(player).tell(ServerText.STORE_HAS_CHANGED);
        }

        @ParameterizedTest(name = "{0} and {1}, {2} times")
        @CsvSource({"2147483647, 0, 2", "2147483647, 1, 1", "1000000, 0, 10000"})
        void exchange_shouldRefuseAPriceThatNoIntHolds(long first, long second, long amount) {
            exchange(
                    second == 0
                            ? List.of(price(TOKEN_ID, first))
                            : List.of(price(TOKEN_ID, first), price(TOKEN_ID, second)),
                    List.of(product(TOKEN_ID, 1)),
                    amount);

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
        }

        @Test
        void exchange_shouldRefuseAClickTooSoon_andKeepTheWindow() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(TOKEN_ID, 1)), List.of());
                open();
                when(limits.admits(PacketLimit.MULTISELL)).thenReturn(false);
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(5);
                verify(player).tell(ServerText.BUYING_TOO_FAST);

                when(limits.admits(PacketLimit.MULTISELL)).thenReturn(true);
                choose();
                assertThat(count(TOKEN_ID)).isEqualTo(4);
            });
        }
    }

    /** Points are no items: what does not fit under their maximum is lost. */
    @Nested
    class PointsForTokens {
        private int fame() {
            return WorldLoopExtension.callInPass(() -> Fame.of(player));
        }

        @Test
        void exchange_shouldTakeNothing_whenNoPointFits() {
            WorldLoopExtension.runInPass(() -> Fame.set(player, 1_000));

            exchange(List.of(price(TOKEN_ID, 5)), List.of(product(Points.FAME.getId(), 100)));

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            assertThat(fame()).isEqualTo(1_000);
            verify(player).tell(ServerText.NO_ROOM_FOR_POINTS);
        }

        @Test
        void exchange_shouldFillThePointsUp_whenSomeFit() {
            WorldLoopExtension.runInPass(() -> Fame.set(player, 999));

            exchange(List.of(price(TOKEN_ID, 1)), List.of(product(Points.FAME.getId(), 600_000_000)), 5);

            assertThat(held(TOKEN_ID)).isZero();
            assertThat(fame()).isEqualTo(1_000);
        }

        @Test
        void exchange_shouldTakeNothing_forTheReputationOfNoClan() {
            exchange(List.of(price(TOKEN_ID, 5)), List.of(product(Points.CLAN_REPUTATION.getId(), 50)));

            assertThat(held(TOKEN_ID)).isEqualTo(5);
        }

        @Test
        void exchange_shouldTakeNoFame_whenTheBagIsFull() {
            WorldLoopExtension.runInPass(() -> Fame.set(player, 1_000));
            when(player.getInventoryLimit()).thenReturn(1);

            exchange(List.of(price(Points.FAME.getId(), 100)), List.of(product(MADE_ID, 1)));

            assertThat(fame()).isEqualTo(1_000);
            verify(player).tell(MessageKey.YOUR_INVENTORY_IS_FULL);
        }

        @ParameterizedTest(name = "leader {0}, reputation {1}")
        @CsvSource({"true, 100, 4", "true, 99, 5", "false, 100, 5"})
        void exchange_shouldTakeTheReputationOfTheClan_fromItsLeader(boolean leader, int reputation, int left) {
            final Clan clan = mock(Clan.class);
            when(clan.getReputationScore()).thenReturn(reputation);
            when(player.getClan()).thenReturn(clan);
            when(player.isClanLeader()).thenReturn(leader);

            exchange(
                    List.of(price(TOKEN_ID, 1), price(Points.CLAN_REPUTATION.getId(), 100)),
                    List.of(product(MADE_ID, 1)));

            assertThat(held(TOKEN_ID)).isEqualTo(left);
            verify(clan, times(left == 4 ? 1 : 0)).takeReputationScore(100);
        }
    }

    @Nested
    class Swords {
        @Test
        void exchange_shouldTakeThePlainestFirst() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(SWORD_ID, 1)), List.of());
                final Item best = enchanted(7);
                final Item augmented = enchanted(3);
                augmented.setAugmentation(new Augmentation(77));
                final Item withFire = enchanted(3);
                withFire.setElementAttr(Elementals.FIRE, 60);
                final Item plain = enchanted(3);
                final Item worn = enchanted(0);
                worn.setItemLocation(ItemLocation.PAPERDOLL);
                open();

                for (Item next : List.of(plain, withFire, augmented, best)) {
                    choose();
                    assertThat(inventory.getAllItemsByItemId(SWORD_ID)).doesNotContain(next);
                }
                choose();
                assertThat(inventory.getAllItemsByItemId(SWORD_ID)).containsExactly(worn);
            });
        }

        @Test
        void exchange_shouldTakeNothing_whenOneOfTwoIsMissing() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(SWORD_ID, 1), price(SWORD_ID, 1)), List.of());
                enchanted(0);
                open();
                choose();
                assertThat(count(SWORD_ID)).isEqualTo(1);
            });
        }

        @Test
        void ownItems_shouldBeShownWithTheirLook_andGoThemselves() {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(SWORD_ID, 1), price(TOKEN_ID, 2)), List.of(product(BLADE_ID, 1)));
                list.setMaintainEnchantment(true);
                final Item shown = enchanted(4);
                shown.setAugmentation(new Augmentation(77));
                shown.setElementAttr(Elementals.FIRE, 60);
                final Item twin = enchanted(4);
                multisells.open(npc, player, LIST_ID, true);

                final MultisellOffer offer = offersShown().getFirst();
                assertThat(offer.entryId()).isEqualTo(100_004);
                assertThat(offer.price())
                        .extracting(MultisellGood::enchantLevel)
                        .containsExactly(4, 0);
                assertThat(offer.products().getFirst().like()).isEqualTo(ItemViews.of(shown));

                choose(100_004, 1);

                assertThat(inventory.getAllItemsByItemId(SWORD_ID)).containsExactly(twin);
                final Item made = inventory.getItemByItemId(BLADE_ID);
                assertThat(made.getEnchantLevel()).isEqualTo(4);
                assertThat(made.getAugmentation().getAugmentationId()).isEqualTo(77);
                assertThat(made.getElementals()[0].getValue()).isEqualTo(60);

                choose(100_004, 1);
                assertThat(inventory.getAllItemsByItemId(SWORD_ID))
                        .as("the shown one is gone")
                        .containsExactly(twin);
                verify(player).tell(ServerText.STORE_HAS_CHANGED);
            });
        }

        /** Another NPC may change the item while the window is open. */
        @ParameterizedTest
        @ValueSource(strings = {"enchant", "augmentation", "attributes", "worn"})
        void ownItems_shouldBeShownAnew_whenTheItemHasChanged(String what) {
            WorldLoopExtension.runInPass(() -> {
                offers(List.of(price(SWORD_ID, 1)), List.of(product(BLADE_ID, 1)));
                list.setMaintainEnchantment(true);
                final Item shown = enchanted(4);
                final Item twin = enchanted(4);
                multisells.open(npc, player, LIST_ID, true);
                switch (what) {
                    case "enchant" -> shown.setEnchantLevel(5);
                    case "augmentation" -> shown.setAugmentation(new Augmentation(77));
                    case "attributes" -> shown.setElementAttr(Elementals.FIRE, 60);
                    default -> shown.setItemLocation(ItemLocation.PAPERDOLL);
                }

                choose(100_004, 1);

                assertThat(inventory.getAllItemsByItemId(SWORD_ID)).containsExactly(shown, twin);
                verify(player).tell(ServerText.STORE_HAS_CHANGED);
                assertThat(offersShown())
                        .extracting(line -> line.price().getFirst().like().handle())
                        .containsExactly((what.equals("worn") ? twin : shown).getObjectId());
            });
        }

        @Test
        void exchange_shouldOnlyAskForWhatIsKept() {
            final boolean recipes = PlayerConfig.ALT_BLACKSMITH_USE_RECIPES;
            PlayerConfig.ALT_BLACKSMITH_USE_RECIPES = false;
            try {
                WorldLoopExtension.runInPass(() -> {
                    offers(List.of(new Ingredient(SWORD_ID, 1, 0, false, true)), List.of(product(TOKEN_ID, 1)));
                    open();
                    choose();
                    assertThat(count(TOKEN_ID)).as("without the tool").isEqualTo(5);

                    enchanted(0);
                    choose();
                    assertThat(count(TOKEN_ID)).isEqualTo(6);
                    assertThat(count(SWORD_ID)).isEqualTo(1);
                });
            } finally {
                PlayerConfig.ALT_BLACKSMITH_USE_RECIPES = recipes;
            }
        }

        private Item enchanted(int level) {
            final Item item = items.hold(inventory, sword, 1);
            item.setEnchantLevel(level);
            return item;
        }
    }

    private static Ingredient price(int id, long count) {
        return new Ingredient(id, count, 0, false, false);
    }

    private static Ingredient adena(long count, boolean tax) {
        return new Ingredient(Inventory.ADENA_ID, count, 0, tax, false);
    }

    private static Ingredient product(int id, long count) {
        return new Ingredient(id, count, 0, false, false);
    }

    /** One line; a second call is a reload. */
    private void offers(List<Ingredient> price, List<Ingredient> products) {
        list = new ListContainer(LIST_ID);
        list.allowNpc(-1);
        final Entry entry = new Entry(1);
        price.forEach(entry::addIngredient);
        products.forEach(entry::addProduct);
        list.getEntries().add(entry);
        when(lists.getList(LIST_ID)).thenReturn(list);
    }

    private void open() {
        multisells.open(npc, player, LIST_ID);
    }

    private void exchange(List<Ingredient> price, List<Ingredient> products) {
        exchange(price, products, 1);
    }

    private void exchange(List<Ingredient> price, List<Ingredient> products, long amount) {
        WorldLoopExtension.runInPass(() -> {
            offers(price, products);
            open();
            choose(100_000, amount);
        });
    }

    private void choose() {
        choose(100_000, 1);
    }

    private void choose(int entry, long amount) {
        new ExchangeByListHandler(multisells).handle(player, new ExchangeByList(LIST_ID, entry, amount));
    }

    private List<MultisellOffer> offersShown() {
        final ArgumentCaptor<ViewEvent> told = ArgumentCaptor.forClass(ViewEvent.class);
        verify(player, atLeastOnce()).tell(told.capture());
        return told.getAllValues().stream()
                .filter(MultisellShown.class::isInstance)
                .map(MultisellShown.class::cast)
                .toList()
                .getLast()
                .offers();
    }

    private long count(int itemId) {
        return inventory.getInventoryItemCount(itemId, -1);
    }

    private long held(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> count(itemId));
    }

    private record Character(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private final class Recording implements PartWriter<Integer> {
        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            actual.add("character");
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }
}
