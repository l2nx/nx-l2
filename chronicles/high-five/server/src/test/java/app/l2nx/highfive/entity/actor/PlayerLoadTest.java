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

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.data.holders.SellBuffHolder;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.SummonEffectTable;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.actor.holders.player.Shortcut;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PetInventory;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.managers.AccountVariablesManager;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.managers.RebirthManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.functions.FuncAdd;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterHenna;
import app.l2nx.highfive.repository.character.model.CharacterInstanceTime;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import app.l2nx.highfive.repository.character.model.CharacterRecipe;
import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.CharacterTeleportBookmark;
import app.l2nx.highfive.repository.character.model.CharacterTransmog;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlayPartyMember;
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
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.invocation.Invocation;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerLoadTest {
    private static final byte MAX_LEVEL = 86;
    private static final List<Class<?>> STORES = List.of(
            PlayerPersistenceManager.class,
            ItemManager.class,
            CharacterRelationsManager.class,
            RebirthManager.class,
            PremiumManager.class,
            SevenSigns.class);
    private static final List<Class<?>> STATIC_DATA = List.of(
            CharInfoTable.class,
            Hero.class,
            CursedWeaponsManager.class,
            InstanceManager.class,
            SkillTreeData.class,
            TerritoryWarManager.class,
            ScriptManager.class,
            SevenSignsFestival.class);
    private static final long EFFECTS_SAVED_AT = 9_000_000_000L;
    private static final List<String> WRITES = List.of("save", "delete", "update", "store", "replace", "insert");

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final Map<Class<?>, Object> stores = new LinkedHashMap<>();
    private final UUID characterId = EntityIds.next();
    private final UUID friendId = EntityIds.next();
    private final UUID adenaId = EntityIds.next();
    private final UUID accountId = EntityIds.next();
    private final SkillData skills = mock(SkillData.class);
    private final HennaData hennas = mock(HennaData.class);

    @Nested
    class Load {
        @Test
        void load_shouldBuildThePlayerFromTheRows_withoutAReadOfItsOwn() {
            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(StoredCharacter.WorldEntry.builder()
                        .questStates(List.of())
                        .questVariables(List.of())
                        .transmogItemIds(List.of())
                        .build()));
                return List.of(
                        player.getInventory().getAdena(), player.getFriendList(), player.getStoredWorldEntry() != null);
            });

            assertThat(actual)
                    .containsExactly(500L, Set.of(registry.findHandle(friendId).orElseThrow()), true);
            assertThat(reads()).as("reads of the build").isEmpty();
        }

        @Test
        void load_shouldKeepThePetItemsWithTheMaster_asItemsItsSaveHolds() {
            final UUID foodId = EntityIds.next();
            final StoredCharacter stored = stored(null).toBuilder()
                    .petItems(List.of(ItemEntity.builder()
                            .id(foodId)
                            .itemTemplateId(Inventory.ADENA_ID)
                            .count(20)
                            .location(ItemLocation.PET)
                            .build()))
                    .build();

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored);
                final Item food = player.containerItems().stream()
                        .filter(item -> item.getItemLocation() == ItemLocation.PET)
                        .findFirst()
                        .orElseThrow();
                return List.of(registry.idOf(food.getObjectId()), food.getHolder() == player.getItemHolding());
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
                return World.findObject(registry.findHandle(adenaId).orElseThrow()) == null;
            });

            assertThat(actual).as("the adena left the world").isTrue();
            assertThat(writes())
                    .as("item writes of the failed build")
                    .noneMatch(call -> call.startsWith("ItemManager."));
        }

        @Test
        void load_shouldLeaveTheAccountVariablesOfTheAccount_whenARestoreStepFails() {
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
            doThrow(failure).when(failing).loaded(any());

            withSlices(List.of(failing), () -> {
                assertThatThrownBy(() -> Player.load(stored(null))).isSameAs(failure);

                assertThat(World.findObject(registry.findHandle(adenaId).orElseThrow()))
                        .isNull();
                assertThat(WorldPartition.loadedGameAccounts().isLoaded(accountId))
                        .isFalse();
                return null;
            });
        }

        @Test
        void load_shouldShareTheAccountVariables_betweenTwoCharactersOfOneAccount() {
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
                        .accountVariables(Map.of("PRIME_POINTS", "100"))
                        .build());
                return List.of(playing.getAccountVariables() == trader.getAccountVariables(), playing.getGamePoints());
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
    class CheckRecoBonusTask {
        @Test
        void checkRecoBonusTask_shouldStartTheHourglassWithTheStoredRow_whenARowIsStored() {
            final List<Integer> actual = inWorld(() -> {
                final Player player = Player.load(withRecommendation(recommendationRow(4, 9, 1_800_000)));
                player.checkRecoBonusTask();
                return List.of(player.getRecomHave(), player.getRecomLeft(), player.getNevitHourglassTime());
            });

            assertThat(actual).containsExactly(4, 9, 1_800);
            assertThat(reads()).as("reads of the world entry").isEmpty();
        }

        @Test
        void checkRecoBonusTask_shouldStartTheHourglassForAnHour_whenNothingIsStored() {
            final int actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                player.checkRecoBonusTask();
                return player.getNevitHourglassTime();
            });

            assertThat(actual).isEqualTo(3_600);
            assertThat(reads()).as("reads of the world entry").isEmpty();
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
                player.addSkill(first, true);
                player.addSkill(enchanted, true);
                player.addSkill(removed, true);
                player.removeSkill(removed);
                return player.skillRows();
            });

            assertThat(actual).containsExactly(skillRow(0, 3, 2));
            assertThat(persistenceWrites()).isEmpty();
        }
    }

    @Nested
    class AddHenna {
        @Test
        void addHenna_shouldKeepTheHennasInTheRowsOfTheClass_withoutAWrite() {
            final Henna henna = mock(Henna.class);
            when(henna.getDyeId()).thenReturn(20);
            when(henna.getDyeItemId()).thenReturn(Inventory.ADENA_ID);
            when(henna.getCancelCount()).thenReturn(1);

            final List<CharacterHenna> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                player.addHenna(henna);
                player.addHenna(henna);
                player.removeHenna(1);
                return player.hennaRows();
            });

            assertThat(actual).containsExactly(hennaRow(0, 2, 20));
            assertThat(persistenceWrites()).isEmpty();
        }
    }

    @Nested
    class RegisterCommonRecipeList {
        @Test
        void registerCommonRecipeList_shouldKeepTheRecipesInTheRows_withoutAWrite() {
            final List<CharacterRecipe> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                player.registerCommonRecipeList(recipe(10));
                player.registerCommonRecipeList(recipe(12));
                player.registerDwarvenRecipeList(recipe(11));
                player.unregisterRecipeList(10);
                return player.recipeRows();
            });

            assertThat(actual)
                    .containsExactlyInAnyOrder(
                            CharacterRecipe.builder()
                                    .id(CharacterRecipe.Key.builder()
                                            .characterId(characterId)
                                            .classIndex(0)
                                            .recipeId(12)
                                            .build())
                                    .dwarven(false)
                                    .build(),
                            CharacterRecipe.builder()
                                    .id(CharacterRecipe.Key.builder()
                                            .characterId(characterId)
                                            .classIndex(0)
                                            .recipeId(11)
                                            .build())
                                    .dwarven(true)
                                    .build());
            assertThat(persistenceWrites()).isEmpty();
        }
    }

    @Nested
    class TeleportBookmarkModify {
        @Test
        void teleportBookmarkModify_shouldKeepTheBookmarksInTheRows_withoutAWrite() {
            final List<List<CharacterTeleportBookmark>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .bookmarks(List.of(bookmarkRow(1, "Gate"), bookmarkRow(2, "Town")))
                        .build());
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                player.teleportBookmarkModify(1, 2, "", "Field");
                final List<CharacterTeleportBookmark> modified = player.bookmarkRows();
                player.teleportBookmarkDelete(1);
                return List.of(modified, player.bookmarkRows());
            });

            assertThat(actual)
                    .containsExactly(
                            List.of(bookmarkRow(1, "Field").toBuilder().icon(2).build(), bookmarkRow(2, "Town")),
                            List.of(bookmarkRow(2, "Town")));
            assertThat(persistenceWrites()).isEmpty();
        }
    }

    @Nested
    class RecommendationRow {
        @Test
        void recommendationRow_shouldBeTheStoredRow_beforeTheWorldEntry() {
            final CharacterRecommendation stored = recommendationRow(4, 9, 1_800_000).toBuilder()
                    .dailyResetOn(LocalDate.of(2026, 1, 5))
                    .build();

            final CharacterRecommendation actual =
                    inWorld(() -> Player.load(withRecommendation(stored)).recommendationRow());

            assertThat(actual).isEqualTo(stored);
        }

        @Test
        void recommendationRow_shouldKeepTheBonusTimeLeft_whenTheHourglassPauses() {
            final CharacterRecommendation actual = inWorld(() -> {
                final Player player = Player.load(withRecommendation(recommendationRow(4, 9, 1_800_000)));
                player.checkRecoBonusTask();
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                player.pauseNevitHourglassTask();
                return player.recommendationRow();
            });

            assertThat(actual).isEqualTo(recommendationRow(4, 9, 1_800_000));
            assertThat(persistenceWrites()).isEmpty();
        }

        @Test
        void recommendationRow_shouldCarryTheDayOfTheDailyReset_onceTheResetMarksIt() {
            final LocalDate day = LocalDate.of(2026, 1, 6);

            final CharacterRecommendation actual = inWorld(() -> {
                final Player player = Player.load(withRecommendation(recommendationRow(4, 9, 1_800_000)));
                player.setRecommendationResetOn(day);
                return player.recommendationRow();
            });

            assertThat(actual.dailyResetOn()).isEqualTo(day);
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
                    assertThat(player.addSubClass(PlayerClass.KNIGHT.getId(), 1))
                            .isTrue();
                    player.modifySubClass(1, PlayerClass.WARRIOR.getId());
                    return player.subclassRows();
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
    class RegisterShortcut {
        @Test
        void registerShortcut_shouldKeepTheShortcutsInTheRows_withoutAWrite() {
            final List<CharacterShortcut> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                player.registerShortcut(new Shortcut(5, 1, ShortcutType.ACTION, 7, -1, 1));
                player.registerShortcut(new Shortcut(6, 1, ShortcutType.ACTION, 8, -1, 1));
                player.deleteShortcut(6, 1);
                return player.shortcutRows();
            });

            assertThat(actual)
                    .containsExactly(CharacterShortcut.builder()
                            .id(CharacterShortcut.Key.builder()
                                    .characterId(characterId)
                                    .classIndex(0)
                                    .page(1)
                                    .slot(5)
                                    .build())
                            .shortcutType(ShortcutType.ACTION)
                            .targetId(7)
                            .build());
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
        void itemReuseRows_shouldCarryTheRunningReusesOfTheItemsHeld() {
            final Item notHeld = mock(Item.class);
            when(notHeld.getObjectId()).thenReturn(Integer.MAX_VALUE);
            when(notHeld.getId()).thenReturn(1061);

            final List<CharacterItemReuse> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                player.addTimeStampItem(player.getInventory().getAdenaInstance(), 60_000);
                player.addTimeStampItem(notHeld, 60_000);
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
                    player.addTimeStamp(skill, 60_000);
                    player.addTimeStampItem(player.getInventory().getAdenaInstance(), 60_000);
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

    @Nested
    @ResourceLock("OfflineTradeConfig")
    class OfflineTradeRows {
        private static final long STARTED_AT = 1_760_000_000_000L;

        private final boolean tradeEnabled = OfflineTradeConfig.OFFLINE_TRADE_ENABLE;

        @AfterEach
        void restoreConfig() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = tradeEnabled;
        }

        // Priced 0: a sell list checks the price against the adena limit, which no test config sets.
        @Test
        void offlineTradeRows_shouldCarryTheSellStore_withTheItemsHeldOnly() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                final Item notHeld = new Item(registry.allocateTransient(), Inventory.ADENA_ID);
                World.addObject(notHeld);
                try {
                    player.getSellList()
                            .addItem(player.getInventory().getAdenaInstance().getObjectId(), 1, 0);
                    player.getSellList().addItem(notHeld.getObjectId(), 1, 0);
                    player.getSellList().setTitle("Adena");
                    player.setPrivateStoreType(PrivateStoreType.SELL);
                    player.setOfflineStartTime(STARTED_AT);
                    return List.of(player.offlineTradeRow(), player.offlineTradeItemRows());
                } finally {
                    World.removeObject(notHeld);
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
                player.setSellingBuffs(true);
                player.addSellingBuff(new SellBuffHolder(1204, 5000));
                player.setPrivateStoreType(PrivateStoreType.PACKAGE_SELL);
                player.setOfflineStartTime(STARTED_AT);
                return List.of(player.offlineTradeRow(), player.offlineTradeItemRows());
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

        @Test
        void offlineTradeRows_shouldBeEmpty_whenTheStoreIsOpenOnline() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                player.setSellingBuffs(true);
                player.addSellingBuff(new SellBuffHolder(1204, 5000));
                player.setPrivateStoreType(PrivateStoreType.PACKAGE_SELL);
                return List.of(player.offlineTradeRow(), player.offlineTradeItemRows());
            });

            assertThat(actual).containsExactly(Optional.empty(), List.of());
        }
    }

    @Nested
    class CharacterRow {
        @Test
        void characterRow_shouldCarryTheMemoryOfThePlayer() {
            final CharacterEntity actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                player.setKarma(5);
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
                            "apprenticeId",
                            "onlineStatus",
                            "lastAccessAt")
                    .isEqualTo(stored(null).character().toBuilder()
                            .karma(5)
                            .onlineStatus(null)
                            .lastAccessAt(null)
                            .build());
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
                    player.setActiveClass(1);
                    final List<CharacterSkillSave> left = player.skillSaveRows();
                    clock.advance(Duration.ofSeconds(60));
                    final List<CharacterSkillSave> later = player.skillSaveRows();
                    player.setActiveClass(0);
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
        private final ComponentKey<String> key = ComponentKey.of(String.class);

        @Test
        void setActiveClass_shouldKeepTheClassItsRowsAndItsComponents_whenTheLastSliceCannotSwitch() {
            final Skill subclassSkill = skill(1177, 5);
            when(skills.getSkill(1177, 5)).thenReturn(subclassSkill);
            when(hennas.getHenna(20)).thenReturn(mock(Henna.class));
            final PlayerLifecycle switching = mock(PlayerLifecycle.class);
            when(switching.switching(any(), eq(1))).thenReturn(List.of(key.with("rows of class 1")));
            final PlayerLifecycle failing = mock(PlayerLifecycle.class);
            when(failing.switching(any(), eq(1))).thenThrow(new IllegalStateException("bad row"));

            withSlices(List.of(switching, failing), () -> {
                final Player player = Player.load(withSubclass(stored(null).toBuilder())
                        .skills(Map.of(1, List.of(skillRow(1, 1177, 5))))
                        .hennas(Map.of(1, List.of(hennaRow(1, 2, 20))))
                        .build());
                key.attach(player, "rows of class 0");
                final List<Object> before = classState(player);

                assertThat(player.setActiveClass(1)).isFalse();

                assertThat(classState(player)).isEqualTo(before);
                assertThat(player.isChangingClass()).isFalse();
                return null;
            });
        }

        private List<Object> classState(Player player) {
            return List.of(
                    player.getClassIndex(),
                    player.getPlayerClass(),
                    player.skillRows(),
                    player.hennaRows(),
                    player.shortcutRows(),
                    key.get(player));
        }

        @Test
        void setActiveClass_shouldTakeTheRowsOfTheNewClassFromMemory_withoutARead() {
            final Skill subclassSkill = skill(1177, 5);
            final Skill subclassEffect = skill(1068, 2);
            final Henna henna = mock(Henna.class);
            when(skills.getSkill(1177, 5)).thenReturn(subclassSkill);
            when(skills.getSkill(1068, 2)).thenReturn(subclassEffect);
            when(hennas.getHenna(20)).thenReturn(henna);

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
                        .hennas(Map.of(1, List.of(hennaRow(1, 2, 20))))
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
                player.setActiveClass(1);
                return List.of(
                        player.getClassIndex(),
                        player.getKnownSkill(1177) == subclassSkill,
                        player.getHenna(2) == henna,
                        player.getShortcut(2, 0).getId());
            });

            assertThat(actual).containsExactly(1, true, true, 3);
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
                player.addSkill(learned, true);
                player.registerShortcut(new Shortcut(5, 1, ShortcutType.ACTION, 7, -1, 1));
                player.setActiveClass(1);
                final boolean leftBehind = player.getKnownSkill(4) == null;
                player.setActiveClass(0);
                return List.of(
                        leftBehind,
                        player.getKnownSkill(3) == baseSkill,
                        player.getKnownSkill(4) == learned,
                        player.getShortcut(5, 1) != null);
            });

            assertThat(actual).containsExactly(true, true, true, true);
            assertThat(reads()).as("reads of the class switches").isEmpty();
        }

        private StoredCharacter.StoredCharacterBuilder withSubclass(StoredCharacter.StoredCharacterBuilder stored) {
            return stored.subclasses(List.of(CharacterSubclass.builder()
                    .id(new CharacterSubclass.Key(characterId, 1))
                    .classId(PlayerClass.KNIGHT.getId())
                    .level(40)
                    .build()));
        }
    }

    @Nested
    class InstanceTimes {
        @Test
        void getInstanceTime_shouldGiveTheLoadedTime_withoutARead_andDropAnExpiredOne() {
            final long reenterAt =
                    WorldLoopExtension.WALL_START.plusSeconds(3_600).toEpochMilli();

            final List<Long> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .instanceTimes(Map.of(
                                80,
                                Instant.ofEpochMilli(reenterAt),
                                81,
                                WorldLoopExtension.WALL_START.minusSeconds(60)))
                        .build());
                final InstanceManager instances = new InstanceManager();
                return List.of(instances.getInstanceTime(player, 80), instances.getInstanceTime(player, 81));
            });

            assertThat(actual).containsExactly(reenterAt, -1L);
        }

        @Test
        void instanceTimeRows_shouldCarryTheTimesOfMemory_withoutTheExpiredOne() {
            final Instant reenterAt = WorldLoopExtension.WALL_START.plusSeconds(3_600);

            final List<CharacterInstanceTime> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .instanceTimes(Map.of(80, reenterAt, 81, WorldLoopExtension.WALL_START.minusSeconds(60)))
                        .build());
                final InstanceManager instances = new InstanceManager();
                instances.setInstanceTime(player, 82, reenterAt.toEpochMilli());
                instances.deleteInstanceTime(player, 80);
                return player.instanceTimeRows();
            });

            assertThat(actual)
                    .containsExactly(CharacterInstanceTime.builder()
                            .id(new CharacterInstanceTime.Key(characterId, 82))
                            .reenterAt(reenterAt)
                            .build());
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
                final List<CharacterSummon> kept = player.summonRows();
                table.removeServitor(player);
                return List.of(kept, player.summonRows());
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

            final List<Object> actual = inWorld(() -> {
                final Player player = Player.load(
                        stored(null).toBuilder().summonSkillSaves(List.of(save)).build());
                final int controlItem = player.getInventory().getAdenaInstance().getObjectId();
                SummonEffectTable.getInstance().addPetEffect(controlItem, buff, new StoredEffect(30_000L, 0));
                player.deleteMe();
                return List.of(
                        Player.load(stored(null)).summonSkillSaveRows(),
                        SummonEffectTable.getInstance().containsPetId(controlItem));
            });

            assertThat(actual).containsExactly(List.of(), false);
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
        void offlinePlaySettingRows_shouldCarryTheAutoUseOfMemory_whileInOfflinePlay() {
            OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = true;

            final List<List<CharacterOfflinePlaySetting>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                player.setAutoPlaying(true);
                player.addAutoSoulShot(1835);
                player.getAutoUseSettings().addAutoSkill(1177);
                player.setOfflinePlay(true);
                final List<CharacterOfflinePlaySetting> offline = player.offlinePlaySettingRows();
                player.setOfflinePlay(false);
                return List.of(offline, player.offlinePlaySettingRows());
            });

            assertThat(actual)
                    .containsExactly(
                            List.of(
                                    new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                                            .characterId(characterId)
                                            .entryType(OfflinePlayEntryType.ACTIVE_SOULSHOT)
                                            .targetId(1835)
                                            .build()),
                                    new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                                            .characterId(characterId)
                                            .entryType(OfflinePlayEntryType.AUTO_SKILL)
                                            .targetId(1177)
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
            when(leader.isAutoPlaying()).thenReturn(true);
            when(leader.getCharacterId()).thenReturn(leaderId);
            final Party party = mock(Party.class);
            when(party.getLeader()).thenReturn(leader);
            when(party.getDistributionType()).thenReturn(PartyDistributionType.RANDOM);

            final List<Optional<CharacterOfflinePlayPartyMember>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                player.setAutoPlaying(true);
                player.setParty(party);
                final Optional<CharacterOfflinePlayPartyMember> inGroup = player.offlinePlayPartyMemberRow();
                player.setParty(null);
                return List.of(inGroup, player.offlinePlayPartyMemberRow());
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
    class QuestRows {
        private final CharacterQuestVariable state = questRow("Q00255_Tutorial", "<state>", "Started");
        private final CharacterQuestVariable cond = questRow("Q00255_Tutorial", "cond", "1");

        @Test
        void questRows_shouldBeTheStoredRows_beforeTheWorldEntry() {
            final List<CharacterQuestVariable> actual =
                    inWorld(() -> Player.load(stored(StoredCharacter.WorldEntry.builder()
                                    .questStates(List.of(state))
                                    .questVariables(List.of(cond))
                                    .build()))
                            .questRows());

            assertThat(actual).containsExactlyInAnyOrder(state, cond);
        }

        @Test
        void questRows_shouldCarryTheStatesAndVariablesOfMemory_withoutAWrite() {
            final Quest quest = mock(Quest.class);
            when(quest.getName()).thenReturn("Q00255_Tutorial");

            final List<CharacterQuestVariable> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                Quest.playerEnter(player, List.of(), List.of());
                final QuestState started = new QuestState(quest, player, State.CREATED);
                started.setState(State.STARTED);
                started.set("cond", 1);
                started.set("memo", "x");
                started.unset("memo");
                return player.questRows();
            });

            assertThat(actual).containsExactlyInAnyOrder(state, cond);
            assertThat(persistenceWrites()).isEmpty();
        }

        @Test
        void questRows_shouldKeepTheRowsOfAQuestNoScriptKnows_whenInvalidQuestDataIsKept() {
            final boolean autodelete = GeneralConfig.AUTODELETE_INVALID_QUEST_DATA;
            GeneralConfig.AUTODELETE_INVALID_QUEST_DATA = false;
            try {
                final List<CharacterQuestVariable> actual = inWorld(() -> {
                    final Player player = Player.load(stored(null));
                    Quest.playerEnter(player, List.of(state), List.of(cond));
                    return player.questRows();
                });

                assertThat(actual).containsExactlyInAnyOrder(state, cond);
            } finally {
                GeneralConfig.AUTODELETE_INVALID_QUEST_DATA = autodelete;
            }
        }

        @Test
        void questRows_shouldDropTheRowsOfAQuestNoScriptKnows_whenInvalidQuestDataIsDeleted() {
            final boolean autodelete = GeneralConfig.AUTODELETE_INVALID_QUEST_DATA;
            GeneralConfig.AUTODELETE_INVALID_QUEST_DATA = true;
            try {
                final List<CharacterQuestVariable> actual = inWorld(() -> {
                    final Player player = Player.load(stored(null));
                    clearInvocations(stores.get(PlayerPersistenceManager.class));
                    Quest.playerEnter(player, List.of(state), List.of(cond));
                    return player.questRows();
                });

                assertThat(actual).isEmpty();
                assertThat(persistenceWrites()).isEmpty();
            } finally {
                GeneralConfig.AUTODELETE_INVALID_QUEST_DATA = autodelete;
            }
        }

        private CharacterQuestVariable questRow(String questName, String name, String content) {
            return CharacterQuestVariable.builder()
                    .id(CharacterQuestVariable.Key.builder()
                            .characterId(characterId)
                            .questName(questName)
                            .name(name)
                            .build())
                    .content(content)
                    .build();
        }
    }

    @Nested
    class VariableRows {
        @Test
        void variableRows_shouldCarryTheVariablesOfMemory_withoutAWrite() {
            final List<CharacterVariable> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .variables(Map.of("OLD", "1", "KEPT", "2"))
                        .build());
                clearInvocations(stores.get(PlayerPersistenceManager.class));
                player.getVariables().set("NEW", 3);
                player.getVariables().remove("OLD");
                return player.variableRows();
            });

            assertThat(actual).containsExactlyInAnyOrder(variableRow("KEPT", "2"), variableRow("NEW", "3"));
            assertThat(persistenceWrites()).isEmpty();
        }

        private CharacterVariable variableRow(String name, String content) {
            return CharacterVariable.builder()
                    .id(new CharacterVariable.Key(characterId, name))
                    .content(content)
                    .build();
        }
    }

    @Nested
    class RelationRows {
        @Test
        void relationRows_shouldCarryTheFriendsAndTheBlockedOfMemory_withoutAWrite() {
            final UUID blockedId = EntityIds.next();

            final List<CharacterRelation> actual = inWorld(() -> {
                final Player player = Player.load(stored(null));
                BlockList.addToBlockList(player, registry.handleOf(blockedId));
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
            assertThat(writes()).noneMatch(call -> call.startsWith("CharacterRelationsManager."));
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
                player.getContactList().add("Added");
                player.getContactList().remove("Gone");
                return player.contactRows();
            });

            assertThat(actual)
                    .containsExactly(new CharacterContact(CharacterContact.Key.builder()
                            .characterId(characterId)
                            .contactCharacterId(addedId)
                            .build()));
            assertThat(writes()).noneMatch(call -> call.startsWith("CharacterRelationsManager."));
        }

        @Test
        void forgetCharacter_shouldDropTheDeletedCharacterFromTheFriendsTheBlockedAndTheContacts() {
            final List<List<?>> actual = inWorld(() -> {
                final Player player = Player.load(stored(null).toBuilder()
                        .contacts(Map.of(friendId, "Friend"))
                        .build());
                final int friend = registry.findHandle(friendId).orElseThrow();
                BlockList.addToBlockList(player, friend);

                player.forgetCharacter(friend, friendId);

                return List.of(player.relationRows(), player.contactRows());
            });

            assertThat(actual).containsExactly(List.of(), List.of());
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
                player.updatePremiumItem(1, 4);
                player.deletePremiumItem(2);
                return player.premiumItemRows();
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
                player.setRebirthSkillIds(List.of(3, 4));
                return player.rebirthRow();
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
            assertThat(inWorld(() -> Player.load(stored(null)).rebirthRow())).isEmpty();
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
                final Object loaded = player.premiumRow();
                player.setPremiumEndsAt(null);
                return List.of(loaded, player.premiumRow());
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
                player.unlockTransmog(6379);
                return player.transmogRows();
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
                        loaded.setOnlineStatus(true, false);
                        loaded.setOnlineTime(0);
                        loaded.addStatFunc(new FuncAdd(Stat.MAX_HP, 2, this, 1_000, null));
                        loaded.setCurrentHp(1);
                        loaded.getStatus().startHpMpRegeneration();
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

        private static List<Object> saveRows(Player player) {
            return List.of(player.characterRow(), player.skillSaveRows(), player.recommendationRow());
        }
    }

    @Nested
    class StartNevitHourglassTask {
        @Test
        void startNevitHourglassTask_shouldTakeTheBonusTimeLeftFromMemory_withoutARead() {
            final int actual = inWorld(() -> {
                final Player player = Player.load(withRecommendation(recommendationRow(4, 9, 1_800_000)));
                player.checkRecoBonusTask();
                player.pauseNevitHourglassTask();
                stores.values().forEach(Mockito::clearInvocations);
                player.startNevitHourglassTask();
                return player.getNevitHourglassTime();
            });

            assertThat(actual).isEqualTo(1_800);
            assertThat(reads()).as("reads of the hourglass restart").isEmpty();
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

    private CharacterHenna hennaRow(int classIndex, int slot, int hennaId) {
        return CharacterHenna.builder()
                .id(CharacterHenna.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .slot(slot)
                        .build())
                .hennaId(hennaId)
                .build();
    }

    private CharacterTeleportBookmark bookmarkRow(int bookmarkId, String name) {
        return CharacterTeleportBookmark.builder()
                .id(new CharacterTeleportBookmark.Key(characterId, bookmarkId))
                .icon(1)
                .name(name)
                .build();
    }

    private CharacterRecommendation recommendationRow(int received, int leftToGive, long bonusTimeLeftMs) {
        return CharacterRecommendation.builder()
                .characterId(characterId)
                .received(received)
                .leftToGive(leftToGive)
                .bonusTimeLeftMs(bonusTimeLeftMs)
                .build();
    }

    private StoredCharacter withRecommendation(CharacterRecommendation recommendation) {
        return stored(StoredCharacter.WorldEntry.builder()
                .recommendation(recommendation)
                .build());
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
                .macros(List.of())
                .shortcuts(Map.of())
                .hennas(Map.of())
                .bookmarks(List.of())
                .recipes(List.of())
                .recipeShop(List.of())
                .premiumItems(List.of())
                .petItems(List.of())
                .itemReuses(List.of())
                .friends(List.of(friendId))
                .blocked(List.of())
                .contacts(Map.of())
                .variables(Map.of())
                .accountVariables(Map.of())
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .instanceTimes(Map.of())
                .offlineTradeItems(List.of())
                .bbsFavorites(List.of())
                .offlinePlaySettings(List.of())
                .worldEntry(withRows(
                        worldEntry == null
                                ? StoredCharacter.WorldEntry.builder().build()
                                : worldEntry))
                .build();
    }

    private static StoredCharacter.WorldEntry withRows(StoredCharacter.WorldEntry worldEntry) {
        return worldEntry.toBuilder()
                .questStates(worldEntry.questStates() == null ? List.of() : worldEntry.questStates())
                .questVariables(worldEntry.questVariables() == null ? List.of() : worldEntry.questVariables())
                .transmogItemIds(worldEntry.transmogItemIds() == null ? List.of() : worldEntry.transmogItemIds())
                .build();
    }

    private <T> T withSlices(List<PlayerLifecycle> slices, Supplier<T> body) {
        final PlayerLifecycles bound = new PlayerLifecycles(slices);
        try (MockedStatic<PlayerLifecycles> lifecycles = mockStatic(PlayerLifecycles.class)) {
            lifecycles.when(PlayerLifecycles::current).thenReturn(bound);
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
        singletons.put(HennaData.class, hennas);
        singletons.put(ChatService.class, mock(ChatService.class));
        singletons.put(
                AccountVariablesManager.class,
                new AccountVariablesManager(
                        mock(JdbcAggregateOperations.class),
                        mock(AccountVariableRepository.class),
                        mock(BackgroundQueries.class)));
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

    private static RecipeList recipe(int id) {
        final RecipeList recipe = mock(RecipeList.class);
        when(recipe.getId()).thenReturn(id);
        return recipe;
    }

    private List<String> calls(boolean writes) {
        return stores.values().stream()
                .flatMap(store -> mockingDetails(store).getInvocations().stream())
                .map(Invocation::getMethod)
                .filter(method -> WRITES.stream().anyMatch(method.getName()::startsWith) == writes)
                .map(method -> method.getDeclaringClass().getSimpleName() + "." + method.getName())
                .toList();
    }
}
