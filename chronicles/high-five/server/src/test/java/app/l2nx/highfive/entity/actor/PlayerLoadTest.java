/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.character.OfflineStores;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.StoredServitors;
import app.l2nx.highfive.character.repository.CharacterOfflinePlayPartyMember;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.clan.ClanSkills;
import app.l2nx.highfive.clan.ClanSubunits;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.config.custom.ExperienceCommandConfig;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.freight.FreightReceivers;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.KeptPetItems;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.item.PremiumItems;
import app.l2nx.highfive.mail.ContactList;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.managers.RebirthManager;
import app.l2nx.highfive.managers.Rebirths;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.Transmogs;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionCancel;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionChange;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.recipe.repository.CharacterRecipeShopRepository;
import app.l2nx.highfive.recipe.repository.WorkshopTable;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.CharacterTransmog;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import app.l2nx.highfive.repository.offline.model.OfflinePlayEntryType;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import app.l2nx.highfive.repository.social.model.CharacterContact;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.subclass.ClassTransfers;
import app.l2nx.highfive.subclass.Subclasses;
import app.l2nx.highfive.teleport.Bookmarks;
import app.l2nx.highfive.teleport.ReturnPlace;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreTestObjects;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vitality.Vitality;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.invocation.Invocation;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class PlayerLoadTest {
    private static final int SWORD_ID = 20_000_070;
    private static final int COLLAR_ID = 20_000_071;
    private static final byte MAX_LEVEL = 86;
    private static final List<Class<?>> STORES = List.of(
            PlayerPersistenceManager.class,
            ItemManager.class,
            RebirthManager.class,
            PremiumManager.class,
            SevenSigns.class);
    private static final List<Class<?>> STATIC_DATA = List.of(
            CharInfoTable.class,
            Hero.class,
            CursedWeaponsManager.class,
            InstanceManager.class,
            PunishmentManager.class,
            SkillTreeData.class,
            TerritoryWarManager.class,
            ScriptManager.class,
            SevenSignsFestival.class,
            PetDataTable.class);
    private static final long EFFECTS_SAVED_AT = 9_000_000_000L;
    /** Names the row of an item and asks nobody for it. */
    private static final String NO_ACCESS = "unheldRow";

    private static final List<String> WRITES = List.of("save", "delete", "update", "store", "replace", "insert");

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final Map<Class<?>, Object> stores = new LinkedHashMap<>();
    private final UUID characterId = EntityIds.next();
    private final UUID friendId = EntityIds.next();
    private final UUID adenaId = EntityIds.next();
    private final UUID accountId = EntityIds.next();
    private final SkillData skills = mock(SkillData.class);

    // The world is static, and each test gives the same handles again.
    @AfterEach
    void forgetTheWorld() {
        WorldLoopExtension.runInPass(LiveItems::forgetAll);
    }

    @Nested
    class Load {
        @Test
        void load_shouldBuildThePlayerFromTheRows_withoutAReadOfItsOwn() {
            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(StoredCharacter.WorldEntry.builder()
                        .transmogItemIds(List.of())
                        .build()));
                return List.of(
                        player.getInventory().getAdena(), FriendLists.of(player), player.getStoredWorldEntry() != null);
            });

            assertThat(actual)
                    .containsExactly(500L, Set.of(registry.findHandle(friendId).orElseThrow()), true);
            assertThat(reads()).as("reads of the build").isEmpty();
        }

        /** The class of the row is neither the base class nor that of a subclass, so the load gives the base class back. */
        @Test
        void load_shouldRepairTheClass_andKeepTheStoredSkills() {
            final StoredCharacter sound = stored(null);
            final StoredCharacter stored = sound.toBuilder()
                    .character(sound.character().toBuilder()
                            .classId(PlayerClass.WARRIOR.getId())
                            .build())
                    .skills(Map.of(0, List.of(skillRow(0, 3, 2))))
                    .build();
            final Skill given = skill(3, 1);
            final Skill known = skill(3, 2);
            when(skills.getSkill(3, 1)).thenReturn(given);
            when(skills.getSkill(3, 2)).thenReturn(known);
            final SkillLearn autoGet = mock(SkillLearn.class);
            when(autoGet.getSkillId()).thenReturn(3);
            when(autoGet.getSkillLevel()).thenReturn(1);

            final List<Object> actual = inWorld(() -> {
                // Only a skill the character lacks is given: after the load it knows a higher level.
                when(SkillTreeData.getInstance().getAvailableAutoGetSkills(any()))
                        .thenAnswer(call ->
                                call.<Player>getArgument(0).getKnownSkill(3) == null ? List.of(autoGet) : List.of());
                final Player player = Player.load(stored);
                return List.of(PlayerClasses.of(player).getActive(), LearnedSkills.rows(player));
            });

            assertThat(actual).containsExactly(PlayerClass.FIGHTER.getId(), List.of(skillRow(0, 3, 2)));
        }

        /** The level is stored with the character, its skill is not one that was learned. */
        @Test
        void load_shouldBringTheDeathPenaltyBackWithItsSkill() {
            final StoredCharacter sound = stored(null);
            final StoredCharacter stored = sound.toBuilder()
                    .character(
                            sound.character().toBuilder().deathPenaltyLevel(2).build())
                    .build();
            final Skill penalty = skill(5_076, 2);
            when(skills.getSkill(5_076, 2)).thenReturn(penalty);

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored);
                return List.of(player.getSkillLevel(5_076), LearnedSkills.rows(player));
            });

            assertThat(actual).containsExactly(2, List.of());
        }

        @Test
        void load_shouldKeepThePetItemsWithTheMaster_asItemsItsSaveHolds() {
            final UUID foodId = EntityIds.next();
            final StoredCharacter stored = withControlItem(stored(null)).toBuilder()
                    .petItems(List.of(ItemEntity.builder()
                            .id(foodId)
                            .itemTemplateId(Inventory.ADENA_ID)
                            .count(20)
                            .location(ItemLocation.PET)
                            .build()))
                    .build();

            final List<Object> actual = inWorld(() -> {
                knowPetTemplates();
                final Player player = Player.load(stored);
                final Item food = player.containerItems().stream()
                        .filter(item -> item.getItemLocation() == ItemLocation.PET)
                        .findFirst()
                        .orElseThrow();
                return List.of(food.getPersistentId(), food.getHolder() == player.getItemHolding());
            });

            assertThat(actual).containsExactly(foodId, true);
        }

        @Test
        void containerItems_shouldPutTheSummonedPetOnItsControlItem() {
            final Pet pet = mock(Pet.class);
            when(pet.isPet()).thenReturn(true);
            when(pet.asPet()).thenReturn(pet);
            when(pet.getInventory()).thenReturn(mock(PetInventory.class));

            inWorld(() -> {
                final Player player = Player.load(stored(null));
                player.setPet(pet);
                return player.containerItems();
            });

            verify(pet).keepOnControlItem(anyLong());
        }

        @Test
        void load_shouldTakeTheRestoredItemsOutOfTheWorldWithoutAWrite_whenARestoreStepFails() {
            final StoredCharacter broken =
                    stored(null).toBuilder().friends(null).build();

            final boolean actual = inWorld(() -> {
                assertThatThrownBy(() -> Player.load(broken)).isInstanceOf(NullPointerException.class);
                return LiveItems.find(registry.findHandle(adenaId).orElseThrow()) == null;
            });

            assertThat(actual).as("the adena left the world").isTrue();
            assertThat(writes())
                    .as("item writes of the failed build")
                    .noneMatch(call -> call.startsWith("ItemManager."));
        }

        @Test
        void load_shouldForgetTheAccount_whenARestoreStepFails() {
            final StoredCharacter broken =
                    stored(null).toBuilder().friends(null).build();

            final boolean actual = inWorld(() -> {
                assertThatThrownBy(() -> Player.load(broken)).isInstanceOf(NullPointerException.class);
                return WorldPartition.loadedGameAccounts().isLoaded(accountId);
            });

            assertThat(actual).isFalse();
        }

        @Test
        void load_shouldFailAndLeaveNothingBehind_whenASliceCannotBuildItsComponent() {
            final IllegalStateException failure = new IllegalStateException("bad row");
            final PlayerLifecycle failing = mock(PlayerLifecycle.class);
            doThrow(failure).when(failing).loaded(any(), any());

            withSlices(List.of(failing), () -> {
                assertThatThrownBy(() -> Player.load(stored(null))).isSameAs(failure);

                assertThat(LiveItems.find(registry.findHandle(adenaId).orElseThrow()))
                        .isNull();
                assertThat(WorldPartition.loadedGameAccounts().isLoaded(accountId))
                        .isFalse();
                return null;
            });
        }

        @Test
        void load_shouldShareTheAccount_betweenTwoCharactersOfOneAccount() {
            final UUID otherId = EntityIds.next();

            final List<Object> actual = inWorld(() -> {
                final Player trader = Player.load(stored(null));
                trader.setGamePoints(40);
                final Player playing = Player.load(stored(null).toBuilder()
                        .characterId(otherId)
                        .character(stored(null).character().toBuilder()
                                .id(otherId)
                                .name("Other")
                                .build())
                        .inventory(List.of())
                        .account(new StoredAccount(100, null))
                        .build());
                return List.of(playing.getAccountState() == trader.getAccountState(), playing.getGamePoints());
            });

            assertThat(actual).containsExactly(true, 40L);
        }
    }

    @Nested
    class Create {
        @Test
        void create_shouldRegisterNoName_beforeTheCharacterIsStored() {
            final List<String> actual = inWorld(() -> {
                Player.create(
                        PlayerTemplateData.getInstance().getTemplate(0),
                        accountId,
                        "Newbie",
                        new PlayerAppearance((byte) 0, (byte) 0, (byte) 0, false));
                return mockingDetails(CharInfoTable.getInstance()).getInvocations().stream()
                        .map(invocation -> invocation.getMethod().getName())
                        .toList();
            });

            assertThat(actual).doesNotContain("addName");
        }

        @Test
        void create_shouldGiveACharacterWhoseRowCanBeInserted_onceItsSlicesAreLoaded() {
            final int actual = inWorld(() -> {
                final Player created = Player.create(
                        PlayerTemplateData.getInstance().getTemplate(0),
                        accountId,
                        "Newbie",
                        new PlayerAppearance((byte) 0, (byte) 0, (byte) 0, false));
                new Vitality().loaded(created, SavedRows.NONE);
                Bookmarks.startWith(created, 0);
                PlayTimes.startWith(created, 0, null);
                return created.characterRow().vitalityPoints();
            });

            assertThat(actual).isEqualTo(Vitality.MIN_POINTS);
        }
    }

    @Nested
    class SetName {
        @Test
        void setName_shouldRegisterTheNewName_whenAStoredCharacterIsRenamed() {
            final List<String> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final CharInfoTable names = CharInfoTable.getInstance();
                clearInvocations(names);
                final List<String> registered = new ArrayList<>();
                doAnswer(invocation ->
                                registered.add(invocation.<Player>getArgument(0).getName()))
                        .when(names)
                        .addName(player);

                player.setName("Renamed");
                return registered;
            });

            assertThat(actual).containsExactly("Renamed");
        }
    }

    @Nested
    class AddSkill {
        @Test
        void addSkill_shouldKeepTheSkillsInTheRowsOfTheClass_withoutAWrite() {
            final Skill first = skill(3, 1);
            final Skill enchanted = skill(3, 2);
            final Skill removed = skill(4, 1);

            final List<CharacterSkill> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                LearnedSkills.learn(player, first);
                LearnedSkills.learn(player, enchanted);
                LearnedSkills.learn(player, removed);
                LearnedSkills.forget(player, removed.getId());
                return LearnedSkills.rows(player);
            });

            assertThat(actual).containsExactly(skillRow(0, 3, 2));
            assertThat(persistenceWrites()).isEmpty();
        }
    }

    @Nested
    class ModifySubClass {
        @Test
        void modifySubClass_shouldReplaceTheSubclassInTheRows_withoutAWrite() {
            final byte maxSubclass = PlayerConfig.MAX_SUBCLASS;
            PlayerConfig.MAX_SUBCLASS = 3;
            final List<CharacterSubclass> actual;
            try {
                actual = inWorld(() -> {
                    final Player player = Player.load(stored(null));
                    clearInvocations(stores.get(PlayerPersistenceManager.class));
                    assertThat(Subclasses.add(player, PlayerClass.KNIGHT.getId()))
                            .isTrue();
                    Subclasses.replace(player, 1, PlayerClass.WARRIOR.getId());
                    return PlayerClasses.rows(player);
                });
            } finally {
                PlayerConfig.MAX_SUBCLASS = maxSubclass;
            }

            assertThat(actual)
                    .extracting(CharacterSubclass::id, CharacterSubclass::classId)
                    .containsExactly(tuple(new CharacterSubclass.Key(characterId, 1), PlayerClass.WARRIOR.getId()));
            assertThat(persistenceWrites()).isEmpty();
        }
    }

    @Nested
    class ItemReuseRows {
        @Test
        void load_shouldRestoreTheItemReuses_withoutAWrite() {
            inWorld(() -> Player.load(stored(null)));

            assertThat(persistenceWrites()).as("writes of the build").isEmpty();
        }

        @Test
        void itemReuseRows_shouldNameTheItemHeld_whenAnotherObjectOfItsRowReleasedTheHandle() {
            final List<CharacterItemReuse> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final Item adena = player.getInventory().getAdenaInstance();
                Cooldowns.start(player, adena, 60_000);
                registry.release(adena.getObjectId());
                return player.itemReuseRows();
            });

            assertThat(actual).extracting(row -> row.id().itemId()).containsExactly(adenaId);
        }

        @Test
        void itemReuseRows_shouldCarryTheRunningReusesOfTheItemsHeld() {
            final Item notHeld = mock(Item.class);
            when(notHeld.getObjectId()).thenReturn(Integer.MAX_VALUE);
            when(notHeld.getPersistentId()).thenReturn(UUID.randomUUID());
            when(notHeld.getId()).thenReturn(1061);

            final List<CharacterItemReuse> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                Cooldowns.start(player, player.getInventory().getAdenaInstance(), 60_000);
                Cooldowns.start(player, notHeld, 60_000);
                return player.itemReuseRows();
            });

            assertThat(actual)
                    .extracting(
                            CharacterItemReuse::id,
                            CharacterItemReuse::itemTemplateId,
                            CharacterItemReuse::reuseDelayMs)
                    .containsExactly(tuple(
                            CharacterItemReuse.Key.builder()
                                    .characterId(characterId)
                                    .itemId(adenaId)
                                    .build(),
                            Inventory.ADENA_ID,
                            60_000L));
        }

        @Test
        void itemReuseRows_shouldLeaveOutAUsedUpItem_whenAnotherOneGotItsHandle() {
            final List<CharacterItemReuse> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final Item usedUp = mock(Item.class);
                when(usedUp.getObjectId())
                        .thenReturn(player.getInventory().getAdenaInstance().getObjectId());
                when(usedUp.getPersistentId()).thenReturn(UUID.randomUUID());
                Cooldowns.start(player, usedUp, 60_000);
                return player.itemReuseRows();
            });

            assertThat(actual).isEmpty();
        }
    }

    @Nested
    @ResourceLock("PlayerConfig")
    class ReuseRows {
        @Test
        void reuseRows_shouldStayTheSame_whenTheWallClockDriftsFromGameTimeBetweenTwoSaves(ManualGameClock clock) {
            final Skill skill = skill(3, 1);
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            try {
                final List<List<List<?>>> actual = inWorld(() -> {
                    final Player player = Player.load(stored(null));
                    player.restoreEffects();
                    Cooldowns.start(player, skill, 60_000);
                    Cooldowns.start(player, player.getInventory().getAdenaInstance(), 60_000);
                    final List<List<?>> first = List.of(player.skillSaveRows(), player.itemReuseRows());
                    clock.advanceWall(Duration.ofMillis(1));
                    return List.of(first, List.of(player.skillSaveRows(), player.itemReuseRows()));
                });

                assertThat(actual.get(0)).as("rows of the first save").noneMatch(List::isEmpty);
                assertThat(actual.get(1)).as("rows of the next save").isEqualTo(actual.get(0));
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
            }
        }

        @Test
        void skillSaveRows_shouldCarryTheLoadedReuseEnd_whenTheWallClockDriftsFromGameTimeAfterTheLoad(
                ManualGameClock clock) {
            final Skill skill = skill(3, 1);
            when(skills.getSkill(3, 1)).thenReturn(skill);
            final Instant endsAt = ClockBridgeExtension.WALL_START.plusSeconds(60);
            final CharacterSkillSave reuse = CharacterSkillSave.builder()
                    .id(CharacterSkillSave.Key.builder()
                            .characterId(characterId)
                            .classIndex(0)
                            .skillId(3)
                            .skillLevel(1)
                            .build())
                    .restoreType(SkillRestoreType.REUSE)
                    .reuseDelayMs(60_000L)
                    .reuseEndsAt(endsAt)
                    .buffOrder(1)
                    .build();
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            try {
                final List<CharacterSkillSave> actual = inWorld(() -> {
                    final Player player = Player.load(stored(null).toBuilder()
                            .skillSaves(Map.of(0, List.of(reuse)))
                            .build());
                    player.restoreEffects();
                    clock.advanceWall(Duration.ofMillis(1));
                    return player.skillSaveRows();
                });

                assertThat(actual).containsExactly(reuse);
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
            }
        }
    }

    private static void knowPetTemplates() {
        when(ItemData.getInstance().getTemplate(SWORD_ID))
                .thenReturn(new EtcItem(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword"))));
        when(ItemData.getInstance().getTemplate(COLLAR_ID))
                .thenReturn(new EtcItem(
                        new StatSet(Map.of("item_id", COLLAR_ID, "name", "Collar", "etcitem_type", "PET_COLLAR"))));
        when(PetDataTable.getInstance().getPetDataByItemId(COLLAR_ID)).thenReturn(mock(PetData.class));
    }

    private static StoredCharacter withControlItem(StoredCharacter stored) {
        return stored.toBuilder()
                .warehouse(List.of(ItemEntity.builder()
                        .id(EntityIds.next())
                        .itemTemplateId(COLLAR_ID)
                        .count(1)
                        .location(ItemLocation.WAREHOUSE)
                        .version(1)
                        .build()))
                .build();
    }

    /** The pet is gone for good; what it carried is still stored as its. */
    @Nested
    @ResourceLock("PlayerConfig")
    class PetItemsOfAMaster {
        private static final long HELD_ADENA = 500;

        private final UUID petAdenaId = EntityIds.next();
        private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM);
        private final StoredCharacter stored = stored(null).toBuilder()
                .petItems(List.of(petItem(EntityIds.next(), SWORD_ID, 1), petItem(petAdenaId, Inventory.ADENA_ID, 20)))
                .build();

        private static ItemEntity petItem(UUID id, int itemTemplateId, long count) {
            return ItemEntity.builder()
                    .id(id)
                    .itemTemplateId(itemTemplateId)
                    .count(count)
                    .location(ItemLocation.PET)
                    .version(1)
                    .build();
        }

        @AfterEach
        void restoreConfig() {
            maxAdena.close();
        }

        private static List<Integer> waiting(Player player) {
            return KeptPetItems.takeFrom(player).stream().map(Item::getId).toList();
        }

        @Test
        void load_shouldGiveThePetItemsToTheMaster_whenNoControlItemIsLeft() {
            maxAdena.to("max-adena=1000");

            inWorld(() -> {
                knowPetTemplates();

                final Player player = Player.load(stored);

                assertThat(player.getInventory().getAdena()).isEqualTo(HELD_ADENA + 20);
                assertThat(player.getInventory().getItemByItemId(SWORD_ID).getItemLocation())
                        .isEqualTo(ItemLocation.INVENTORY);
                assertThat(player.getItemHolding().destroyed())
                        .as("the stack that joined another")
                        .containsExactly(petAdenaId);
                assertThat(KeptPetItems.areControlItemsHeld(player)).isFalse();
                assertThat(waiting(player)).isEmpty();
                return null;
            });
        }

        @Test
        void load_shouldKeepThePetItemsForTheNextPet_whenAnotherControlItemIsLeft() {
            maxAdena.to("max-adena=1000");

            inWorld(() -> {
                knowPetTemplates();

                final Player player = Player.load(withControlItem(stored));

                assertThat(player.getInventory().getAdena()).isEqualTo(HELD_ADENA);
                assertThat(KeptPetItems.areControlItemsHeld(player)).isTrue();
                assertThat(waiting(player)).containsExactlyInAnyOrder(SWORD_ID, Inventory.ADENA_ID);
                return null;
            });
        }

        /** An event that ends takes its items by the registry, also those no pet carries at the time. */
        @Test
        void destroy_shouldDestroyAnItemFoundInMemory_onlyOnce() {
            inWorld(() -> {
                knowPetTemplates();
                final Player player = Player.load(withControlItem(stored));
                final Item sword = LiveItems.of(SWORD_ID).getFirst();
                final UUID swordId = sword.getPersistentId();

                assertThat(KeptPetItems.destroy(player, ItemProcessType.DESTROY, sword))
                        .isTrue();
                assertThat(KeptPetItems.destroy(player, ItemProcessType.DESTROY, sword))
                        .isFalse();

                assertThat(LiveItems.find(sword.getObjectId())).isNull();
                assertThat(player.getItemHolding().destroyed()).containsExactly(swordId);
                assertThat(KeptPetItems.areControlItemsHeld(player)).isTrue();
                assertThat(waiting(player)).containsExactly(Inventory.ADENA_ID);
                return null;
            });
        }

        @Test
        void load_shouldGiveThePetItemsToTheMaster_whenTheOnlyControlItemCallsNoPet() {
            maxAdena.to("max-adena=1000");

            inWorld(() -> {
                knowPetTemplates();
                when(PetDataTable.getInstance().getPetDataByItemId(COLLAR_ID)).thenReturn(null);

                final Player player = Player.load(withControlItem(stored));

                assertThat(player.getInventory().getItemByItemId(SWORD_ID)).isNotNull();
                assertThat(waiting(player)).isEmpty();
                return null;
            });
        }

        @Test
        void load_shouldKeepTheAdenaThatDoesNotFit() {
            maxAdena.to("max-adena=" + (HELD_ADENA + 19));

            inWorld(() -> {
                knowPetTemplates();

                final Player player = Player.load(stored);

                assertThat(player.getInventory().getAdena()).isEqualTo(HELD_ADENA);
                assertThat(player.getInventory().getItemByItemId(SWORD_ID)).isNotNull();
                assertThat(KeptPetItems.areControlItemsHeld(player)).isTrue();
                assertThat(waiting(player)).containsExactly(Inventory.ADENA_ID);
                return null;
            });
        }
    }

    /** The pet died with items before its master left, so both lie in the world when the master comes back. */
    @Nested
    class PetWaitingForItsMaster {
        private final UUID swordId = EntityIds.next();
        private final StoredCharacter stored = withControlItem(stored(null)).toBuilder()
                .petItems(List.of(ItemEntity.builder()
                        .id(swordId)
                        .itemTemplateId(SWORD_ID)
                        .count(1)
                        .location(ItemLocation.PET)
                        .version(1)
                        .build()))
                .build();
        private final Pet pet = mock(Pet.class);
        private final PetInventory bag = new PetInventory(pet);

        private void withWaitingPet(Consumer<Player> check) {
            when(pet.isPet()).thenReturn(true);
            when(pet.asPet()).thenReturn(pet);
            when(pet.getInventory()).thenReturn(bag);
            inWorld(() -> {
                knowPetTemplates();
                final Player before = Player.load(stored);
                when(pet.getOwner()).thenReturn(before);
                bag.restore();
                World.addPet(before.getObjectId(), pet);
                try {
                    check.accept(before);
                } finally {
                    World.removePet(before.getObjectId());
                    bag.discard();
                }
                return null;
            });
        }

        private void decay() {
            bag.transferItemsToOwner();
            World.removePet(pet.getOwner().getObjectId());
        }

        private static List<Item> swordsOf(Player player) {
            return player.containerItems().stream()
                    .filter(item -> item.getId() == SWORD_ID)
                    .toList();
        }

        @Test
        void load_shouldLeaveTheItemsWithThePet() {
            withWaitingPet(before -> {
                final Player after = Player.load(stored);

                assertThat(swordsOf(after)).hasSize(1).containsExactlyElementsOf(bag.getItems());
                assertThat(swordsOf(after).getFirst().getHolder()).isSameAs(after.getItemHolding());
                assertThat(KeptPetItems.takeFrom(after)).isEmpty();
            });
        }

        @Test
        void load_shouldMakeTheItemsForgetTheObjectOfTheMasterThatLeft() {
            withWaitingPet(before -> {
                final Item sword = bag.getItems().iterator().next();
                World.addObject(before);
                assertThat(sword.getOwner()).isSameAs(before);
                World.removeObject(before);

                final Player after = Player.load(stored);

                World.addObject(after);
                assertThat(sword.getOwner()).isSameAs(after);
                World.removeObject(after);
            });
        }

        @Test
        void load_shouldBuildTheItemsFromTheirRows_whenThePetDecayedWhileTheMasterWasAway() {
            withWaitingPet(before -> {
                decay();

                final Player after = Player.load(stored);

                assertThat(swordsOf(after)).hasSize(1).allSatisfy(sword -> {
                    assertThat(sword.getPersistentId()).isEqualTo(swordId);
                    assertThat(sword.getHolder()).isSameAs(after.getItemHolding());
                });
                assertThat(KeptPetItems.takeFrom(after)).hasSize(1);
            });
        }

        @Test
        void decay_shouldGiveTheItemsToTheMasterOnce_whenItComesRightAfterTheLoad() {
            withWaitingPet(before -> {
                final Player after = Player.load(stored);
                when(pet.getOwner()).thenReturn(after);

                decay();

                assertThat(swordsOf(after))
                        .hasSize(1)
                        .allSatisfy(sword -> assertThat(sword.getItemLocation()).isEqualTo(ItemLocation.INVENTORY));
                assertThat(KeptPetItems.takeFrom(after)).isEmpty();
            });
        }
    }

    @Nested
    @ResourceLock("OfflineTradeConfig")
    class OfflineTradeRows {
        private static final long STARTED_AT = 1_760_000_000_000L;

        private final boolean tradeEnabled = OfflineTradeConfig.OFFLINE_TRADE_ENABLE;
        private final boolean craftEnabled = OfflineTradeConfig.OFFLINE_CRAFT_ENABLE;

        @AfterEach
        void restoreConfig() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = tradeEnabled;
            OfflineTradeConfig.OFFLINE_CRAFT_ENABLE = craftEnabled;
        }

        @Test
        void offlineTradeRows_shouldCarryTheSellStore_withTheItemsHeldOnly() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final Item notHeld = new Item(registry.allocateTransient(), Inventory.ADENA_ID);
                LiveItems.add(notHeld);
                try {
                    StoreTestObjects.putOnSale(player, player.getInventory().getAdenaInstance(), 1, 0);
                    StoreTestObjects.putOnSale(player, notHeld, 1, 0);
                    StoreLists.sellListOf(player).setTitle("Adena");
                    PrivateStores.open(player, PrivateStoreType.SELL);
                    OfflineStores.begin(player, STARTED_AT);
                    return List.of(OfflineStores.rowOf(player), OfflineStores.itemRowsOf(player));
                } finally {
                    LiveItems.remove(notHeld);
                }
            });

            assertThat(actual)
                    .containsExactly(
                            Optional.of(new OfflineTrade(
                                    characterId, Instant.ofEpochMilli(STARTED_AT), PrivateStoreType.SELL, "Adena")),
                            List.of(OfflineTradeItem.builder()
                                    .id(OfflineTradeItem.Key.builder()
                                            .characterId(characterId)
                                            .itemId(adenaId)
                                            .targetId(null)
                                            .build())
                                    .itemCount(1)
                                    .sortOrder(1)
                                    .build()));
        }

        @Test
        void offlineTradeRows_shouldCarryABuffStoreAsSellBuffs() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                BuffSales.setOffer(player, 1204, 5000);
                PrivateStores.open(player, PrivateStoreType.PACKAGE_SELL);
                BuffSales.open(player);
                OfflineStores.begin(player, STARTED_AT);
                return List.of(OfflineStores.rowOf(player), OfflineStores.itemRowsOf(player));
            });

            assertThat(actual)
                    .containsExactly(
                            Optional.of(new OfflineTrade(
                                    characterId, Instant.ofEpochMilli(STARTED_AT), PrivateStoreType.SELL_BUFFS, null)),
                            List.of(OfflineTradeItem.builder()
                                    .id(OfflineTradeItem.Key.builder()
                                            .characterId(characterId)
                                            .itemId(null)
                                            .targetId(1204)
                                            .build())
                                    .price(5000)
                                    .sortOrder(1)
                                    .build()));
        }

        @ParameterizedTest
        @EnumSource(names = {"SELL", "PACKAGE_SELL", "BUY", "MANUFACTURE"})
        void offlineTradeRow_shouldHaveNoTitle_whenTheOwnerLeftItEmpty(PrivateStoreType type) {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;
            OfflineTradeConfig.OFFLINE_CRAFT_ENABLE = true;
            final Workshops workshops = new Workshops(new WorkshopTable(mock(CharacterRecipeShopRepository.class)));

            final Optional<OfflineTrade> actual = withSlices(List.of(workshops), () -> {
                final Player player = Player.load(stored(null));
                StoreLists.sellListOf(player).setTitle(" ");
                StoreLists.buyListOf(player).setTitle(" ");
                Workshops.setTitle(player, " ");
                PrivateStores.open(player, type);
                OfflineStores.begin(player, STARTED_AT);
                return OfflineStores.rowOf(player);
            });

            assertThat(actual).get().extracting(OfflineTrade::title).isNull();
        }

        @Test
        void offlineTradeRows_shouldBeEmpty_whenTheStoreIsOpenOnline() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                BuffSales.setOffer(player, 1204, 5000);
                PrivateStores.open(player, PrivateStoreType.PACKAGE_SELL);
                BuffSales.open(player);
                return List.of(OfflineStores.rowOf(player), OfflineStores.itemRowsOf(player));
            });

            assertThat(actual).containsExactly(Optional.empty(), List.of());
        }
    }

    @Nested
    class CharacterRow {
        private final boolean experienceCommand = ExperienceCommandConfig.ENABLE_EXPERIENCE_COMMAND;

        @AfterEach
        void restoreConfig() {
            ExperienceCommandConfig.ENABLE_EXPERIENCE_COMMAND = experienceCommand;
        }

        @Test
        void characterRow_shouldKeepTheStoredBookmarkSlots() {
            final StoredCharacter stored = stored(null);
            final StoredCharacter withSlots = stored.toBuilder()
                    .character(stored.character().toBuilder().bookmarkSlots(3).build())
                    .build();

            final int actual =
                    inWorld(() -> Player.load(withSlots).characterRow().bookmarkSlots());

            assertThat(actual).isEqualTo(3);
        }

        @ParameterizedTest(name = "refused {0}, the command allowed {1} -> {2}")
        @CsvSource({"true, true, true", "false, true, false", "true, false, false"})
        void characterRow_shouldKeepWhetherThePlayerRefusesExperience_whileItCanAskForItAgain(
                boolean refused, boolean allowed, boolean expected) {
            ExperienceCommandConfig.ENABLE_EXPERIENCE_COMMAND = allowed;
            final StoredCharacter stored = stored(null);
            final StoredCharacter asLeft = stored.toBuilder()
                    .character(
                            stored.character().toBuilder().expGainOff(refused).build())
                    .build();

            final boolean actual =
                    inWorld(() -> Player.load(asLeft).characterRow().expGainOff());

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void characterRow_shouldPutTheCharacterWhereItGoesBackTo_whileItHasSuchAPlace() {
            final List<Location> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final Location standsAt = placeOf(player.characterRow());
                ReturnPlace.set(player, new Location(10, 20, 30));
                final Location inAnArena = placeOf(player.characterRow());
                ReturnPlace.take(player);
                return List.of(standsAt, inAnArena, placeOf(player.characterRow()));
            });

            assertThat(actual.get(1)).isEqualTo(new Location(10, 20, 30));
            assertThat(actual.getFirst()).isEqualTo(actual.getLast()).isNotEqualTo(actual.get(1));
        }

        @Test
        void characterRow_shouldPutAPassengerAshore() {
            final Location actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final Vehicle airship = new Vehicle(VehicleKind.AIRSHIP);
                airship.setOustLoc(new Location(10, 20, 30));
                try (MockedStatic<Vehicle> ships = mockStatic(Vehicle.class, CALLS_REAL_METHODS)) {
                    ships.when(() -> Vehicle.of(player)).thenReturn(airship);
                    return placeOf(player.characterRow());
                }
            });

            assertThat(actual).isEqualTo(new Location(10, 20, 30));
        }

        private static Location placeOf(CharacterEntity row) {
            return new Location(row.x(), row.y(), row.z());
        }

        @Test
        void characterRow_shouldCarryTheMemoryOfThePlayer() {
            final CharacterEntity actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                Karma.set(player, 5);
                return player.characterRow();
            });

            assertThat(actual)
                    .usingRecursiveComparison()
                    .comparingOnlyFields(
                            "id",
                            "accountId",
                            "name",
                            "karma",
                            "clanId",
                            "powerGrade",
                            "academyJoinLevel",
                            "apprenticeId")
                    .isEqualTo(stored(null).character().toBuilder().karma(5).build());
        }

        @Test
        void characterRow_shouldTellWhetherThePlayerIsInTheGame() {
            final GameClient client = mock(GameClient.class);

            final List<OnlineStatus> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final OnlineStatus withoutClient = player.characterRow().onlineStatus();
                player.setClient(client);
                final OnlineStatus playing = player.characterRow().onlineStatus();
                when(client.isDetached()).thenReturn(true);
                final OnlineStatus detached = player.characterRow().onlineStatus();
                player.leaveWorld();
                return List.of(
                        withoutClient, playing, detached, player.characterRow().onlineStatus());
            });

            assertThat(actual)
                    .containsExactly(
                            OnlineStatus.DETACHED, OnlineStatus.ONLINE, OnlineStatus.DETACHED, OnlineStatus.OFFLINE);
        }

        /** The players are still in the world then; nothing of them is written later. */
        @Test
        void characterRow_shouldTellThatThePlayerIsNotInTheGame_inTheLastSavesOfTheServer() {
            try {
                final List<OnlineStatus> actual = inWorld(() -> {
                    final Player player = Player.load(stored(null));
                    final OnlineStatus before = player.characterRow().onlineStatus();
                    WorldPartition.writeBehind().saveAll(() -> {});
                    return List.of(before, player.characterRow().onlineStatus());
                });

                assertThat(actual).containsExactly(OnlineStatus.DETACHED, OnlineStatus.OFFLINE);
            } finally {
                // The tests share one write-behind, which is stopping now.
                WorldLoopExtension.installWriteBehind(new AggregateWriter(
                        mock(JdbcTemplate.class),
                        mock(PlatformTransactionManager.class),
                        Runnable::run,
                        new SimpleMeterRegistry()));
            }
        }

        @Test
        void characterRow_shouldKeepTheTimeOfTheLogin_whileTheCharacterPlays(ManualGameClock clock) {
            final List<Instant> actual = withSingletons(() -> {
                final Player player = WorldLoopExtension.callInPass(() -> Player.load(stored(null)));
                final Instant atLogin = WorldLoopExtension.callInPass(
                        () -> player.characterRow().lastAccessAt());
                clock.advance(Duration.ofSeconds(40));
                final Instant later = WorldLoopExtension.callInPass(
                        () -> player.characterRow().lastAccessAt());
                return List.of(atLogin, later);
            });

            assertThat(actual.get(1)).isEqualTo(actual.get(0));
        }
    }

    @Nested
    class ClanMembership {
        // The row may be older: a change of an offline member reaches it later than the clan.
        @Test
        void load_shouldTakeTheRankAndTheSubunitFromTheClan_notFromTheRow() {
            final UUID storedClanId = EntityIds.next();
            final int clanId = registry.handleOf(storedClanId);
            final StoredCharacter loaded = stored(null);
            final StoredCharacter withClan = loaded.toBuilder()
                    .character(loaded.character().toBuilder()
                            .clanId(storedClanId)
                            .powerGrade(5)
                            .pledgeType(0)
                            .build())
                    .build();
            final int objectId = registry.handleOf(characterId);
            final ClanMember member = mock(ClanMember.class);
            when(member.getOwnPowerGrade()).thenReturn(3);
            when(member.getPledgeType()).thenReturn(Clan.SUBUNIT_ROYAL1);
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(clanId);
            when(clan.isMember(objectId)).thenReturn(true);
            when(clan.getClanMember(objectId)).thenReturn(member);
            final ClanTable clans = mock(ClanTable.class);
            when(clans.getClan(clanId)).thenReturn(clan);

            final CharacterEntity actual = inWorld(() -> {
                try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
                    table.when(ClanTable::getInstance).thenReturn(clans);
                    return Player.load(withClan).characterRow();
                }
            });

            assertThat(List.of(actual.powerGrade(), actual.pledgeType())).containsExactly(3, Clan.SUBUNIT_ROYAL1);
        }
    }

    @Nested
    class SkillSaveRows {
        @Test
        void skillSaveRows_shouldKeepTheStoredSavesOfTheActiveClass_untilTheEffectsAreRestored() {
            final CharacterSkillSave save = CharacterSkillSave.builder()
                    .id(CharacterSkillSave.Key.builder()
                            .characterId(characterId)
                            .classIndex(0)
                            .skillId(1068)
                            .skillLevel(2)
                            .build())
                    .restoreType(SkillRestoreType.EFFECT)
                    .endsAtGameMs(EFFECTS_SAVED_AT + 30_000L)
                    .tickOriginGameMs(EFFECTS_SAVED_AT)
                    .frozenAtGameMs(EFFECTS_SAVED_AT)
                    .buffOrder(1)
                    .build();

            final List<List<CharacterSkillSave>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .skillSaves(Map.of(0, List.of(save)))
                        .build());
                final List<CharacterSkillSave> beforeEntry = player.skillSaveRows();
                player.restoreEffects();
                return List.of(beforeEntry, player.skillSaveRows());
            });

            assertThat(actual).containsExactly(List.of(save), List.of());
        }

        @Test
        @ResourceLock("PlayerConfig")
        void skillSaveRows_shouldStayTheSame_whileTheRestoredEffectRuns(ManualGameClock clock) {
            final Skill buff = liveSkill(1068, 2);
            when(skills.getSkill(1068, 2)).thenReturn(buff);
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            try {
                final List<List<CharacterSkillSave>> actual = inWorld(() -> {
                    final Player player = Player.load(withEffectsSavedAt(stored(null).toBuilder())
                            .skillSaves(Map.of(0, List.of(effectSave(0))))
                            .build());
                    player.restoreEffects();
                    final List<CharacterSkillSave> first = player.skillSaveRows();
                    clock.advance(Duration.ofSeconds(5));
                    return List.of(first, player.skillSaveRows());
                });

                assertThat(actual.get(0)).as("rows of the first save").hasSize(1);
                assertThat(actual.get(1)).as("rows of the next save").isEqualTo(actual.get(0));
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
            }
        }

        @Test
        @ResourceLock("PlayerConfig")
        void setActiveClass_shouldKeepTheEffectsOfTheClassLeftStandingStill(ManualGameClock clock) {
            final Skill buff = liveSkill(1068, 2);
            when(skills.getSkill(1068, 2)).thenReturn(buff);
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            final boolean subclassStoreSkillCooltime = PlayerConfig.SUBCLASS_STORE_SKILL_COOLTIME;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            PlayerConfig.SUBCLASS_STORE_SKILL_COOLTIME = true;
            try {
                final List<List<CharacterSkillSave>> rows = inWorld(() -> {
                    final Player player = Player.load(withEffectsSavedAt(stored(null).toBuilder())
                            .subclasses(List.of(CharacterSubclass.builder()
                                    .id(new CharacterSubclass.Key(characterId, 1))
                                    .classId(PlayerClass.KNIGHT.getId())
                                    .level(40)
                                    .build()))
                            .skillSaves(Map.of(0, List.of(effectSave(0))))
                            .build());
                    player.restoreEffects();
                    clock.advance(Duration.ofSeconds(10));
                    Subclasses.change(player, 1);
                    final List<CharacterSkillSave> left = player.skillSaveRows();
                    clock.advance(Duration.ofSeconds(60));
                    final List<CharacterSkillSave> later = player.skillSaveRows();
                    Subclasses.change(player, 0);
                    return List.of(left, later);
                });

                final ArgumentCaptor<StoredEffect> restored = ArgumentCaptor.forClass(StoredEffect.class);
                verify(buff, times(2)).applyStoredEffects(any(), restored.capture());
                assertThat(rows.get(1))
                        .as("rows of the class left, a minute later")
                        .isEqualTo(rows.get(0));
                assertThat(restored.getValue())
                        .as("the effect given back")
                        .isEqualTo(StoredEffect.builder()
                                .remainingMillis(20_000L)
                                .tickPhaseMillis(10_000)
                                .build());
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
                PlayerConfig.SUBCLASS_STORE_SKILL_COOLTIME = subclassStoreSkillCooltime;
            }
        }

        @Test
        @ResourceLock("PlayerConfig")
        void setActiveClass_shouldLeaveTheCooldownsWithTheirClass_butKeepWhatTheNewSkillsHoldBack() {
            final Skill used = skill(3, 1);
            final Skill heldBack = skill(4, 1);
            final Skill ofTheClan = skill(5, 1);
            when(skills.getSkill(3, 1)).thenReturn(used);
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            final SiegeManager sieges = mock(SiegeManager.class);
            when(sieges.getSiegeClanMinLevel()).thenReturn(5);
            try (MockedStatic<SiegeManager> manager = mockStatic(SiegeManager.class)) {
                manager.when(SiegeManager::getInstance).thenReturn(sieges);
                inWorld(() -> {
                    final Player player = Player.load(stored(null).toBuilder()
                            .subclasses(List.of(CharacterSubclass.builder()
                                    .id(new CharacterSubclass.Key(characterId, 1))
                                    .classId(PlayerClass.KNIGHT.getId())
                                    .level(40)
                                    .build()))
                            .build());
                    player.restoreEffects();
                    final Clan clan = mock(Clan.class);
                    when(clan.isMember(player.getObjectId())).thenReturn(true);
                    final ClanSkills clanSkills = new ClanSkills(new ClanSubunits());
                    clanSkills.add(0, ofTheClan);
                    when(clan.getSkills()).thenReturn(clanSkills);
                    // Below zero the clan's skills are held back.
                    when(clan.getReputationScore()).thenReturn(-1);
                    player.setClan(clan);
                    Cooldowns.start(player, used, 600_000);
                    Cooldowns.holdBack(player, heldBack);
                    final Instant end = Cooldowns.of(player, used).endsAt();

                    Subclasses.change(player, 1);

                    assertThat(Cooldowns.isReady(player, used)).isTrue();
                    assertThat(Cooldowns.isReady(player, heldBack)).isTrue();
                    assertThat(Cooldowns.isReady(player, ofTheClan)).isFalse();

                    Subclasses.change(player, 0);

                    assertThat(Cooldowns.of(player, used).endsAt()).isEqualTo(end);
                    return null;
                });
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
            }
        }

        @Test
        void restoreEffects_shouldGiveBackTheTimeTheEffectHadAtTheSave_whateverTheGameTimeNow() {
            final Skill buff = skill(1068, 2);
            when(skills.getSkill(1068, 2)).thenReturn(buff);
            final CharacterSkillSave save = effectSave(0).toBuilder()
                    .tickOriginGameMs(EFFECTS_SAVED_AT - 4_000L)
                    .build();

            inWorld(() -> {
                Player.load(withEffectsSavedAt(stored(null).toBuilder())
                                .skillSaves(Map.of(0, List.of(save)))
                                .build())
                        .restoreEffects();
                return null;
            });

            verify(buff)
                    .applyStoredEffects(
                            any(),
                            eq(StoredEffect.builder()
                                    .remainingMillis(30_000L)
                                    .tickPhaseMillis(4_000)
                                    .build()));
        }

        @Test
        @ResourceLock("PlayerConfig")
        void characterRow_shouldCarryTheSaveTime_onlyWhileAnEffectOfTheClassInPlayRuns(ManualGameClock clock) {
            final Skill buff = liveSkill(1068, 2);
            when(skills.getSkill(1068, 2)).thenReturn(buff);
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            try {
                final List<Object> actual = inWorld(() -> {
                    final Player player = Player.load(withEffectsSavedAt(stored(null).toBuilder())
                            .skillSaves(Map.of(0, List.of(effectSave(0))))
                            .build());
                    final Long beforeEntry = player.characterRow().effectsSavedAtGameMs();
                    final List<CharacterSkillSave> rowsBeforeEntry = player.skillSaveRows();
                    player.restoreEffects();
                    final Long running = player.characterRow().effectsSavedAtGameMs();
                    player.stopAllEffects();
                    return Arrays.asList(
                            beforeEntry,
                            rowsBeforeEntry,
                            running,
                            player.characterRow().effectsSavedAtGameMs());
                });

                assertThat(actual)
                        .containsExactly(
                                null,
                                List.of(effectSave(0).toBuilder()
                                        .frozenAtGameMs(EFFECTS_SAVED_AT)
                                        .build()),
                                clock.gameMillis(),
                                null);
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
            }
        }
    }

    @Nested
    class SetActiveClass {
        private static final int WITHOUT_TEMPLATE = PlayerClass.INSPECTOR.getId();

        @Test
        void classSteps_shouldReachTheSlices_whenTheClassTheyAreAboutIsActive() {
            final PlayerLifecycle slice = mock(PlayerLifecycle.class);
            final List<List<Integer>> changes = new ArrayList<>();
            doAnswer(call -> {
                        final Player player = call.getArgument(0);
                        return changes.add(List.of(
                                PlayerClasses.of(player).getIndex(),
                                PlayerClasses.of(player).getActive()));
                    })
                    .when(slice)
                    .classChanged(any());

            withSlices(List.of(slice), () -> {
                final Player player =
                        Player.load(withSubclass(stored(null).toBuilder()).build());
                Subclasses.change(player, 1);
                ClassTransfers.transfer(player, PlayerClass.PALADIN.getId());
                Subclasses.replace(player, 1, PlayerClass.WIZARD.getId());
                verify(slice).classRemoved(player, 1);
                return null;
            });

            assertThat(changes)
                    .containsExactly(
                            List.of(1, PlayerClass.KNIGHT.getId()),
                            List.of(1, PlayerClass.PALADIN.getId()),
                            List.of(1, PlayerClass.WIZARD.getId()));
        }

        @Test
        void setActiveClass_shouldChangeTheClass_whenASliceFails() {
            final PlayerLifecycle failing = mock(PlayerLifecycle.class);
            doThrow(new IllegalStateException("bad state")).when(failing).classChanged(any());

            withSlices(List.of(failing), () -> {
                final Player player =
                        Player.load(withSubclass(stored(null).toBuilder()).build());

                assertThat(Subclasses.change(player, 1)).isTrue();

                assertThat(PlayerClasses.of(player).getIndex()).isEqualTo(1);
                assertThat(PlayerClasses.of(player).isChanging()).isFalse();
                return null;
            });
        }

        // The number of the place comes from the client; the class may be gone from the datapack.
        @ParameterizedTest(name = "{0}")
        @MethodSource("refused")
        void refusedStep_shouldLeaveTheCharacterAsItWas(Predicate<Player> step) {
            final Skill used = skill(3, 1);

            inWorld(() -> {
                when(PlayerTemplateData.getInstance().getTemplate(WITHOUT_TEMPLATE))
                        .thenReturn(null);
                final Player player = Player.load(stored(null).toBuilder()
                        .subclasses(List.of(subclass(1, PlayerClass.KNIGHT.getId()), subclass(2, WITHOUT_TEMPLATE)))
                        .build());
                Subclasses.change(player, 1);
                Cooldowns.start(player, used, 600_000);
                final List<CharacterSubclass> before = PlayerClasses.rows(player);

                assertThat(step.test(player)).isFalse();

                assertThat(PlayerClasses.of(player).getIndex()).isEqualTo(1);
                assertThat(PlayerClasses.of(player).getActive()).isEqualTo(PlayerClass.KNIGHT.getId());
                assertThat(PlayerClasses.rows(player)).isEqualTo(before);
                assertThat(Cooldowns.isReady(player, used)).isFalse();
                assertThat(PlayerClasses.of(player).isChanging()).isFalse();
                return null;
            });
        }

        static Stream<Named<Predicate<Player>>> refused() {
            return Stream.of(
                    Named.of("change to a place without a subclass", player -> Subclasses.change(player, 3)),
                    Named.of("change to a class without a template", player -> Subclasses.change(player, 2)),
                    Named.of(
                            "replace at a place without a subclass",
                            player -> Subclasses.replace(player, 3, PlayerClass.WIZARD.getId())),
                    Named.of(
                            "replace by a class without a template",
                            player -> Subclasses.replace(player, 1, WITHOUT_TEMPLATE)),
                    Named.of("add a class without a template", player -> Subclasses.add(player, WITHOUT_TEMPLATE)));
        }

        @Test
        @ResourceLock("PlayerConfig")
        void replace_shouldLeaveNoCooldownOfTheClassInPlay_butKeepThoseOfAnotherOne() {
            final Skill used = skill(3, 1);
            when(skills.getSkill(3, 1)).thenReturn(used);
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            try {
                inWorld(() -> {
                    final Player player =
                            Player.load(withSubclass(stored(null).toBuilder()).build());
                    player.restoreEffects();
                    Cooldowns.start(player, used, 600_000);
                    Subclasses.change(player, 1);
                    Cooldowns.start(player, used, 600_000);

                    Subclasses.replace(player, 1, PlayerClass.WIZARD.getId());

                    assertThat(Cooldowns.isReady(player, used))
                            .as("the new class")
                            .isTrue();
                    assertThat(player.skillSaveRows())
                            .extracting(save -> save.id().classIndex())
                            .containsExactly(0);
                    return null;
                });
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
            }
        }

        @Test
        void replace_shouldTellOfTheOldAndTheNewClass_beforeItReturns() {
            final List<Integer> told = new ArrayList<>();

            inWorld(() -> {
                final Player player =
                        Player.load(withSubclass(stored(null).toBuilder()).build());
                player.addListener(new ConsumerEventListener(
                        player,
                        EventType.ON_PLAYER_PROFESSION_CANCEL,
                        (OnPlayerProfessionCancel event) -> told.add(event.classId()),
                        this));
                player.addListener(new ConsumerEventListener(
                        player,
                        EventType.ON_PLAYER_PROFESSION_CHANGE,
                        (OnPlayerProfessionChange event) ->
                                told.add(PlayerClasses.of(event.player()).getActive()),
                        this));

                Subclasses.replace(player, 1, PlayerClass.WIZARD.getId());

                assertThat(told).containsExactly(PlayerClass.KNIGHT.getId(), PlayerClass.WIZARD.getId());
                return null;
            });
        }

        // The list for the client is made in the transfer, and a script that names no base class would leave the old
        // one.
        @Test
        void transfer_shouldChangeTheBaseClass_whenItIsInPlay() {
            inWorld(() -> {
                final Player player =
                        Player.load(withSubclass(stored(null).toBuilder()).build());

                ClassTransfers.transfer(player, PlayerClass.WARRIOR.getId());
                assertThat(PlayerClasses.of(player).getBase()).isEqualTo(PlayerClass.WARRIOR.getId());

                Subclasses.change(player, 1);
                ClassTransfers.transfer(player, PlayerClass.PALADIN.getId());
                assertThat(PlayerClasses.of(player).getBase()).isEqualTo(PlayerClass.WARRIOR.getId());
                return null;
            });
        }

        @Test
        void setActiveClass_shouldTakeTheRowsOfTheNewClassFromMemory_withoutARead() {
            final Skill subclassSkill = skill(1177, 5);
            final Skill subclassEffect = skill(1068, 2);
            when(skills.getSkill(1177, 5)).thenReturn(subclassSkill);
            when(skills.getSkill(1068, 2)).thenReturn(subclassEffect);

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(withSubclass(stored(null).toBuilder())
                        .skills(Map.of(1, List.of(skillRow(1, 1177, 5))))
                        .skillSaves(Map.of(
                                1,
                                List.of(CharacterSkillSave.builder()
                                        .id(CharacterSkillSave.Key.builder()
                                                .characterId(characterId)
                                                .classIndex(1)
                                                .skillId(1068)
                                                .skillLevel(2)
                                                .build())
                                        .buffOrder(1)
                                        .restoreType(SkillRestoreType.EFFECT)
                                        .endsAtGameMs(EFFECTS_SAVED_AT + 30_000L)
                                        .tickOriginGameMs(EFFECTS_SAVED_AT)
                                        .frozenAtGameMs(EFFECTS_SAVED_AT)
                                        .build())))
                        .shortcuts(Map.of(
                                1,
                                List.of(CharacterShortcut.builder()
                                        .id(CharacterShortcut.Key.builder()
                                                .characterId(characterId)
                                                .classIndex(1)
                                                .page(0)
                                                .slot(2)
                                                .build())
                                        .shortcutType(ShortcutType.ACTION)
                                        .targetId(3)
                                        .build())))
                        .build());
                stores.values().forEach(Mockito::clearInvocations);
                Subclasses.change(player, 1);
                return List.of(
                        PlayerClasses.of(player).getIndex(),
                        player.getKnownSkill(1177) == subclassSkill,
                        Shortcuts.of(player).stream()
                                .filter(shortcut -> shortcut.position() == 2)
                                .map(Shortcut::id)
                                .toList());
            });

            assertThat(actual).containsExactly(1, true, List.of(3));
            verify(subclassEffect).applyStoredEffects(any(), any());
            assertThat(reads()).as("reads of the class switch").isEmpty();
        }

        @Test
        void setActiveClass_shouldGiveBackTheRowsOfTheClassLeft() {
            final Skill baseSkill = skill(3, 1);
            final Skill learned = skill(4, 1);
            when(skills.getSkill(3, 1)).thenReturn(baseSkill);
            when(skills.getSkill(4, 1)).thenReturn(learned);

            final List<Boolean> actual = inWorld(() -> {
                final Player player = Player.load(withSubclass(stored(null).toBuilder())
                        .skills(Map.of(0, List.of(skillRow(0, 3, 1))))
                        .build());
                LearnedSkills.learn(player, learned);
                Shortcuts.put(player, new Shortcut(17, ShortcutType.ACTION, 7, -1, false));
                Subclasses.change(player, 1);
                final boolean leftBehind = player.getKnownSkill(4) == null;
                Subclasses.change(player, 0);
                return List.of(
                        leftBehind,
                        player.getKnownSkill(3) == baseSkill,
                        player.getKnownSkill(4) == learned,
                        Shortcuts.of(player).stream().anyMatch(shortcut -> shortcut.position() == 17));
            });

            assertThat(actual).containsExactly(true, true, true, true);
            assertThat(reads()).as("reads of the class switches").isEmpty();
        }

        private StoredCharacter.StoredCharacterBuilder withSubclass(StoredCharacter.StoredCharacterBuilder stored) {
            return stored.subclasses(List.of(subclass(1, PlayerClass.KNIGHT.getId())));
        }

        private CharacterSubclass subclass(int classIndex, int classId) {
            return CharacterSubclass.builder()
                    .id(new CharacterSubclass.Key(characterId, classIndex))
                    .classId(classId)
                    .level(40)
                    .build();
        }
    }

    @Nested
    class RestoreServitor {
        @Test
        void restoreServitor_shouldTakeTheStoredServitorFromMemory_withoutARead() {
            final Skill summon = skill(1129, 1);
            final CharacterSummonRepository repository = mock(CharacterSummonRepository.class);
            final CharSummonTable table = new CharSummonTable(mock(PetRepository.class), repository);

            inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .skills(Map.of(0, List.of(skillRow(0, 1129, 1))))
                        .summons(List.of(summonRow(1129)))
                        .build());
                when(skills.getSkill(1129, player.getSkillLevel(1129))).thenReturn(summon);
                final Servitor servitor = mock(Servitor.class);
                when(servitor.getOwner()).thenReturn(player);
                when(servitor.getReferenceSkill()).thenReturn(1129);
                when(servitor.getLifeTimeRemaining()).thenReturn(60_000);
                table.saveSummon(servitor);
                table.restoreServitor(player);
                return null;
            });

            verify(summon).applyEffects(any(), any());
            verifyNoInteractions(repository);
        }
    }

    @Nested
    class SummonRows {
        @Test
        void summonRows_shouldCarryTheServitorKeptInMemory_withoutAWrite() {
            final CharacterSummonRepository repository = mock(CharacterSummonRepository.class);
            final CharSummonTable table = new CharSummonTable(mock(PetRepository.class), repository);

            final List<List<CharacterSummon>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .summons(List.of(summonRow(1128)))
                        .build());
                final Servitor servitor = mock(Servitor.class);
                when(servitor.getOwner()).thenReturn(player);
                when(servitor.getReferenceSkill()).thenReturn(1129);
                when(servitor.getLifeTimeRemaining()).thenReturn(60_000);
                when(servitor.getCurrentHp()).thenReturn(300.0);
                when(servitor.getCurrentMp()).thenReturn(100.0);
                table.saveSummon(servitor);
                final List<CharacterSummon> kept = StoredServitors.rowsOf(player);
                table.removeServitor(player);
                return List.of(kept, StoredServitors.rowsOf(player));
            });

            assertThat(actual.get(0)).containsExactlyInAnyOrder(summonRow(1128), summonRow(1129));
            assertThat(actual.get(1)).as("rows after the servitor was removed").isEmpty();
            verifyNoInteractions(repository);
        }

        @Test
        void summonSkillSaveRows_shouldCarryTheLoadedServitorEffects() {
            final Skill buff = skill(1068, 1);
            when(buff.hasEffects(EffectScope.GENERAL)).thenReturn(true);
            when(skills.getSkill(1068, 1)).thenReturn(buff);
            final CharacterSummonSkillSave save = CharacterSummonSkillSave.builder()
                    .id(CharacterSummonSkillSave.Key.builder()
                            .characterId(characterId)
                            .classIndex(0)
                            .summonSkillId(1129)
                            .skillId(1068)
                            .skillLevel(1)
                            .build())
                    .remainingMs(30_000L)
                    .buffIndex(1)
                    .build();

            final List<CharacterSummonSkillSave> actual = inWorld(() -> Player.load(stored(null).toBuilder()
                            .summonSkillSaves(List.of(save))
                            .build())
                    .summonSkillSaveRows());

            assertThat(actual).containsExactly(save);
        }

        @Test
        void deleteMe_shouldDropTheSummonEffectsOfTheCharacter() {
            final Skill buff = skill(1068, 1);
            when(buff.hasEffects(EffectScope.GENERAL)).thenReturn(true);
            when(skills.getSkill(1068, 1)).thenReturn(buff);
            final CharacterSummonSkillSave save = CharacterSummonSkillSave.builder()
                    .id(CharacterSummonSkillSave.Key.builder()
                            .characterId(characterId)
                            .classIndex(0)
                            .summonSkillId(1129)
                            .skillId(1068)
                            .skillLevel(1)
                            .build())
                    .remainingMs(30_000L)
                    .buffIndex(1)
                    .build();

            final List<CharacterSummonSkillSave> actual = inWorld(() -> {
                final Player player = Player.load(
                        stored(null).toBuilder().summonSkillSaves(List.of(save)).build());
                player.deleteMe();
                return Player.load(stored(null)).summonSkillSaveRows();
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void deleteMe_shouldDropTheCommunityBoardBypassOfThePlayer() {
            final String actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                CommunityBoardHandler.getInstance().addBypass(player, "Home", "_bbshome");
                player.deleteMe();
                return CommunityBoardHandler.getInstance().removeBypass(player);
            });

            assertThat(actual).isNull();
        }
    }

    @Nested
    class OfflinePlaySettingRows {
        private final boolean restoreOffliners = OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS;

        @AfterEach
        void restoreConfig() {
            OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = restoreOffliners;
        }

        @Test
        void offlinePlaySettingRows_shouldTellThatTheCharacterPlaysAndItsSoulshots_onlyInOfflinePlay() {
            OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = true;

            final List<List<CharacterOfflinePlaySetting>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                AutoPlayers.begin(player);
                AutoShots.turnOn(player, 1835);
                OfflinePlays.begin(player);
                final List<CharacterOfflinePlaySetting> offline = OfflinePlays.settingRowsOf(player);
                OfflinePlays.end(player);
                return List.of(offline, OfflinePlays.settingRowsOf(player));
            });

            assertThat(actual)
                    .containsExactly(
                            List.of(
                                    new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                                            .characterId(characterId)
                                            .entryType(OfflinePlayEntryType.PLAYING)
                                            .targetId(null)
                                            .build()),
                                    new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                                            .characterId(characterId)
                                            .entryType(OfflinePlayEntryType.ACTIVE_SOULSHOT)
                                            .targetId(1835)
                                            .build())),
                            List.of());
        }
    }

    @Nested
    class OfflinePlayPartyMemberRow {
        private final boolean restoreOffliners = OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS;
        private final boolean assistLeader = AutoPlayConfig.ENABLE_AUTO_ASSIST;

        @AfterEach
        void restoreConfig() {
            OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = restoreOffliners;
            AutoPlayConfig.ENABLE_AUTO_ASSIST = assistLeader;
        }

        @Test
        void offlinePlayPartyMemberRow_shouldFollowThePartyOfTheMoment() {
            OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = true;
            AutoPlayConfig.ENABLE_AUTO_ASSIST = true;
            final UUID leaderId = EntityIds.next();
            final Player leader = mock(Player.class);
            WorldLoopExtension.runInPass(() -> AutoPlayers.begin(leader));
            when(leader.getCharacterId()).thenReturn(leaderId);
            final Party party = mock(Party.class);
            when(party.getLeader()).thenReturn(leader);
            when(party.getDistributionType()).thenReturn(PartyDistributionType.RANDOM);

            final List<Optional<CharacterOfflinePlayPartyMember>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                AutoPlayers.begin(player);
                player.setParty(party);
                final Optional<CharacterOfflinePlayPartyMember> inGroup = OfflinePlays.partyRowOf(player);
                player.setParty(null);
                return List.of(inGroup, OfflinePlays.partyRowOf(player));
            });

            assertThat(actual)
                    .containsExactly(
                            Optional.of(CharacterOfflinePlayPartyMember.builder()
                                    .characterId(characterId)
                                    .leaderCharacterId(leaderId)
                                    .distributionType(PartyDistributionType.RANDOM)
                                    .build()),
                            Optional.empty());
        }
    }

    @Nested
    class RelationRows {
        @Test
        void relationRows_shouldCarryTheFriendsAndTheBlockedOfMemory_withoutAWrite() {
            final UUID blockedId = EntityIds.next();

            final List<CharacterRelation> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                BlockLists.restore(player, List.of(registry.handleOf(blockedId)));
                return player.relationRows();
            });

            assertThat(actual)
                    .containsExactlyInAnyOrder(
                            new CharacterRelation(CharacterRelation.Key.builder()
                                    .characterId(characterId)
                                    .targetCharacterId(friendId)
                                    .relation(RelationType.FRIEND)
                                    .build()),
                            new CharacterRelation(CharacterRelation.Key.builder()
                                    .characterId(characterId)
                                    .targetCharacterId(blockedId)
                                    .relation(RelationType.BLOCK)
                                    .build()));
        }

        @Test
        void contactRows_shouldCarryTheContactsOfMemory_withoutAWrite() {
            final UUID goneId = EntityIds.next();
            final UUID addedId = EntityIds.next();

            final List<CharacterContact> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .contacts(Map.of(goneId, "Gone"))
                        .build());
                when(CharInfoTable.getInstance().getIdByName("Added")).thenReturn(registry.handleOf(addedId));
                when(CharInfoTable.getInstance().getIdByName("Gone")).thenReturn(registry.handleOf(goneId));
                ContactList.of(player).add("Added");
                ContactList.of(player).remove("Gone");
                return ContactList.of(player).rows(characterId);
            });

            assertThat(actual)
                    .containsExactly(new CharacterContact(CharacterContact.Key.builder()
                            .characterId(characterId)
                            .contactCharacterId(addedId)
                            .build()));
        }

        @Test
        void forgetCharacter_shouldDropTheDeletedCharacterFromEveryListOfThePlayer() {
            final List<List<?>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .contacts(Map.of(friendId, "Friend"))
                        .otherCharacters(Map.of(friendId, "Friend"))
                        .build());
                final int friend = registry.findHandle(friendId).orElseThrow();
                BlockLists.restore(player, List.of(friend));

                player.forgetCharacter(friend, friendId);

                return List.of(
                        player.relationRows(),
                        ContactList.of(player).rows(characterId),
                        List.copyOf(FreightReceivers.of(player).values()));
            });

            assertThat(actual).containsExactly(List.of(), List.of(), List.of());
        }
    }

    @Nested
    class PremiumItemRows {
        @Test
        void premiumItemRows_shouldCarryTheItemsLeftToWithdraw_withoutAWrite() {
            final List<CharacterPremiumItem> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .premiumItems(List.of(premiumItemRow(1, 10), premiumItemRow(2, 5)))
                        .build());
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                PremiumItems.leave(player, 1, 4);
                PremiumItems.leave(player, 2, 0);
                return PremiumItems.rowsOf(player);
            });

            assertThat(actual).containsExactly(premiumItemRow(1, 4));
            assertThat(persistenceWrites()).isEmpty();
        }

        private CharacterPremiumItem premiumItemRow(int itemNum, long count) {
            return CharacterPremiumItem.builder()
                    .id(new CharacterPremiumItem.Key(characterId, itemNum))
                    .itemTemplateId(Inventory.ADENA_ID)
                    .count(count)
                    .senderName("Shop")
                    .build();
        }
    }

    @Nested
    class RebirthRow {
        @Test
        void rebirthRow_shouldCarryTheSelectedSkillsOfMemory() {
            final Optional<CharacterRebirth> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .rebirthCount(1)
                        .rebirthSkillIds(List.of(3))
                        .build());
                Rebirths.load(player, 1, List.of(3, 4));
                return Rebirths.row(player);
            });

            assertThat(actual)
                    .contains(CharacterRebirth.builder()
                            .characterId(characterId)
                            .rebirthCount(1)
                            .selectedSkillIds(List.of(3, 4))
                            .build());
        }

        @Test
        void rebirthRow_shouldBeEmpty_whenTheCharacterWasNeverReborn() {
            assertThat(inWorld(() -> Rebirths.row(Player.load(stored(null))))).isEmpty();
        }
    }

    @Nested
    class PremiumRow {
        @Test
        void premiumRow_shouldCarryTheLoadedEnd_untilThePremiumIsRemoved() {
            final Instant endsAt = WorldLoopExtension.WALL_START.plusSeconds(3_600);

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(StoredCharacter.WorldEntry.builder()
                        .premiumEndsAt(endsAt)
                        .build()));
                final Object loaded = Premiums.rowOf(player);
                Premiums.setEnd(player, null);
                return List.of(loaded, Premiums.rowOf(player));
            });

            assertThat(actual)
                    .containsExactly(Optional.of(new CharacterPremium(characterId, endsAt)), Optional.empty());
        }
    }

    @Nested
    class TransmogRows {
        @Test
        void transmogRows_shouldCarryTheLoadedAndTheNewUnlocks() {
            final List<CharacterTransmog> actual = inWorld(() -> {
                final Player player = Player.load(stored(StoredCharacter.WorldEntry.builder()
                        .transmogItemIds(List.of(6378))
                        .build()));
                Transmogs.unlock(player, 6379);
                return Transmogs.rowsOf(player);
            });

            assertThat(actual)
                    .containsExactlyInAnyOrder(
                            new CharacterTransmog(new CharacterTransmog.Key(characterId, 6378)),
                            new CharacterTransmog(new CharacterTransmog.Key(characterId, 6379)));
        }
    }

    @Nested
    @ResourceLock("PlayerConfig")
    class LeaveWorld {
        @Test
        void leaveWorld_shouldKeepTheRowsOfTheLogoutSave_whileGameTimeRunsOnForABuffedRegeneratingCharacter(
                ManualGameClock clock) {
            final Skill buff = liveSkill(1068, 2);
            when(skills.getSkill(1068, 2)).thenReturn(buff);
            final boolean storeSkillCooltime = PlayerConfig.STORE_SKILL_COOLTIME;
            final double hpRegenMultiplier = PlayerConfig.HP_REGEN_MULTIPLIER;
            PlayerConfig.STORE_SKILL_COOLTIME = true;
            PlayerConfig.HP_REGEN_MULTIPLIER = 1;
            try {
                final List<List<Object>> actual = withSingletons(() -> {
                    final Player player = WorldLoopExtension.callInPass(() -> {
                        final Player loaded = Player.load(withEffectsSavedAt(stored(null).toBuilder())
                                .skillSaves(Map.of(0, List.of(effectSave(0))))
                                .build());
                        loaded.restoreEffects();
                        StatChanges.put(loaded, this, List.of(Modifier.always(Stat.MAX_HP, Op.ADD, 1_000)));
                        loaded.setSpawned(true);
                        Health.setHp(loaded, 1);
                        loaded.leaveWorld();
                        return loaded;
                    });
                    final List<Object> first = WorldLoopExtension.callInPass(() -> saveRows(player));
                    clock.advance(Duration.ofSeconds(40));
                    WorldLoopExtension.passAfter(Duration.ofSeconds(40));
                    return List.of(first, WorldLoopExtension.callInPass(() -> saveRows(player)));
                });

                assertThat((List<?>) actual.get(0).get(1))
                        .as("effect rows of the first save")
                        .hasSize(1);
                assertThat(actual.get(1)).as("rows of the next save").isEqualTo(actual.get(0));
            } finally {
                PlayerConfig.STORE_SKILL_COOLTIME = storeSkillCooltime;
                PlayerConfig.HP_REGEN_MULTIPLIER = hpRegenMultiplier;
            }
        }

        @Test
        void leaveWorld_shouldTakeThePlayerOutAndGoOn_whenStepsFail() {
            final List<Boolean> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                World.addObject(player);
                final PlayerAI ai = mock(PlayerAI.class);
                doThrow(new IllegalStateException("the AI")).when(ai).stopAITask();
                player.setAI(ai);
                final ChatService chat = ChatService.getInstance();
                doThrow(new IllegalStateException("the chat")).when(chat).forget(player);

                player.leaveWorld();

                verify(ai).stopAITask();
                verify(chat).forget(player);
                return List.of(
                        World.getPlayer(player.getObjectId()) == null,
                        player.getEffectList().areTimersStopped());
            });

            assertThat(actual).as("out of the world, effect timers stopped").containsExactly(true, true);
        }

        private static List<Object> saveRows(Player player) {
            return List.of(player.characterRow(), player.skillSaveRows());
        }
    }

    private StoredCharacter.StoredCharacterBuilder withEffectsSavedAt(StoredCharacter.StoredCharacterBuilder stored) {
        final StoredCharacter built = stored.build();
        return built.toBuilder()
                .character(built.character().toBuilder()
                        .effectsSavedAtGameMs(EFFECTS_SAVED_AT)
                        .build());
    }

    private CharacterSkillSave effectSave(int classIndex) {
        return CharacterSkillSave.builder()
                .id(CharacterSkillSave.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .skillId(1068)
                        .skillLevel(2)
                        .build())
                .restoreType(SkillRestoreType.EFFECT)
                .endsAtGameMs(EFFECTS_SAVED_AT + 30_000L)
                .tickOriginGameMs(EFFECTS_SAVED_AT)
                .buffOrder(1)
                .build();
    }

    private static Skill liveSkill(int id, int level) {
        final Skill skill = skill(id, level);
        when(skill.getAbnormalType()).thenReturn(AbnormalType.NONE);
        doAnswer(invocation -> {
                    final Creature effected = invocation.getArgument(0);
                    final BuffInfo info = new BuffInfo(effected, effected, skill);
                    info.restoreTiming(invocation.getArgument(1));
                    effected.getEffectList().add(info);
                    return null;
                })
                .when(skill)
                .applyStoredEffects(any(), any());
        return skill;
    }

    private static Skill skill(int id, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(level);
        when(skill.getReuseHashCode()).thenReturn(SkillData.getSkillHashCode(id, level));
        return skill;
    }

    private CharacterSkill skillRow(int classIndex, int id, int level) {
        return CharacterSkill.builder()
                .id(CharacterSkill.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .skillId(id)
                        .build())
                .skillLevel(level)
                .build();
    }

    private CharacterSummon summonRow(int summonSkillId) {
        return CharacterSummon.builder()
                .id(new CharacterSummon.Key(characterId, summonSkillId))
                .currentHp(300)
                .currentMp(100)
                .lifeRemainingMs(60_000)
                .build();
    }

    private StoredCharacter stored(StoredCharacter.WorldEntry worldEntry) {
        registry.handleOf(characterId);
        final CharacterEntity character = CharacterEntity.builder()
                .id(characterId)
                .accountId(accountId)
                .name("Loaded")
                .classId(PlayerClass.FIGHTER.getId())
                .baseClassId(PlayerClass.FIGHTER.getId())
                .level(1)
                .currentHp(100)
                .currentCp(50)
                .currentMp(30)
                .build();
        return StoredCharacter.builder()
                .characterId(characterId)
                .character(character)
                .subclasses(List.of())
                .classIndex(0)
                .otherCharacters(Map.of())
                .inventory(List.of(ItemEntity.builder()
                        .id(adenaId)
                        .itemTemplateId(Inventory.ADENA_ID)
                        .count(500)
                        .location(ItemLocation.INVENTORY)
                        .build()))
                .warehouse(List.of())
                .freight(List.of())
                .skills(Map.of())
                .skillSaves(Map.of())
                .shortcuts(Map.of())
                .ofSlices(SavedRows.NONE)
                .premiumItems(List.of())
                .petItems(List.of())
                .itemReuses(List.of())
                .friends(List.of(friendId))
                .blocked(List.of())
                .contacts(Map.of())
                .account(StoredAccount.NONE)
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .offlineTradeItems(List.of())
                .offlinePlaySettings(List.of())
                .worldEntry(withRows(
                        worldEntry == null
                                ? StoredCharacter.WorldEntry.builder().build()
                                : worldEntry))
                .build();
    }

    private static StoredCharacter.WorldEntry withRows(StoredCharacter.WorldEntry worldEntry) {
        return worldEntry.toBuilder()
                .transmogItemIds(worldEntry.transmogItemIds() == null ? List.of() : worldEntry.transmogItemIds())
                .build();
    }

    private <T> T withSlices(List<PlayerLifecycle> slices, Supplier<T> body) {
        final PlayerLifecycles bound = new PlayerLifecycles(slices);
        try (MockedStatic<PlayerLifecycles> lifecycles = mockStatic(PlayerLifecycles.class)) {
            lifecycles.when(PlayerLifecycles::current).thenReturn(bound);
            lifecycles.when(() -> PlayerLifecycles.guarded(any(), any(), any())).thenCallRealMethod();
            return inWorld(body);
        }
    }

    private <T> T inWorld(Supplier<T> body) {
        return withSingletons(() -> WorldLoopExtension.callInPass(body));
    }

    // Static mocks are thread-local; the passes run on the test thread.
    private <T> T withSingletons(Supplier<T> body) {
        new IdManager(registry);
        final PlayerTemplate template = mock(PlayerTemplate.class);
        when(template.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        final PlayerTemplateData templates = mock(PlayerTemplateData.class);
        when(templates.getTemplate(anyInt())).thenReturn(template);
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(Inventory.ADENA_ID))
                .thenReturn(new EtcItem(new StatSet(
                        Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true, "weight", 1))));
        final ExperienceData experience = mock(ExperienceData.class);
        when(experience.getMaxLevel()).thenReturn(MAX_LEVEL);
        when(experience.getExpForLevel(anyInt())).thenAnswer(call -> 1_000L * call.<Integer>getArgument(0));
        final Map<Class<?>, Object> singletons = new LinkedHashMap<>();
        singletons.put(ExperienceData.class, experience);
        singletons.put(PlayerTemplateData.class, templates);
        singletons.put(ItemData.class, items);
        singletons.put(SkillData.class, skills);
        singletons.put(ChatService.class, mock(ChatService.class));
        singletons.put(
                AccountStates.class,
                new AccountStates(
                        mock(JdbcAggregateOperations.class),
                        mock(AccountPrimePointsRepository.class),
                        mock(AccountHardwareRepository.class)));
        STATIC_DATA.forEach(type -> singletons.put(type, mock(type)));
        STORES.forEach(type -> stores.put(type, mock(type)));
        singletons.putAll(stores);

        final List<MockedStatic<?>> bound = new ArrayList<>();
        try {
            bound.add(mockStatic(Geo.class));
            singletons.forEach((type, instance) -> bound.add(bind(type, instance)));
            return body.get();
        } finally {
            bound.forEach(MockedStatic::close);
        }
    }

    private static <T> MockedStatic<T> bind(Class<T> type, Object instance) {
        final MockedStatic<T> mocked = mockStatic(type);
        mocked.when(() -> type.getMethod("getInstance").invoke(null)).thenReturn(instance);
        if (type == ItemManager.class) {
            mocked.when(() -> ItemManager.destroyItem(any(), any(), any(), any()))
                    .thenCallRealMethod();
        }
        return mocked;
    }

    private List<String> reads() {
        return calls(false);
    }

    private List<String> writes() {
        return calls(true);
    }

    private List<String> persistenceWrites() {
        return writes().stream()
                .filter(call -> call.startsWith("PlayerPersistenceManager."))
                .toList();
    }

    private List<String> calls(boolean writes) {
        return stores.values().stream()
                .flatMap(store -> mockingDetails(store).getInvocations().stream())
                .map(Invocation::getMethod)
                .filter(method -> !method.getName().equals(NO_ACCESS))
                .filter(method -> WRITES.stream().anyMatch(method.getName()::startsWith) == writes)
                .map(method -> method.getDeclaringClass().getSimpleName() + "." + method.getName())
                .toList();
    }
}
