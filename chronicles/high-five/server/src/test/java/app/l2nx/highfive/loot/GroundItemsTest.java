/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LyingItems;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.CombatFlag;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.repository.siege.FortSiegeCourseRepository;
import app.l2nx.highfive.repository.siege.FortSiegeHeadquartersRepository;
import app.l2nx.highfive.repository.siege.FortSiegeRuinRepository;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.siege.repository.FortSiegeClanRepository;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

/** One table of cases, played by a player and by a pet: where the item ends up, and what everybody is told. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.LOOT")
@ResourceLock("GameSettings.ITEM")
class GroundItemsTest {
    private static final int STRANGER = 268_300_001;

    private final LootScene scene = new LootScene();
    private final Player player = scene.player;
    private final Weapon sword =
            scene.held.known(new Weapon(new StatSet(Map.of("item_id", 20_000_065, "name", "Sword"))));
    private final MockedStatic<Exchanges> exchanges = scene.bridge(Exchanges.class);
    private final Pet pet = mock(Pet.class);
    private final PetInventory petBag = new PetInventory(pet);
    private ItemContainer bag;

    @BeforeEach
    void setUp() {
        final IItemHandler herbHandler = mock(IItemHandler.class);
        when(herbHandler.onItemUse(any(), any(), anyBoolean())).thenAnswer(_ -> scene.told.add("the herb acts"));
        final ItemHandler handlers = mock(ItemHandler.class);
        when(handlers.getHandler(any(EtcItem.class))).thenReturn(herbHandler);
        scene.bind(ItemHandler.class, ItemHandler::getInstance, handlers);

        when(player.getAI()).thenReturn(mock(PlayerAI.class));
        when(pet.getOwner()).thenReturn(player);
        when(pet.getAI()).thenReturn(mock(CreatureAI.class));
        when(pet.getInventoryLimit()).thenReturn(LootScene.SLOTS);
        when(pet.getMaxLoad()).thenReturn(1000);
        when(pet.controller()).thenReturn(player);
        when(pet.getInventory()).thenReturn(petBag);
    }

    @AfterEach
    void tearDown() {
        scene.close();
    }

    @Nested
    class Take {
        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.loot.GroundItemsTest#cases")
        void take_shouldEndAsTheTableSays_whenAPlayerTakesIt(Case theCase) {
            assertThat(play(theCase, player, player.getInventory())).isEqualTo(theCase.byPlayer());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.loot.GroundItemsTest#cases")
        void take_shouldEndAsTheTableSays_whenAPetTakesIt(Case theCase) {
            assertThat(play(theCase, pet, petBag)).isEqualTo(theCase.byPet());
        }

        @Test
        void take_shouldGiveItToAnybody_whenTheProtectionHasEnded() {
            final GroundItem ground = WorldLoopExtension.callInPass(() -> protectedFor(mock(Player.class)));

            WorldLoopExtension.passAfter(Duration.ofSeconds(15));
            WorldLoopExtension.runInPass(() -> GroundItems.take(player, ground));

            WorldLoopExtension.runInPass(
                    () -> assertThat(player.getInventory().getItems()).containsExactly(ground.item()));
        }
    }

    @Nested
    class Limits {
        private final int ofACharacter = GeneralConfig.MAX_DROPPED_ITEMS_PER_PLAYER;
        private final int ofAPlace = GeneralConfig.MAX_DROPPED_ITEMS_PER_REGION;
        private final int destroyedAfter = GeneralConfig.AUTODESTROY_ITEM_AFTER;

        @BeforeEach
        void twoOfEach() {
            GeneralConfig.MAX_DROPPED_ITEMS_PER_PLAYER = 0;
            GeneralConfig.MAX_DROPPED_ITEMS_PER_REGION = 2;
            GeneralConfig.AUTODESTROY_ITEM_AFTER = 600;
            when(player.getCharacterId()).thenReturn(new UUID(0, 1));
            when(scene.member.getCharacterId()).thenReturn(new UUID(0, 2));
        }

        @AfterEach
        void restoreTheSettings() {
            GeneralConfig.MAX_DROPPED_ITEMS_PER_PLAYER = ofACharacter;
            GeneralConfig.MAX_DROPPED_ITEMS_PER_REGION = ofAPlace;
            GeneralConfig.AUTODESTROY_ITEM_AFTER = destroyedAfter;
        }

        @Test
        void refusalOf_shouldLetACharacterLeaveSoMany_whereverTheyLie_untilOneIsTaken() {
            GeneralConfig.MAX_DROPPED_ITEMS_PER_PLAYER = 2;
            GeneralConfig.MAX_DROPPED_ITEMS_PER_REGION = 0;

            WorldLoopExtension.runInPass(() -> {
                final GroundItem first = laidBy(player, 10);
                assertThat(refusal(player, 10)).isNull();
                laidBy(player, 50_000);

                assertThat(refusal(player, 10)).isEqualTo(ServerText.TOO_MUCH_ON_THE_GROUND);
                assertThat(refusal(scene.member, 10)).isNull();

                first.decayMe();
                assertThat(refusal(player, 10)).isNull();
            });
        }

        @Test
        void refusalOf_shouldLetSoManyLieInAPlace_whoeverLaidThemDown() {
            WorldLoopExtension.runInPass(() -> {
                laidBy(player, 10);
                laidBy(scene.member, 20);

                assertThat(refusal(player, 10)).isEqualTo(ServerText.TOO_MUCH_IN_THIS_PLACE);
                assertThat(refusal(player, 50_000)).as("elsewhere").isNull();
                when(player.getInstanceId()).thenReturn(7);
                assertThat(refusal(player, 10)).as("in a room of its own").isNull();
            });
        }

        /** Or whoever fills the place first would lose nothing by dying there. */
        @Test
        void putAtTheFeet_shouldLetItFallForAWhile_whenNoMoreMayBeLaidDownThere() {
            // Far from the border of a region, as it falls somewhere beside the player.
            when(player.getX()).thenReturn(1_000);
            when(player.getY()).thenReturn(1_000);
            WorldLoopExtension.runInPass(() -> {
                final GroundItem early =
                        GroundItems.putAtTheFeet(player, scene.held.hold(bag(), scene.ring, 1), player);
                assertThat(early.isSparedByAutoDestroy()).isTrue();
                laidBy(scene.member, 1_000);

                final GroundItem late = GroundItems.putAtTheFeet(player, scene.held.hold(bag(), scene.ring, 1), player);

                assertThat(late.isSpawned()).isTrue();
                assertThat(late.isSparedByAutoDestroy()).isFalse();
            });
            verify(player)
                    .tell(ServerTextShown.builder(ServerText.DROPPED_ITEM_VANISHES)
                            .number(10)
                            .build());
        }

        /** It never was in the bag. */
        @Test
        void createAtTheFeet_shouldLeaveTheThingOfAMonster_whichCountsForNobody() {
            WorldLoopExtension.runInPass(() -> {
                GroundItems.createAtTheFeet(player, scene.ring, 5, null);

                final List<GroundItem> lying = LootScene.onTheGround().toList();
                assertThat(lying)
                        .hasSize(5)
                        .noneMatch(GroundItem::isSparedByAutoDestroy)
                        .allMatch(ground -> ground.getDropProtection().isProtected());
                assertThat(LyingItems.of(player.getCharacterId())).isZero();
                assertThat(refusal(player, 0)).isNull();
            });
        }

        private PlayerInventory bag() {
            return player.getInventory();
        }

        private ServerText refusal(Player owner, int x) {
            return GroundItems.refusalOf(owner, x, 20, 30);
        }

        private GroundItem laidBy(Player owner, int x) {
            return GroundItem.lay(
                    new Item(scene.held.registry().handleOf(EntityIds.next()), scene.ring), owner, x, 20, 30);
        }
    }

    @Nested
    class TakeAFlagOfAFort {
        private static final int FORT_ID = 101;

        private final CombatFlag flag = new CombatFlag(FORT_ID, 10, 20, 30, 0, 9819);

        @BeforeEach
        void aSiegeOfAFort() {
            scene.held.template(9819, "is_dropable", false);
            final Clan clan = mock(Clan.class);
            when(player.isClanLeader()).thenReturn(true);
            when(player.getClan()).thenReturn(clan);
            final FortSiege siege = mock(FortSiege.class);
            when(siege.isInProgress()).thenReturn(true);
            when(siege.getAttackerClan(clan)).thenReturn(mock(SiegeClan.class));
            final Fort fort = mock(Fort.class);
            when(fort.getResidenceId()).thenReturn(FORT_ID);
            when(fort.getSiege()).thenReturn(siege);
            final FortManager forts = mock(FortManager.class);
            when(forts.getFort(player)).thenReturn(fort);
            scene.bind(FortManager.class, FortManager::getInstance, forts);

            final FortSiegeManager sieges = new FortSiegeManager(
                    mock(FortSiegeClanRepository.class),
                    mock(FortSiegeCourseRepository.class),
                    mock(FortSiegeRuinRepository.class),
                    mock(FortSiegeHeadquartersRepository.class),
                    mock(JdbcAggregateOperations.class));
            LootScene.set(FortSiegeManager.class, "flagList", sieges, Int2ObjectMaps.singleton(FORT_ID, List.of(flag)));
            LootScene.usePickUpRules(sieges);
        }

        /** In the bag nobody would find it again, and the fort would be without a flag. */
        @Test
        void take_shouldLeaveTheFlagOnTheGround_whenTheLeaderIsMounted() {
            when(player.isMounted()).thenReturn(true);

            final String outcome = WorldLoopExtension.callInPass(() -> {
                flag.spawnMe();
                GroundItems.take(player, flag.lying());
                return scene.outcome(9819, player.getInventory());
            });

            assertThat(outcome)
                    .isEqualTo("ground 1: cancelled, YOU_DO_NOT_MEET_THE_REQUIRED_CONDITION_TO_EQUIP_THAT_ITEM");
        }
    }

    @Nested
    class TakeACursedWeapon {
        @Test
        void take_shouldLeaveTheWeaponOnTheGround_whenThePlayerCannotGetOffTheMount() {
            final CursedWeaponsManager weapons = new CursedWeaponsManager(null, null, null, null, null, null, null);
            LootScene.set(
                    CursedWeaponsManager.class,
                    "cursedWeapons",
                    weapons,
                    Int2ObjectMaps.singleton(scene.ring.getId(), mock(CursedWeapon.class)));
            LootScene.usePickUpRules(weapons);
            when(player.isMounted()).thenReturn(true);

            final String outcome = WorldLoopExtension.callInPass(() -> {
                try (MockedStatic<Mounts> mounts = mockStatic(Mounts.class)) {
                    mounts.when(() -> Mounts.dismount(player)).thenReturn(false);
                    GroundItems.take(player, onTheGround(scene.ring, 1));
                }
                return scene.outcome(scene.ring.getId(), player.getInventory());
            });

            assertThat(outcome).isEqualTo("ground 1: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1");
        }
    }

    /** What is gained commits with whoever put the item down, or a crash between the two loses it or doubles it. */
    @Nested
    class TakeInOneSave {
        private final Player dropper = scene.held.player(LootScene.SLOTS, LootScene.SLOTS, 1000);

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void take_shouldSaveTheMasterOfTheBagWithTheDropper(boolean byPet) {
            assertThat(linkedAfter(byPet, () -> droppedBy(dropper))).containsExactlyInAnyOrder(dropper, player);
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void take_shouldSaveTheMemberThePartyChoseWithTheDropper(boolean byPet) {
            assertThat(linkedAfter(byPet, () -> {
                        scene.inAParty(PartyDistributionType.RANDOM);
                        scene.fill(player.getInventory());
                        return droppedBy(dropper);
                    }))
                    .containsExactlyInAnyOrder(dropper, scene.member);
        }

        @Test
        void take_shouldSaveNobodyTogether_whenAPartySharesAFreshDrop() {
            assertThat(linkedAfter(false, () -> {
                        scene.inAParty(PartyDistributionType.RANDOM);
                        return onTheGround(scene.adena, 100);
                    }))
                    .isEmpty();
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void take_shouldSaveTheReceiverAtOnce_whenAnEpicLeftIt(boolean byPet) {
            assertThat(linkedAfter(byPet, () -> leftBy(mock(GrandBoss.class)))).containsExactly(player);
            assertThat(linkedAfter(byPet, () -> leftBy(mock(RaidBoss.class)))).isEmpty();
        }

        @Test
        void take_shouldSaveEveryMemberAtOnce_whenAPartySharesTheAdenaOfAnEpic() {
            assertThat(linkedAfter(false, () -> {
                        scene.inAParty(PartyDistributionType.RANDOM);
                        return GroundItems.dropAt(mock(GrandBoss.class), player, scene.adena.getId(), 100, 10, 20, 30);
                    }))
                    .containsExactly(player, scene.member);
        }

        private GroundItem leftBy(Npc boss) {
            return GroundItems.dropAt(boss, player, scene.ring.getId(), 1, 10, 20, 30);
        }

        @Test
        void take_shouldSaveThePlayerWithWhatTheRuleKeeps_whenAMonsterDroppedTheItem() {
            assertThat(linkedAfter(false, () -> {
                        final GroundItem weapon = cursed(onTheGround(scene.ring, 1));
                        doAnswer(_ -> {
                                    WorldPartition.writeBehind()
                                            .join(dropper.getItemHolding().characterId());
                                    return null;
                                })
                                .when(scene.cursedWeapons)
                                .pickedUp(player, weapon.item());
                        return weapon;
                    }))
                    .containsExactlyInAnyOrder(dropper, player);
        }

        @Test
        void take_shouldEndTheHireInOneMove_whenItIsTheTicketOfAMercenary() {
            final List<Boolean> moving = WorldLoopExtension.callInPass(() -> {
                final List<Boolean> seen = new ArrayList<>();
                final MercTicketManager mercenaries = MercTicketManager.getInstance();
                when(mercenaries.getTicketCastleId(scene.ring.getId())).thenReturn(1);
                final GroundItem ticket = onTheGround(scene.ring, 1);
                doAnswer(_ -> seen.add(WorldPartition.writeBehind().isMoving()))
                        .when(mercenaries)
                        .removeTicket(ticket);
                GroundItems.take(player, ticket);
                return seen;
            });

            assertThat(moving).containsExactly(true);
        }

        private GroundItem droppedBy(Player owner) {
            return GroundItem.lay(
                    new Item(scene.held.registry().handleOf(EntityIds.next()), scene.ring), owner, 10, 20, 30);
        }

        private List<Player> linkedAfter(boolean byPet, Supplier<GroundItem> ground) {
            return WorldLoopExtension.callInPass(() -> {
                GroundItems.take(byPet ? pet : player, ground.get());
                return Stream.of(dropper, player, scene.member)
                        .filter(each -> WorldPartition.writeBehind()
                                .isLinked(each.getItemHolding().characterId()))
                        .toList();
            });
        }
    }

    static Stream<Arguments> cases() {
        return Stream.of(
                row(
                        "a free item",
                        t -> t.onTheGround(t.scene.ring, 1),
                        "bag 1: YOU_HAVE_OBTAINED_S1",
                        "bag 1: YOUR_PET_PICKED_UP_S1"),
                row(
                        "an enchanted item",
                        t -> {
                            final GroundItem item = t.onTheGround(t.scene.ring, 1);
                            item.item().setEnchantLevel(3);
                            return item;
                        },
                        "bag 1: YOU_HAVE_OBTAINED_A_S1_S2",
                        "bag 1: YOUR_PET_PICKED_UP_S1_S2"),
                row(
                        "a weapon",
                        t -> t.onTheGround(t.sword, 1),
                        "bag 1: ATTENTION_C1_HAS_PICKED_UP_S2, YOU_HAVE_OBTAINED_S1",
                        "bag 1: YOUR_PET_PICKED_UP_S1"),
                row(
                        "more of a stack it holds",
                        t -> {
                            t.scene.held.hold(t.bag, t.scene.potion, 3);
                            return t.onTheGround(t.scene.potion, 5);
                        },
                        "bag 8: YOU_HAVE_OBTAINED_S2_S1",
                        "bag 8: YOUR_PET_PICKED_UP_S2_S1_S"),
                row(
                        "the first adena",
                        t -> t.onTheGround(t.scene.adena, 100),
                        "bag 100: ADENA_EARNED",
                        "bag 100: YOUR_PET_PICKED_UP_S1_ADENA"),
                row(
                        "more adena",
                        t -> {
                            t.scene.held.hold(t.bag, t.scene.adena, 50);
                            return t.onTheGround(t.scene.adena, 100);
                        },
                        "bag 150: ADENA_EARNED",
                        "bag 150: YOUR_PET_PICKED_UP_S1_ADENA"),
                row(
                        "more adena than fits",
                        t -> {
                            t.scene.held.hold(t.bag, t.scene.adena, 950);
                            return t.onTheGround(t.scene.adena, 100);
                        },
                        "ground 100 and bag 950: cancelled, YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT",
                        "ground 100 and bag 950: cancelled, YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT"),
                row(
                        "adena, one of the party cannot hold their share",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.held.hold(t.scene.member.getInventory(), t.scene.adena, 980);
                            return t.onTheGround(t.scene.adena, 100);
                        },
                        "bag 100 and member 980:"
                                + " member: YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT, ADENA_EARNED",
                        "player 100 and member 980: member: YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT,"
                                + " YOUR_PET_PICKED_UP_S1_ADENA, ADENA_EARNED"),
                row(
                        "adena, nobody of the party can hold it",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.held.hold(t.player.getInventory(), t.scene.adena, 950);
                            t.scene.held.hold(t.scene.member.getInventory(), t.scene.adena, 980);
                            return t.onTheGround(t.scene.adena, 100);
                        },
                        "ground 100 and bag 950 and member 980:"
                                + " member: YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT,"
                                + " YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT, cancelled",
                        "ground 100 and player 950 and member 980:"
                                + " member: YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT,"
                                + " YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT, cancelled"),
                row(
                        "protected for another",
                        t -> t.protectedFor(mock(Player.class)),
                        "ground 1 protected: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1",
                        "ground 1 protected: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1"),
                row(
                        "protected for the player",
                        t -> t.protectedFor(t.player),
                        "bag 1: YOU_HAVE_OBTAINED_S1",
                        "bag 1: YOUR_PET_PICKED_UP_S1"),
                row(
                        "an item of another",
                        t -> t.leftTo(STRANGER, t.onTheGround(t.scene.ring, 1)),
                        "ground 1: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1",
                        "ground 1: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1"),
                row(
                        "a stack of another",
                        t -> t.leftTo(STRANGER, t.onTheGround(t.scene.potion, 5)),
                        "ground 5: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S2_S1_S",
                        "ground 5: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S2_S1_S"),
                row(
                        "adena of another",
                        t -> t.leftTo(STRANGER, t.onTheGround(t.scene.adena, 100)),
                        "ground 100: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1_ADENA",
                        "ground 100: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1_ADENA"),
                row(
                        "an item of a party member, finders keepers",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.FINDERS_KEEPERS);
                            when(t.player.isInLooterParty(STRANGER)).thenReturn(true);
                            return t.leftTo(STRANGER, t.onTheGround(t.scene.ring, 1));
                        },
                        "bag 1: YOU_HAVE_OBTAINED_S1, member: C1_HAS_OBTAINED_S2",
                        "bag 1: YOUR_PET_PICKED_UP_S1"),
                row(
                        "more of a stack it holds, a party of finders keepers",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.FINDERS_KEEPERS);
                            t.scene.held.hold(t.bag, t.scene.potion, 3);
                            return t.onTheGround(t.scene.potion, 5);
                        },
                        "bag 8: YOU_HAVE_OBTAINED_S2_S1, member: C1_HAS_OBTAINED_S3_S2",
                        "bag 8: YOUR_PET_PICKED_UP_S2_S1_S"),
                row(
                        "no room",
                        t -> {
                            t.scene.fill(t.bag);
                            return t.onTheGround(t.scene.ring, 1);
                        },
                        "ground 1: cancelled, YOUR_INVENTORY_IS_FULL",
                        "ground 1: cancelled, YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS"),
                row(
                        "no room, a party of finders keepers",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.FINDERS_KEEPERS);
                            t.scene.fill(t.bag);
                            return t.onTheGround(t.scene.ring, 1);
                        },
                        "ground 1: cancelled, YOUR_INVENTORY_IS_FULL",
                        "ground 1: cancelled, YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS"),
                row(
                        "no room, a party that shares",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.fill(t.player.getInventory());
                            return t.onTheGround(t.scene.ring, 1);
                        },
                        "member 1: member: YOU_HAVE_OBTAINED_S1, C1_HAS_OBTAINED_S2",
                        "member 1: YOUR_PET_PICKED_UP_S1, member: YOU_HAVE_OBTAINED_S1, C1_HAS_OBTAINED_S2"),
                row(
                        "no room in the whole party",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            t.scene.fill(t.player.getInventory());
                            t.scene.fill(t.scene.member.getInventory());
                            return t.onTheGround(t.scene.ring, 1);
                        },
                        "ground 1: cancelled, YOUR_INVENTORY_IS_FULL",
                        "ground 1: cancelled, YOUR_INVENTORY_IS_FULL"),
                row(
                        "an item somebody else has taken",
                        t -> {
                            final GroundItem item = t.onTheGround(t.scene.ring, 1);
                            item.pickUp(t.scene.member);
                            return item;
                        },
                        "nowhere: cancelled",
                        "nowhere: cancelled"),
                row(
                        "the picker is dead",
                        t -> {
                            when(t.player.isAlikeDead()).thenReturn(true);
                            when(t.pet.isAlikeDead()).thenReturn(true);
                            return t.onTheGround(t.scene.ring, 1);
                        },
                        "ground 1:",
                        "ground 1:"),
                row(
                        "the player exchanges items",
                        t -> {
                            t.exchanges.when(() -> Exchanges.isOpen(t.player)).thenReturn(true);
                            return t.onTheGround(t.scene.ring, 1);
                        },
                        "ground 1: cancelled, YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING",
                        "bag 1: YOUR_PET_PICKED_UP_S1"),
                row(
                        "the player is invisible",
                        t -> {
                            when(t.player.isInvisible()).thenReturn(true);
                            return t.onTheGround(t.scene.ring, 1);
                        },
                        "ground 1:",
                        "bag 1: YOUR_PET_PICKED_UP_S1"),
                row("a herb", t -> t.onTheGround(t.scene.herb, 1), "nowhere: the herb acts", "nowhere: the herb acts"),
                row(
                        "a herb, no room",
                        t -> {
                            t.scene.fill(t.bag);
                            return t.onTheGround(t.scene.herb, 1);
                        },
                        "nowhere: the herb acts",
                        "nowhere: the herb acts"),
                row(
                        "a bag above its limit, more of a stack it holds",
                        t -> {
                            t.scene.held.hold(t.bag, t.scene.potion, 1);
                            t.scene.fill(t.bag);
                            return t.onTheGround(t.scene.potion, 5);
                        },
                        "bag 6: YOU_HAVE_OBTAINED_S2_S1",
                        "bag 6: YOUR_PET_PICKED_UP_S2_S1_S"),
                row(
                        "a cursed weapon",
                        t -> t.cursed(t.onTheGround(t.sword, 1)),
                        "bag 1: YOU_HAVE_OBTAINED_S1, the curse begins",
                        "ground 1: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1"),
                row(
                        "a cursed weapon, no room",
                        t -> {
                            t.scene.fill(t.bag);
                            final GroundItem weapon = t.cursed(t.onTheGround(t.scene.ring, 1));
                            when(t.scene.cursedWeapons.refusal(t.player, weapon.item()))
                                    .thenAnswer(_ -> {
                                        t.scene.told.add("off the mount");
                                        return null;
                                    });
                            return weapon;
                        },
                        "ground 1: cancelled, YOUR_INVENTORY_IS_FULL",
                        "ground 1: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1"),
                row(
                        "a cursed weapon, a party that shares",
                        t -> {
                            t.scene.inAParty(PartyDistributionType.RANDOM);
                            return t.cursed(t.onTheGround(t.scene.ring, 1));
                        },
                        "bag 1: YOU_HAVE_OBTAINED_S1, the curse begins",
                        "ground 1: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1"),
                row(
                        "an item its rule refuses",
                        t -> {
                            final GroundItem weapon = t.cursed(t.onTheGround(t.scene.ring, 1));
                            when(t.scene.cursedWeapons.refusal(t.player, weapon.item()))
                                    .thenReturn(MessageShown.of(MessageKey.INVALID_TARGET));
                            return weapon;
                        },
                        "ground 1: cancelled, INVALID_TARGET",
                        "ground 1: cancelled, YOU_HAVE_FAILED_TO_PICK_UP_S1"));
    }

    /** The outcomes are those of {@link LootScene#outcome}. */
    record Case(Function<GroundItemsTest, GroundItem> ground, String byPlayer, String byPet) {}

    private static Arguments row(
            String name, Function<GroundItemsTest, GroundItem> ground, String byPlayer, String byPet) {
        return Arguments.of(Named.of(name, new Case(ground, byPlayer, byPet)));
    }

    private String play(Case theCase, Playable picker, ItemContainer pickersBag) {
        bag = pickersBag;
        return WorldLoopExtension.callInPass(() -> {
            final GroundItem item = theCase.ground().apply(this);
            scene.told.clear();

            GroundItems.take(picker, item);

            return scene.outcome(item.getId(), bag);
        });
    }

    private GroundItem onTheGround(ItemTemplate template, long count) {
        final Item item = new Item(scene.held.registry().handleOf(EntityIds.next()), template);
        item.setCount(count);
        return GroundItem.lay(item, null, 10, 20, 30);
    }

    private GroundItem protectedFor(Player owner) {
        final GroundItem ground = onTheGround(scene.ring, 1);
        ground.getDropProtection().protect(owner);
        return ground;
    }

    private GroundItem leftTo(int ownerId, GroundItem ground) {
        ground.leaveToLooter(ownerId, 15_000);
        return ground;
    }

    private GroundItem cursed(GroundItem ground) {
        when(scene.cursedWeapons.covers(ground.getId())).thenReturn(true);
        doAnswer(_ -> scene.told.add("the curse begins"))
                .when(scene.cursedWeapons)
                .pickedUp(player, ground.item());
        return ground;
    }
}
