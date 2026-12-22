/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.holders.PetLevelData;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.DropProtection;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.PetInventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerFreight;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerWarehouse;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PetTest {
    private static final int COLLAR_ID = 20_000_040;
    private static final int MASTER_HANDLE = 268_480_020;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final PetRepository pets = mock(PetRepository.class);
    private final ItemRepository items = mock(ItemRepository.class);
    private final EtcItem collar = new EtcItem(new StatSet(Map.of("item_id", COLLAR_ID, "name", "Collar")));
    private final NpcTemplate template = TestNpcs.template();
    private final Player master = mock(Player.class);
    private final PlayerInventory masterInventory = mock(PlayerInventory.class);

    @BeforeEach
    void managers() {
        new IdManager(registry);
        new ItemManager(items, registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        new CharSummonTable(pets, mock(CharacterSummonRepository.class));
        when(master.getObjectId()).thenReturn(MASTER_HANDLE);
        when(master.getInventory()).thenReturn(masterInventory);
        when(masterInventory.destroyItem(any(), any(Item.class), anyLong(), any(), any()))
                .thenAnswer(call -> call.getArgument(1));
        when(master.getName()).thenReturn("Master");
    }

    @AfterEach
    void leaveTheWorld() {
        WorldLoopExtension.runInPass(() -> World.removePet(MASTER_HANDLE));
    }

    @Nested
    class StoreMe {
        @Test
        void storeMe_shouldKeepThePetOnItsControlItem_withoutAWrite() {
            final Item control = control();

            final PetEntity actual = inPetWorld(() -> {
                final Pet pet = new Pet(template, master, control, (byte) 55);
                pet.getStat().setExp(1_000);
                pet.storeMe();
                return control.getPet();
            });

            assertThat(actual).extracting(PetEntity::level, PetEntity::exp).containsExactly(55, 1_000L);
            verifyNoInteractions(pets);
        }
    }

    @Nested
    class KeepOnControlItem {
        @Test
        void keepOnControlItem_shouldPutTheStateOfTheSummonedPetOnItsControlItem() {
            final Item control = control();

            final PetEntity actual = inPetWorld(() -> {
                final Pet pet = new Pet(template, master, control, (byte) 55);
                pet.getStat().setExp(2_000);
                pet.keepOnControlItem(ClockBridge.gameMillis());
                return control.getPet();
            });

            assertThat(actual).extracting(PetEntity::level, PetEntity::exp).containsExactly(55, 2_000L);
        }

        @Test
        @ResourceLock("PlayerConfig")
        void keepOnControlItem_shouldKeepTheSameSkillSaves_whileTheEffectRuns(ManualGameClock clock) {
            final Item control = control();
            final boolean summonStoreSkillCooltime = PlayerConfig.SUMMON_STORE_SKILL_COOLTIME;
            PlayerConfig.SUMMON_STORE_SKILL_COOLTIME = true;
            try {
                final List<PetEntity> actual = inPetWorld(() -> {
                    final Pet pet = new Pet(template, master, control, (byte) 55);
                    final BuffInfo info = new BuffInfo(pet, pet, buff());
                    info.setAbnormalTime(60);
                    pet.getEffectList().add(info);
                    pet.keepOnControlItem(ClockBridge.gameMillis());
                    final PetEntity first = control.getPet();
                    clock.advance(Duration.ofSeconds(5));
                    pet.keepOnControlItem(ClockBridge.gameMillis());
                    return List.of(first, control.getPet());
                });

                assertThat(actual.get(0).skillSaves())
                        .as("skill saves of the first save")
                        .hasSize(1);
                assertThat(actual.get(1).skillSaves())
                        .as("skill saves of the next save")
                        .isEqualTo(actual.get(0).skillSaves());
            } finally {
                PlayerConfig.SUMMON_STORE_SKILL_COOLTIME = summonStoreSkillCooltime;
            }
        }

        private static Skill buff() {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(1068);
            when(skill.getLevel()).thenReturn(2);
            when(skill.getAbnormalType()).thenReturn(AbnormalType.NONE);
            return skill;
        }
    }

    @Nested
    class DeleteMe {
        private static final int FOOD_ID = 20_000_041;

        private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
        private final Item control = control();
        private final EtcItem food = new EtcItem(new StatSet(Map.of("item_id", FOOD_ID, "name", "Food")));

        private Item decay() {
            return inPetWorld(() -> {
                try (MockedStatic<PlayerPersistenceManager> bridge = mockStatic(PlayerPersistenceManager.class)) {
                    bridge.when(PlayerPersistenceManager::getInstance).thenReturn(persistence);
                    World.init();
                    final Pet pet = Pet.spawnPet(template, master, control);
                    pet.setWorldRegion(World.regionAt(pet));
                    final Item held = new Item(registry.handleOf(EntityIds.next()), food);
                    held.setOwnerId(MASTER_HANDLE);
                    held.setItemLocation(ItemLocation.PET);
                    pet.getInventory().addCommitted(held);

                    pet.deleteMe(master);
                    return held;
                }
            });
        }

        @Test
        void deleteMe_shouldLeaveTheItemsToTheirRows_whenTheMasterHasLeft() {
            final Item held = decay();

            WorldLoopExtension.runInPass(() -> {
                assertThat(World.findObject(held.getObjectId())).isNull();
                assertThat(World.getPet(MASTER_HANDLE)).isNull();
                assertThat(held.getItemLocation()).isEqualTo(ItemLocation.PET);
            });
            verify(masterInventory, never()).addItem(any(), any(Item.class), any(), any());
        }

        /** Out of the world, but its last save is still to come: it would write a half of what the pet drops. */
        @Test
        void deleteMe_shouldGiveTheItemsToTheMaster_untilItHasLeftMemory() {
            final UUID masterId = EntityIds.next();
            when(master.getCharacterId()).thenReturn(masterId);
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loaded(masterId, master));
            when(masterInventory.getItemByObjectId(anyInt())).thenReturn(control);
            try {

                final Item held = decay();

                verify(masterInventory).addItem(any(), same(held), any(), any());
                verify(masterInventory).destroyItem(eq(ItemProcessType.DESTROY), same(control), eq(1L), any(), any());
                verifyNoInteractions(persistence);
            } finally {
                WorldLoopExtension.runInPass(
                        () -> WorldPartition.loadedCharacters().release(masterId, master));
            }
        }

        /** The control item has a new handle by then: the login built it from its row. */
        @Test
        void deleteMe_shouldDestroyTheControlItemAndGiveTheItems_whenTheMasterWasLoadingMeanwhile() {
            final Item held = decay();
            final ArgumentCaptor<Consumer<Player>> inWorld = ArgumentCaptor.captor();
            verify(persistence).applyToCharacter(eq(MASTER_HANDLE), inWorld.capture(), any());
            when(masterInventory.getItems()).thenReturn(List.of());
            when(master.getWarehouse()).thenReturn(mock(PlayerWarehouse.class));
            when(master.getFreight()).thenReturn(mock(PlayerFreight.class));
            when(master.takePetItems()).thenReturn(List.of(held));

            WorldLoopExtension.runInPass(() -> {
                final int renewed = registry.renewHandle(control.getPersistentId());
                when(masterInventory.getItemByObjectId(renewed)).thenReturn(control);
                when(masterInventory.getItemByObjectId(control.getObjectId())).thenReturn(control);
                inWorld.getValue().accept(master);
                World.removeObject(held);
            });

            verify(masterInventory).destroyItem(ItemProcessType.DESTROY, control, 1, master, null);
            verify(masterInventory).addItem(any(), same(held), any(), any());
            verify(master).setPetInvItems(false);
        }

        @Test
        void deleteMe_shouldDeleteTheRowOfTheControlItem_whenTheMasterHasLeft() {
            final UUID masterId = EntityIds.next();

            decay();

            final ArgumentCaptor<Consumer<UUID>> absent = ArgumentCaptor.captor();
            verify(persistence).applyToCharacter(eq(MASTER_HANDLE), any(), absent.capture());
            absent.getValue().accept(masterId);
            final UUID controlId = WorldLoopExtension.callInPass(() -> control.getPersistentId());
            verify(items).deleteOfOwner(controlId, masterId);
        }

        @Test
        void deleteMe_shouldDeleteTheRowOfTheControlItem_whenItsHandleWasReleasedBeforeThePetIsGone() {
            final UUID masterId = EntityIds.next();
            WorldLoopExtension.runInPass(() -> registry.release(control.getObjectId()));

            decay();

            final ArgumentCaptor<Consumer<UUID>> absent = ArgumentCaptor.captor();
            verify(persistence).applyToCharacter(eq(MASTER_HANDLE), any(), absent.capture());
            absent.getValue().accept(masterId);
            final UUID controlId = WorldLoopExtension.callInPass(control::getPersistentId);
            verify(items).deleteOfOwner(controlId, masterId);
        }
    }

    @Nested
    class SpawnPet {
        @Test
        void spawnPet_shouldRestoreThePetOfTheControlItem_withoutARead() {
            final Item control = control();
            WorldLoopExtension.runInPass(() -> control.setPet(PetEntity.builder()
                    .name("Rex")
                    .level(55)
                    .currentHp(900)
                    .currentMp(300)
                    .exp(1_000)
                    .sp(20)
                    .fed(80)
                    .build()));

            final List<Object> actual = inPetWorld(() -> {
                final Pet pet = Pet.spawnPet(template, master, control);
                return List.of(pet.getName(), pet.getLevel(), pet.getStat().getExp(), pet.isRespawned());
            });

            assertThat(actual).containsExactly("Rex", 55, 1_000L, true);
            verifyNoInteractions(pets);
        }
    }

    @Nested
    class DoPickupItem {
        private final UUID dropperId = EntityIds.next();
        private final UUID gainerId = EntityIds.next();
        private final UUID otherGainerId = EntityIds.next();
        private final Pet pet = mock(Pet.class);
        private final PetInventory petInventory = mock(PetInventory.class);
        private final Item dropped = mock(Item.class);
        private final List<MockedStatic<?>> bridges = new ArrayList<>();

        @BeforeEach
        void petFacesADroppedItem() throws ReflectiveOperationException {
            bind(FortSiegeManager.class, FortSiegeManager::getInstance);
            bind(CursedWeaponsManager.class, CursedWeaponsManager::getInstance);
            bind(ItemData.class, ItemData::getInstance);

            final Field field = Pet.class.getDeclaredField("inventory");
            field.setAccessible(true);
            field.set(pet, petInventory);
            when(petInventory.validateCapacity(dropped)).thenReturn(true);
            when(pet.getOwner()).thenReturn(master);
            when(pet.getAI()).thenReturn(mock(CreatureAI.class));
            doCallRealMethod().when(pet).doPickupItem(any());

            final DropProtection protection = mock(DropProtection.class);
            when(protection.tryPickUp(pet)).thenReturn(true);
            when(dropped.isItem()).thenReturn(true);
            when(dropped.isSpawned()).thenReturn(true);
            when(dropped.getDropProtection()).thenReturn(protection);
            when(dropped.getTemplate()).thenReturn(mock(ItemTemplate.class));
            when(dropped.getHolder()).thenReturn(new ItemHolding(() -> dropperId, _ -> {}));
        }

        @AfterEach
        void releaseSingletons() {
            bridges.forEach(MockedStatic::close);
        }

        @Test
        void doPickupItem_shouldLinkTheMasterWithTheDropper_whenThePetKeepsTheItem() {
            when(petInventory.addItem(ItemProcessType.PICKUP, dropped, master, pet))
                    .thenAnswer(_ -> {
                        gain();
                        return dropped;
                    });

            assertThat(linkedByThePickup()).containsExactlyInAnyOrder(dropperId, gainerId);
        }

        @Test
        void doPickupItem_shouldLinkTheLooterThePartyChoseWithTheDropper_whenThePartySharesTheLoot() {
            final Party party = mock(Party.class);
            when(party.getDistributionType()).thenReturn(PartyDistributionType.RANDOM);
            when(master.isInParty()).thenReturn(true);
            when(master.getParty()).thenReturn(party);
            doAnswer(_ -> {
                        gain();
                        return null;
                    })
                    .when(party)
                    .distributeItem(master, dropped);

            assertThat(linkedByThePickup()).containsExactlyInAnyOrder(dropperId, gainerId);
        }

        @Test
        void doPickupItem_shouldLinkNobody_whenThePartySharesAFreshDrop() {
            when(dropped.getHolder()).thenReturn(null);
            theWholePartyGains();

            assertThat(linkedByThePickup()).isEmpty();
        }

        @Test
        void doPickupItem_shouldLinkThePartyMembers_whenTheDropperOfAStoredItemHasLeft() {
            when(dropped.getHolder()).thenReturn(null);
            when(dropped.hasPersistentId()).thenReturn(true);
            theWholePartyGains();

            assertThat(linkedByThePickup()).containsExactlyInAnyOrder(gainerId, otherGainerId);
        }

        private void theWholePartyGains() {
            final Party party = mock(Party.class);
            when(party.getDistributionType()).thenReturn(PartyDistributionType.RANDOM);
            when(master.isInParty()).thenReturn(true);
            when(master.getParty()).thenReturn(party);
            doAnswer(_ -> {
                        gain();
                        WorldPartition.writeBehind().join(otherGainerId);
                        return null;
                    })
                    .when(party)
                    .distributeItem(master, dropped);
        }

        // The container that gains the item joins the running move with its holder.
        private void gain() {
            WorldPartition.writeBehind().join(gainerId);
        }

        // A move that touched one holder links nothing, so two linked holders are the ends of one move.
        private List<UUID> linkedByThePickup() {
            return WorldLoopExtension.callInPass(() -> {
                pet.doPickupItem(dropped);
                return Stream.of(dropperId, gainerId, otherGainerId)
                        .filter(WorldPartition.writeBehind()::isLinked)
                        .toList();
            });
        }

        private <T> void bind(Class<T> type, MockedStatic.Verification getInstance) {
            final T instance = mock(type);
            final MockedStatic<T> bridge = mockStatic(type);
            bridge.when(getInstance).thenReturn(instance);
            bridges.add(bridge);
        }
    }

    private Item control() {
        final Item control = WorldLoopExtension.callInPass(() -> {
            final Item item = new Item(registry.handleOf(EntityIds.next()), collar);
            item.setOwnerId(MASTER_HANDLE);
            item.setItemLocation(ItemLocation.INVENTORY);
            item.setVersion(1);
            return item;
        });
        when(masterInventory.getItemByObjectId(anyInt())).thenReturn(control);
        return control;
    }

    private static <T> T inPetWorld(Supplier<T> body) {
        return WorldLoopExtension.callInPass(() -> {
            final PetDataTable data = mock(PetDataTable.class);
            when(data.getPetData(anyInt())).thenReturn(mock(PetData.class));
            when(data.getPetLevelData(anyInt(), anyInt())).thenReturn(mock(PetLevelData.class));
            try (MockedStatic<PetDataTable> petData = mockStatic(PetDataTable.class);
                    MockedStatic<Geo> geo = mockStatic(Geo.class);
                    MockedStatic<EnchantItemOptionsData> enchantOptions = mockStatic(EnchantItemOptionsData.class)) {
                enchantOptions.when(EnchantItemOptionsData::getInstance).thenReturn(mock(EnchantItemOptionsData.class));
                petData.when(PetDataTable::getInstance).thenReturn(data);
                geo.when(() -> Geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                        .thenReturn(new Location(0, 0, 0));
                return body.get();
            }
        });
    }
}
