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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.holders.PetLevelData;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
        WorldLoopExtension.runInPass(() -> {
            World.removePet(MASTER_HANDLE);
            // The next registry hands out the same first ids.
            LiveItems.forgetAll();
        });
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
                assertThat(LiveItems.find(held.getObjectId())).isNull();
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

        @Test
        void deleteMe_shouldLeaveTheControlItem_whenTheMasterHasLeft() {
            decay();

            verify(masterInventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
            verifyNoInteractions(persistence, items);
        }
    }

    /** The body lies for 24 hours of wall time, whoever is there to see it. */
    @Nested
    class Body {
        private static final Duration A_DAY = Duration.ofDays(1);

        private final Item control = control();
        private final DecayTaskManager decay = mock(DecayTaskManager.class);
        private final NpcTemplate template = TestNpcs.lyingFor(A_DAY);

        @Test
        void onSpawn_shouldGiveTheBodyWhatIsLeftOfItsTime(ManualGameClock clock) {
            final Instant diedAt = WorldLoopExtension.callInPass(() -> Instant.ofEpochMilli(ClockBridge.wallMillis()));
            store(dead(diedAt));
            clock.advance(Duration.ofHours(10));

            assertThat(leftAfterACall()).isEqualTo(Duration.ofHours(14));
        }

        @Test
        void onSpawn_shouldGiveTheWholeTime_andKeepItsBeginning_whenTheDeathWasNotStored() {
            store(dead(null));

            assertThat(leftAfterACall()).isEqualTo(A_DAY);
            assertThat(WorldLoopExtension.callInPass(() -> control.getPet().diedAt()))
                    .isEqualTo(WorldLoopExtension.callInPass(() -> Instant.ofEpochMilli(ClockBridge.wallMillis())));
        }

        @Test
        void endWhenItsBodyIsGone_shouldTakeTheControlItem_andTellTheMaster(ManualGameClock clock) {
            store(dead(WorldLoopExtension.callInPass(() -> Instant.ofEpochMilli(ClockBridge.wallMillis()))));
            clock.advance(A_DAY);

            assertThat(ends()).isTrue();

            verify(masterInventory).destroyItem(eq(ItemProcessType.DESTROY), same(control), eq(1L), any(), any());
            verify(master).tell(ServerText.PET_BODY_DISAPPEARED);
        }

        @Test
        void endWhenItsBodyIsGone_shouldLeaveABodyThatHasTime_andALivingPet() {
            store(dead(WorldLoopExtension.callInPass(() -> Instant.ofEpochMilli(ClockBridge.wallMillis()))));
            assertThat(ends()).isFalse();

            store(dead(null).toBuilder().currentHp(900).build());
            assertThat(ends()).isFalse();

            verify(masterInventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
        }

        /** The operator has taken this pet, or its NPC, out of the data. */
        @ParameterizedTest(name = "the pet is in the data: {0}")
        @ValueSource(booleans = {false, true})
        void endWhenItsBodyIsGone_shouldLeaveTheControlItem_whenTheDataDoNotKnowThePet(
                boolean known, ManualGameClock clock) {
            store(dead(WorldLoopExtension.callInPass(() -> Instant.ofEpochMilli(ClockBridge.wallMillis()))));
            clock.advance(A_DAY);

            assertThat(ends(known ? mock(PetData.class) : null, null)).isFalse();
        }

        @Test
        void controlItem_shouldNotChangeHands_whileItsPetIsDead() {
            store(dead(null).toBuilder().currentHp(1).build());
            assertThat(givable()).containsOnly(true);

            store(dead(null));
            assertThat(givable()).containsOnly(false);
        }

        private List<Boolean> givable() {
            return WorldLoopExtension.callInPass(
                    () -> List.of(control.isTradeable(), control.isDropable(), control.isSellable()));
        }

        private boolean ends() {
            return ends(mock(PetData.class), template);
        }

        private boolean ends(PetData kind, NpcTemplate npc) {
            return inPetWorld(() -> {
                when(PetDataTable.getInstance().getPetDataByItemId(COLLAR_ID)).thenReturn(kind);
                final NpcData npcs = mock(NpcData.class);
                when(npcs.getTemplate(anyInt())).thenReturn(npc);
                try (MockedStatic<NpcData> bridge = mockStatic(NpcData.class)) {
                    bridge.when(NpcData::getInstance).thenReturn(npcs);
                    return Pet.endWhenItsBodyIsGone(master, control);
                }
            });
        }

        private Duration leftAfterACall() {
            inPetWorld(() -> {
                try (MockedStatic<DecayTaskManager> bridge = mockStatic(DecayTaskManager.class)) {
                    bridge.when(DecayTaskManager::getInstance).thenReturn(decay);
                    World.init();
                    final Pet pet = Pet.spawnPet(template, master, control);
                    pet.lieDown();
                    pet.storeMe();
                    return pet;
                }
            });
            final ArgumentCaptor<Duration> left = ArgumentCaptor.captor();
            verify(decay).add(any(), left.capture());
            return left.getValue();
        }

        private void store(PetEntity pet) {
            WorldLoopExtension.runInPass(() -> control.setPet(pet));
        }

        private static PetEntity dead(Instant diedAt) {
            return PetEntity.builder().level(55).currentHp(0).diedAt(diedAt).build();
        }
    }

    @Nested
    class RestoreEffects {
        /** Its control item carries them: the pet of the first call is not the pet of the second. */
        @Test
        @ResourceLock("PlayerConfig")
        void restoreEffects_shouldGiveTheNextPetWhatTheLastOneLeft_onlyOnce() {
            final Item control = control();
            final Skill buff = KeepOnControlItem.buff();
            when(buff.hasEffects(EffectScope.GENERAL)).thenReturn(true);
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(1068, 2)).thenReturn(buff);
            final boolean summonStoreSkillCooltime = PlayerConfig.SUMMON_STORE_SKILL_COOLTIME;
            PlayerConfig.SUMMON_STORE_SKILL_COOLTIME = true;
            try {
                final List<Pet> called = inPetWorld(() -> {
                    try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                        data.when(SkillData::getInstance).thenReturn(skills);
                        final Pet first = new Pet(template, master, control, (byte) 55);
                        final BuffInfo info = new BuffInfo(first, first, buff);
                        info.setAbnormalTime(60);
                        first.getEffectList().add(info);
                        first.storeEffect(true);

                        final Pet second = new Pet(template, master, control, (byte) 55);
                        second.restoreEffects();
                        final Pet third = new Pet(template, master, control, (byte) 55);
                        third.restoreEffects();
                        return List.of(second, third);
                    }
                });

                verify(buff).applyStoredEffects(same(called.getFirst()), any());
                verify(buff, never()).applyStoredEffects(same(called.getLast()), any());
            } finally {
                PlayerConfig.SUMMON_STORE_SKILL_COOLTIME = summonStoreSkillCooltime;
            }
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
