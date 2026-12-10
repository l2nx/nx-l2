/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.holders.PetLevelData;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.geoengine.GeoEngine;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemAugmentationRepository;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.ItemVariableRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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
    private final EtcItem collar = new EtcItem(new StatSet(Map.of("item_id", COLLAR_ID, "name", "Collar")));
    private final NpcTemplate template = TestNpcs.template();
    private final Player master = mock(Player.class);
    private final PlayerInventory masterInventory = mock(PlayerInventory.class);

    @BeforeEach
    void managers() {
        new IdManager(registry);
        new ItemManager(
                mock(ItemRepository.class),
                mock(ItemAugmentationRepository.class),
                mock(ItemElementalRepository.class),
                mock(ItemVariableRepository.class),
                registry,
                mock(WorldMail.class),
                mock(BackgroundQueries.class));
        new CharSummonTable(pets, mock(CharacterSummonRepository.class));
        when(master.getObjectId()).thenReturn(MASTER_HANDLE);
        when(master.getInventory()).thenReturn(masterInventory);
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
            final GeoEngine geoEngine = mock(GeoEngine.class);
            when(geoEngine.getValidLocation(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                    .thenReturn(new Location(0, 0, 0));
            try (MockedStatic<PetDataTable> petData = mockStatic(PetDataTable.class);
                    MockedStatic<GeoEngine> geo = mockStatic(GeoEngine.class)) {
                petData.when(PetDataTable::getInstance).thenReturn(data);
                geo.when(GeoEngine::getInstance).thenReturn(geoEngine);
                return body.get();
            }
        });
    }
}
