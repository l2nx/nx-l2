/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.JdbcValueTransactions;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.OfflinePlaySettingWriter;
import app.l2nx.highfive.character.repository.OfflineTradeItemWriter;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.freight.FreightOutcome;
import app.l2nx.highfive.freight.WorldFreight;
import app.l2nx.highfive.henna.model.DrawnHennas;
import app.l2nx.highfive.henna.repository.CharacterHenna;
import app.l2nx.highfive.henna.repository.CharacterHennaRepository;
import app.l2nx.highfive.henna.repository.HennaTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.KeptPetItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.repository.ItemRowRepository;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.variables.ItemVariables;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.playerclass.HeldClasses;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.recipe.repository.CharacterRecipe;
import app.l2nx.highfive.recipe.repository.CharacterRecipeRepository;
import app.l2nx.highfive.recipe.repository.RecipeBookTable;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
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
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.repository.item.ItemAugmentationRepository;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemVariable;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlayPartyMember;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import app.l2nx.highfive.repository.offline.model.OfflinePlayEntryType;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.repository.social.model.CharacterContact;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.shortcut.repository.CharacterMacroRepository;
import app.l2nx.highfive.shortcut.repository.MacroTable;
import app.l2nx.highfive.teleport.Bookmarks;
import app.l2nx.highfive.teleport.model.SavedBookmarks;
import app.l2nx.highfive.teleport.repository.BookmarkTable;
import app.l2nx.highfive.teleport.repository.CharacterTeleportBookmark;
import app.l2nx.highfive.teleport.repository.CharacterTeleportBookmarkRepository;
import app.l2nx.highfive.teleport.view.Bookmark;
import app.l2nx.highfive.trade.StoreTestObjects;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.vitality.model.Recommendation;
import app.l2nx.highfive.vitality.repository.CharacterRecommendation;
import app.l2nx.highfive.vitality.repository.CharacterRecommendationRepository;
import app.l2nx.highfive.vitality.repository.RecommendationTable;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("OfflineTradeConfig")
class CharacterAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final PlatformTransactionManager JDBC_TRANSACTIONS = new DataSourceTransactionManager(DATA_SOURCE);

    private final CharacterRepository characterRows = new CharacterRepository(JDBC, registry, DATA.template());
    private final CharacterSubclassRepository subclassRows = DATA.repository(CharacterSubclassRepository.class);
    private final CharacterSkillRepository skillRows = DATA.repository(CharacterSkillRepository.class);
    private final CharacterSkillSaveRepository skillSaveRows = DATA.repository(CharacterSkillSaveRepository.class);
    private final CharacterHennaRepository hennaRows = DATA.repository(CharacterHennaRepository.class);
    private final CharacterMacroRepository macroRows = DATA.repository(CharacterMacroRepository.class);
    private final MacroTable macroTable = new MacroTable(macroRows);
    private final CharacterRecipeRepository recipeRows = DATA.repository(CharacterRecipeRepository.class);
    private final CharacterTeleportBookmarkRepository bookmarkRows =
            DATA.repository(CharacterTeleportBookmarkRepository.class);
    private final CharacterRecommendationRepository recommendationRows =
            DATA.repository(CharacterRecommendationRepository.class);
    private final CharacterVariableRepository variableRows = DATA.repository(CharacterVariableRepository.class);
    private final CharacterContactRepository contactRows = DATA.repository(CharacterContactRepository.class);
    private final CharacterRelationRepository relationRows = DATA.repository(CharacterRelationRepository.class);
    private final CharacterPremiumItemRepository premiumItemRows =
            DATA.repository(CharacterPremiumItemRepository.class);
    private final CharacterPremiumRepository premiumRows = DATA.repository(CharacterPremiumRepository.class);
    private final CharacterRebirthRepository rebirthRows = DATA.repository(CharacterRebirthRepository.class);
    private final CharacterTransmogRepository transmogRows = DATA.repository(CharacterTransmogRepository.class);
    private final CharacterSummonRepository summonRows = DATA.repository(CharacterSummonRepository.class);
    private final SummonSkillSaveRepository summonSaveRows = DATA.repository(SummonSkillSaveRepository.class);
    private final CharacterOfflinePlayPartyMemberRepository partyMemberRows =
            DATA.repository(CharacterOfflinePlayPartyMemberRepository.class);
    private final CharacterOfflinePlaySettingRepository settingRows =
            DATA.repository(CharacterOfflinePlaySettingRepository.class);
    private final CharacterShortcutRepository shortcutRows = DATA.repository(CharacterShortcutRepository.class);
    private final CharacterItemReuseRepository itemReuseRows = DATA.repository(CharacterItemReuseRepository.class);
    private final OfflineTradeRepository tradeRows = DATA.repository(OfflineTradeRepository.class);
    private final OfflineTradeItemRepository tradeItemRows = DATA.repository(OfflineTradeItemRepository.class);
    private final ItemRepository itemRows = new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            DATA.template(),
            new PetRepository(JDBC, registry));
    private final CharacterParts parts = parts();
    private final Player player = mock(Player.class);
    private final ItemHolding holding = new ItemHolding(() -> null, _ -> {});
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private final boolean offlineTradeEnabled = OfflineTradeConfig.OFFLINE_TRADE_ENABLE;

    @BeforeEach
    void enableOfflineTrade() {
        OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;
    }

    @AfterEach
    void restoreOfflineTrade() {
        OfflineTradeConfig.OFFLINE_TRADE_ENABLE = offlineTradeEnabled;
    }

    @BeforeEach
    void heldItems() {
        new IdManager(registry);
        when(player.getItemHolding()).thenReturn(holding);
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of());
            Shortcuts.load(player, Map.of());
        });
    }

    private CharacterParts parts(PlayerTable<?, ?>... tables) {
        return new CharacterParts(
                DATA.template(),
                characterRows,
                subclassRows,
                skillRows,
                skillSaveRows,
                List.of(tables),
                variableRows,
                contactRows,
                relationRows,
                premiumItemRows,
                premiumRows,
                rebirthRows,
                transmogRows,
                summonRows,
                summonSaveRows,
                partyMemberRows,
                settingRows,
                new OfflinePlaySettingWriter(DATA.template(), JDBC),
                shortcutRows,
                itemReuseRows,
                tradeRows,
                tradeItemRows,
                new OfflineTradeItemWriter(DATA.template(), JDBC),
                itemRows,
                registry);
    }

    @Nested
    class LastSave {
        // The logout save is held up; memory changes meanwhile, so the whole row is saved once more after it.
        @Test
        void storeAndDelete_shouldKeepWhatWasTakenFromThePlayerDuringTheirLastSave() {
            final UUID characterId = insertCharacter();
            final int handle = registry.handleOf(characterId);
            JDBC.sql("UPDATE characters SET access_level = 100, clan_id = ? WHERE id = ?")
                    .params(insertClan(), characterId)
                    .update();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final int[] karma = {1};
            when(player.getObjectId()).thenReturn(handle);
            when(player.isOnline()).thenReturn(true);
            when(player.characterRow())
                    .thenAnswer(_ -> loaded.toBuilder().karma(karma[0]).build());
            final Queue<Runnable> writes = new ArrayDeque<>();
            WorldLoopExtension.installWriteBehind(
                    new AggregateWriter(JDBC_TEMPLATE, JDBC_TRANSACTIONS, writes::add, new SimpleMeterRegistry()));
            final PlayerPersistenceManager persistence = new PlayerPersistenceManager(
                    characterRows,
                    skillSaveRows,
                    mock(Reentries.class),
                    itemRows,
                    mock(WorldMail.class),
                    new IdManager(registry),
                    new TransactionTemplate(JDBC_TRANSACTIONS),
                    new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
                    new CharInfoTable(characterRows),
                    List.of());

            WorldLoopExtension.runInPass(() -> {
                WorldPartition.writeBehind()
                        .register(parts.aggregate(storedCharacter(characterId, loaded, List.of()), player));
                WorldPartition.loadedCharacters().loaded(characterId, player);
                WorldPartition.loadedCharacters().entered(characterId, player);
                Disconnection.of(player).storeAndDelete();

                persistence.applyToCharacter(handle, _ -> {}, _ -> characterRows.updateAccessLevel(handle, 0));
                persistence.applyToCharacter(handle, _ -> {}, _ -> characterRows.removeFromClan(handle, NOW, null));
                karma[0] = 2;
            });
            int saves = 0;
            for (int pass = 0; pass < 10; pass++) {
                if (!writes.isEmpty()) {
                    writes.poll().run();
                    saves++;
                }
                WorldLoopExtension.passAfter(Duration.ZERO);
            }

            final CharacterEntity actual = characterRows.findById(characterId).orElseThrow();
            assertThat(List.of(saves, actual.karma()))
                    .as("saves, and the karma of the last one")
                    .containsExactly(2, 2);
            assertThat(actual)
                    .extracting(
                            CharacterEntity::accessLevel,
                            CharacterEntity::clanId,
                            CharacterEntity::clanJoinPenaltyEndsAt)
                    .containsExactly(0, null, NOW);
        }
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheRowsOfMemory(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final CharacterEntity character = loaded.toBuilder()
                    .karma(7)
                    .x(100)
                    .clanJoinPenaltyEndsAt(NOW.plusSeconds(60))
                    .onlineStatus(OnlineStatus.DETACHED)
                    .lastAccessAt(NOW.plusSeconds(5))
                    .build();
            final List<CharacterSubclass> subclasses = List.of(CharacterSubclass.builder()
                    .id(new CharacterSubclass.Key(characterId, 1))
                    .classId(88)
                    .exp(10)
                    .sp(5)
                    .level(41)
                    .build());
            final List<CharacterSkill> skills = List.of(CharacterSkill.builder()
                    .id(CharacterSkill.Key.builder()
                            .characterId(characterId)
                            .classIndex(1)
                            .skillId(3)
                            .build())
                    .skillLevel(2)
                    .build());
            final List<CharacterSkillSave> saves = List.of(CharacterSkillSave.builder()
                    .id(CharacterSkillSave.Key.builder()
                            .characterId(characterId)
                            .classIndex(0)
                            .skillId(1068)
                            .skillLevel(2)
                            .build())
                    .restoreType(SkillRestoreType.REUSE)
                    .reuseDelayMs(60_000)
                    .reuseEndsAt(NOW.plusSeconds(60))
                    .buffOrder(1)
                    .build());
            final List<CharacterHenna> hennas = List.of(CharacterHenna.builder()
                    .id(CharacterHenna.Key.builder()
                            .characterId(characterId)
                            .classIndex(0)
                            .slot(1)
                            .build())
                    .hennaId(20)
                    .build());
            final List<CharacterRecipe> recipes = List.of(CharacterRecipe.builder()
                    .id(CharacterRecipe.Key.builder()
                            .characterId(characterId)
                            .classIndex(1)
                            .recipeId(11)
                            .build())
                    .dwarven(true)
                    .build());
            final List<CharacterTeleportBookmark> bookmarks = List.of(CharacterTeleportBookmark.builder()
                    .id(new CharacterTeleportBookmark.Key(characterId, 1))
                    .x(1)
                    .y(2)
                    .z(3)
                    .icon(4)
                    .name("Gate")
                    .build());
            final CharacterRecommendation recommendation = CharacterRecommendation.builder()
                    .characterId(characterId)
                    .received(4)
                    .leftToGive(9)
                    .bonusTimeLeftMs(1_800_000)
                    .build();
            when(player.characterRow()).thenReturn(character);
            WorldLoopExtension.runInPass(() -> HeldClasses.give(player, subclasses));
            when(player.skillSaveRows()).thenReturn(saves);
            final WriteBehind writeBehind = new WriteBehind(
                    new AggregateWriter(
                            JDBC_TEMPLATE,
                            new DataSourceTransactionManager(DATA_SOURCE),
                            Runnable::run,
                            new SimpleMeterRegistry()),
                    new InFlightAggregates(),
                    loop,
                    WorldLoopExtension.NO_WINDOW,
                    WorldLoopExtension.IN_ONE_PASS,
                    new SimpleMeterRegistry());
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of());

            WorldLoopExtension.runInPass(() -> {
                when(player.getCharacterId()).thenReturn(characterId);
                final DrawnHennas drawn = new DrawnHennas();
                drawn.of(0)[0] = 20;
                DrawnHennas.KEY.attach(player, drawn);
                final Recommendation held = new Recommendation();
                held.setReceived(4);
                held.setLeftToGive(9);
                held.setBonusMillisLeft(1_800_000);
                Recommendation.KEY.attach(player, held);
                LearnedSkills.load(
                        player,
                        skills.stream()
                                .collect(Collectors.groupingBy(row -> row.id().classIndex())));
                RecipeBook.KEY.attach(player, new RecipeBook(List.of(), Map.of(1, List.of(11))));
                new Macros(macroTable).loaded(player, SavedRows.NONE);
                Bookmarks.startWith(player, 3);
                SavedBookmarks.KEY.get(player).getById().put(1, new Bookmark(1, 1, 2, 3, 4, null, "Gate"));
                writeBehind.register(parts(
                                new HennaTable(hennaRows),
                                new RecommendationTable(recommendationRows),
                                new BookmarkTable(bookmarkRows),
                                new RecipeBookTable(recipeRows),
                                macroTable)
                        .aggregate(stored, player));
                Macros.put(player, new Macro(1000, 2, "Heal", "Heals", "HL", List.of()));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(characterRows.findById(characterId)).contains(character);
            assertThat(subclassRows.findAllByCharacterId(characterId)).isEqualTo(subclasses);
            assertThat(skillRows.findAllByCharacterId(characterId)).isEqualTo(skills);
            assertThat(skillSaveRows.findAllByCharacterId(characterId)).isEqualTo(saves);
            assertThat(hennaRows.findAllByCharacterId(characterId)).isEqualTo(hennas);
            assertThat(macroRows.findAllByCharacterId(characterId))
                    .containsExactlyElementsOf(WorldLoopExtension.callInPass(() -> macroTable.rows(player)));
            assertThat(recipeRows.findAllByCharacterId(characterId)).isEqualTo(recipes);
            assertThat(bookmarkRows.findAllByCharacterId(characterId)).isEqualTo(bookmarks);
            assertThat(recommendationRows.findById(characterId)).contains(recommendation);
        }

        @Test
        void save_shouldCommit_whenTwoSubclassesSwapClasses(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final List<CharacterSubclass> stored = List.of(subclass(characterId, 1, 88), subclass(characterId, 2, 90));
            DATA.template().insertAll(stored);
            final List<CharacterSubclass> swapped = List.of(subclass(characterId, 1, 90), subclass(characterId, 2, 88));
            when(player.characterRow()).thenReturn(loaded);
            when(player.getCharacterId()).thenReturn(characterId);
            WorldLoopExtension.runInPass(() -> HeldClasses.give(player, swapped));
            final WriteBehind writeBehind = writeBehind(loop);

            WorldLoopExtension.runInPass(() -> {
                writeBehind.register(parts.aggregate(storedCharacter(characterId, loaded, stored), player));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(subclassRows.findAllByCharacterId(characterId)).containsExactlyInAnyOrderElementsOf(swapped);
        }

        @Test
        void save_shouldWriteTheQuestsVariablesRelationsPremiumRebirthInstancesAndServitorsOfMemory(Loop loop) {
            final boolean premiumEnabled = PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED;
            final boolean premiumAccountWide = PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM;
            final boolean transmogEnabled = TransmogConfig.ENABLE_TRANSMOG;
            final boolean transmogShared = TransmogConfig.TRANSMOG_SHARE_ACCOUNT;
            PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED = true;
            PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = false;
            TransmogConfig.ENABLE_TRANSMOG = true;
            TransmogConfig.TRANSMOG_SHARE_ACCOUNT = false;
            try {
                final UUID characterId = insertCharacter();
                final UUID otherId = insertCharacter();
                final CharacterEntity loaded =
                        characterRows.findById(characterId).orElseThrow();
                final List<CharacterVariable> variables = List.of(CharacterVariable.builder()
                        .id(new CharacterVariable.Key(characterId, "UI_KEY_MAPPING"))
                        .content("1,2")
                        .build());
                final List<CharacterContact> contacts = List.of(new CharacterContact(CharacterContact.Key.builder()
                        .characterId(characterId)
                        .contactCharacterId(otherId)
                        .build()));
                final List<CharacterRelation> relations = List.of(new CharacterRelation(CharacterRelation.Key.builder()
                        .characterId(characterId)
                        .targetCharacterId(otherId)
                        .relation(RelationType.FRIEND)
                        .build()));
                final List<CharacterPremiumItem> premiumItems = List.of(CharacterPremiumItem.builder()
                        .id(new CharacterPremiumItem.Key(characterId, 1))
                        .itemTemplateId(57)
                        .count(10)
                        .senderName("Shop")
                        .build());
                final CharacterPremium premium = new CharacterPremium(characterId, NOW.plusSeconds(3_600));
                final CharacterRebirth rebirth = CharacterRebirth.builder()
                        .characterId(characterId)
                        .rebirthCount(1)
                        .selectedSkillIds(List.of(3, 4))
                        .build();
                final List<CharacterTransmog> transmogs =
                        List.of(new CharacterTransmog(new CharacterTransmog.Key(characterId, 6379)));
                final List<CharacterSummon> summons = List.of(CharacterSummon.builder()
                        .id(new CharacterSummon.Key(characterId, 1129))
                        .currentHp(300)
                        .currentMp(100)
                        .lifeRemainingMs(60_000)
                        .build());
                final List<CharacterSummonSkillSave> summonSaves = List.of(CharacterSummonSkillSave.builder()
                        .id(CharacterSummonSkillSave.Key.builder()
                                .characterId(characterId)
                                .classIndex(0)
                                .summonSkillId(1129)
                                .skillId(1068)
                                .skillLevel(1)
                                .build())
                        .remainingMs(30_000L)
                        .tickPhaseMs(500)
                        .buffIndex(1)
                        .build());
                when(player.characterRow()).thenReturn(loaded);
                when(player.variableRows()).thenReturn(variables);
                when(player.contactRows()).thenReturn(contacts);
                when(player.relationRows()).thenReturn(relations);
                when(player.premiumItemRows()).thenReturn(premiumItems);
                when(player.premiumRow()).thenReturn(Optional.of(premium));
                when(player.rebirthRow()).thenReturn(Optional.of(rebirth));
                when(player.transmogRows()).thenReturn(transmogs);
                when(player.summonRows()).thenReturn(summons);
                when(player.summonSkillSaveRows()).thenReturn(summonSaves);
                final WriteBehind writeBehind = writeBehind(loop);

                WorldLoopExtension.runInPass(() -> {
                    writeBehind.register(parts.aggregate(storedCharacter(characterId, loaded, List.of()), player));
                    writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
                });
                WorldLoopExtension.passAfter(Duration.ZERO);

                assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
                assertThat(variableRows.findAllByCharacterId(characterId)).isEqualTo(variables);
                assertThat(contactRows.findAllByCharacterId(characterId)).isEqualTo(contacts);
                assertThat(relationRows.findAllByCharacterId(characterId)).isEqualTo(relations);
                assertThat(premiumItemRows.findAllByCharacterId(characterId)).isEqualTo(premiumItems);
                assertThat(premiumRows.findById(characterId)).contains(premium);
                assertThat(rebirthRows.findById(characterId)).contains(rebirth);
                assertThat(transmogRows.findAllByCharacterId(characterId)).isEqualTo(transmogs);
                assertThat(summonRows.findAllByCharacterId(characterId)).isEqualTo(summons);
                assertThat(summonSaveRows.findAllByCharacterId(characterId)).isEqualTo(summonSaves);
            } finally {
                PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED = premiumEnabled;
                PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = premiumAccountWide;
                TransmogConfig.ENABLE_TRANSMOG = transmogEnabled;
                TransmogConfig.TRANSMOG_SHARE_ACCOUNT = transmogShared;
            }
        }
    }

    @Nested
    class OfflinePlay {
        @Test
        void save_shouldWriteTheOfflinePlaySettingsOfMemory_andDeleteASavedRowWithoutTarget(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final CharacterOfflinePlaySetting skill = setting(characterId, OfflinePlayEntryType.AUTO_SKILL, 1177);
            final CharacterOfflinePlaySetting potions =
                    setting(characterId, OfflinePlayEntryType.CUSTOM_AUTO_POTION_SYSTEM, null);
            final CharacterOfflinePlaySetting soulshot =
                    setting(characterId, OfflinePlayEntryType.ACTIVE_SOULSHOT, 1835);
            DATA.template().insertAll(List.of(skill, potions));
            when(player.characterRow()).thenReturn(loaded);
            when(player.offlinePlaySettingRows()).thenReturn(List.of(skill, soulshot));
            final WriteBehind writeBehind = writeBehind(loop);
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .offlinePlaySettings(List.of(skill, potions))
                    .build();

            WorldLoopExtension.runInPass(() -> {
                writeBehind.register(parts.aggregate(stored, player));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(settingRows.findAllByCharacterId(characterId)).containsExactly(skill, soulshot);
        }

        @Test
        void save_shouldWriteTheOfflinePlayGroupOfMemory(Loop loop) {
            final UUID characterId = insertCharacter();
            final UUID leaderId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final CharacterOfflinePlayPartyMember member = CharacterOfflinePlayPartyMember.builder()
                    .characterId(characterId)
                    .leaderCharacterId(leaderId)
                    .distributionType(PartyDistributionType.BY_TURN)
                    .build();
            when(player.characterRow()).thenReturn(loaded);
            when(player.offlinePlayPartyMemberRow()).thenReturn(Optional.of(member));
            final WriteBehind writeBehind = writeBehind(loop);

            WorldLoopExtension.runInPass(() -> {
                writeBehind.register(parts.aggregate(storedCharacter(characterId, loaded, List.of()), player));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(partyMemberRows.findById(characterId)).contains(member);
        }
    }

    @Nested
    class ItemReferences {
        @Test
        void save_shouldWriteTheShortcutsAndItemReusesOfMemory_andDeleteTheSavedShortcutGone(Loop loop) {
            final UUID characterId = insertCharacter();
            final UUID itemId = insertItem(characterId, 1060, 5);
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final CharacterShortcut gone = CharacterShortcut.builder()
                    .id(CharacterShortcut.Key.builder()
                            .characterId(characterId)
                            .classIndex(1)
                            .page(0)
                            .slot(2)
                            .build())
                    .shortcutType(ShortcutType.SKILL)
                    .targetId(1177)
                    .skillLevel(5)
                    .build();
            DATA.template().insert(gone);
            final CharacterShortcut itemShortcut = CharacterShortcut.builder()
                    .id(CharacterShortcut.Key.builder()
                            .characterId(characterId)
                            .classIndex(0)
                            .page(1)
                            .slot(3)
                            .build())
                    .shortcutType(ShortcutType.ITEM)
                    .itemId(itemId)
                    .build();
            final CharacterItemReuse reuse = CharacterItemReuse.builder()
                    .id(CharacterItemReuse.Key.builder()
                            .characterId(characterId)
                            .itemId(itemId)
                            .build())
                    .itemTemplateId(1060)
                    .reuseDelayMs(60_000)
                    .reuseEndsAt(NOW.plusSeconds(60))
                    .build();
            when(player.characterRow()).thenReturn(loaded);
            final PlayerInventory bag = mock(PlayerInventory.class);
            when(player.getInventory()).thenReturn(bag);
            when(player.getCharacterId()).thenReturn(characterId);
            final Item item = mock(Item.class);
            when(item.getPersistentId()).thenReturn(itemId);
            when(bag.getItemIncludingPending(registry.handleOf(itemId))).thenReturn(item);
            when(player.itemReuseRows()).thenReturn(List.of(reuse));
            final WriteBehind writeBehind = writeBehind(loop);
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .shortcuts(Map.of(1, List.of(gone)))
                    .build();

            WorldLoopExtension.runInPass(() -> {
                Shortcuts.load(player, Map.of(0, List.of(itemShortcut)));
                writeBehind.register(parts.aggregate(stored, player));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(shortcutRows.findAllByCharacterId(characterId)).containsExactly(itemShortcut);
            assertThat(itemReuseRows.findAllByCharacterId(characterId)).containsExactly(reuse);
        }

        /** A mail takes the whole stack: its row goes, and the database lets the shortcut go with it. */
        @Test
        void save_shouldStoreTheShortcutPutWhereTheOneOfAMailedItemWas(Loop loop) {
            final UUID characterId = insertCharacter();
            final UUID itemId = insertItem(characterId, 1060, 5);
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final CharacterShortcut.Key place = CharacterShortcut.Key.builder()
                    .characterId(characterId)
                    .classIndex(0)
                    .page(1)
                    .slot(3)
                    .build();
            final CharacterShortcut ofTheItem = CharacterShortcut.builder()
                    .id(place)
                    .shortcutType(ShortcutType.ITEM)
                    .itemId(itemId)
                    .build();
            final CharacterShortcut placed = CharacterShortcut.builder()
                    .id(place)
                    .shortcutType(ShortcutType.SKILL)
                    .targetId(1177)
                    .skillLevel(5)
                    .build();
            final CharacterShortcut other =
                    placed.toBuilder().id(place.toBuilder().slot(4).build()).build();
            DATA.template().insertAll(List.of(ofTheItem, other));
            when(player.characterRow()).thenReturn(loaded);
            when(player.getCharacterId()).thenReturn(characterId);
            final WriteBehind writeBehind = writeBehind(loop);
            final CharacterAggregate aggregate = parts.aggregate(
                    storedCharacter(characterId, loaded, List.of()).toBuilder()
                            .shortcuts(Map.of(0, List.of(ofTheItem, other)))
                            .build(),
                    player);
            JDBC.sql("DELETE FROM items WHERE id = ?").param(itemId).update();

            WorldLoopExtension.runInPass(() -> {
                writeBehind.register(aggregate);
                aggregate.itemsCommittedElsewhere(Map.of(), Set.of(itemId));
                Shortcuts.load(player, Map.of(0, List.of(placed, other)));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(shortcutRows.findAllByCharacterId(characterId)).containsExactlyInAnyOrder(placed, other);
        }
    }

    @Nested
    class LostRows {
        @Test
        void save_shouldFail_whenARowToUpdateIsGone_andWriteItWithTheNextOne(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterVariable now = CharacterVariable.builder()
                    .id(new CharacterVariable.Key(characterId, "visits"))
                    .content("2")
                    .build();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            when(player.characterRow()).thenReturn(loaded);
            when(player.variableRows()).thenReturn(List.of(now));
            final WriteBehind writeBehind = writeBehind(loop);
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .variables(Map.of("visits", "1"))
                    .build();
            WorldLoopExtension.runInPass(() -> writeBehind.register(parts.aggregate(stored, player)));

            for (int i = 0; i < 2; i++) {
                WorldLoopExtension.runInPass(
                        () -> writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add));
                WorldLoopExtension.passAfter(Duration.ZERO);
            }

            assertThat(outcomes)
                    .extracting(outcome -> outcome.getClass().getSimpleName())
                    .containsExactly("Failed", "Committed");
            assertThat(variableRows.findAllByCharacterId(characterId)).containsExactly(now);
        }
    }

    @Nested
    class Items {
        private static final EtcItem SWORD = new EtcItem(new StatSet(Map.of("item_id", 1060, "name", "Sword")));

        @Test
        void save_shouldInsertTheHeldItemWithItsChildren_andHandTheVersionToTheLiveItem(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final Item sword = held(characterId);
            when(player.containerItems()).thenReturn(List.of(sword));

            save(loop, characterId, loaded, List.of());

            final UUID swordId = WorldLoopExtension.callInPass(() -> sword.getPersistentId());
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(DATA.template().findById(swordId, ItemEntity.class))
                    .isEqualTo(ItemEntity.builder()
                            .id(swordId)
                            .ownerId(characterId)
                            .itemTemplateId(1060)
                            .count(1)
                            .location(ItemLocation.INVENTORY)
                            .locationSlot(0)
                            .version(1)
                            .augmentation(new ItemAugmentation(101))
                            .elementals(Set.of(new ItemElemental(Elementals.FIRE, 30)))
                            .variables(Set.of(ItemVariable.builder()
                                    .name(ItemVariables.TRANSMOG_ID)
                                    .content("6379")
                                    .build()))
                            .build());
            assertThat(WorldLoopExtension.callInPass(sword::getVersion)).isOne();
        }

        @Test
        void save_shouldWriteThePetOfAControlItemWithItsSkillSaves(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final Item collar = held(characterId);
            final PetEntity pet = PetEntity.builder()
                    .name("Rex")
                    .level(55)
                    .currentHp(900)
                    .currentMp(300)
                    .exp(1000)
                    .sp(20)
                    .fed(80)
                    .effectsSavedAtGameMs(9_000_000_000L)
                    .diedAt(NOW)
                    .skillSaves(List.of(
                            PetSkillSave.builder()
                                    .skillId(1068)
                                    .skillLevel(3)
                                    .endsAtGameMs(9_000_052_700L)
                                    .tickOriginGameMs(9_000_000_000L)
                                    .build(),
                            PetSkillSave.builder()
                                    .skillId(1204)
                                    .skillLevel(2)
                                    .tickOriginGameMs(8_999_999_600L)
                                    .build()))
                    .build();
            WorldLoopExtension.runInPass(() -> collar.setPet(pet));
            when(player.containerItems()).thenReturn(List.of(collar));

            save(loop, characterId, loaded, List.of());

            final UUID collarId = WorldLoopExtension.callInPass(() -> collar.getPersistentId());
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(DATA.template().findById(collarId, ItemEntity.class).pet())
                    .isEqualTo(pet);
        }

        @Test
        void save_shouldWriteTheItemsOfAPet_whenAStepOfItsExitFailed(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final Item carried = held(characterId);
            WorldLoopExtension.runInPass(() -> KeptPetItems.keep(player, List.of(carried)));
            when(player.containerItems()).thenAnswer(_ -> KeptPetItems.of(player));
            final Pet pet = mock(Pet.class);
            doCallRealMethod().when(pet).setSpawned(anyBoolean());
            doCallRealMethod().when(pet).isSpawned();
            doCallRealMethod().when(pet).decayMe();
            doCallRealMethod().when(pet).unSummon(any());
            doThrow(new IllegalStateException("the pet's row")).when(pet).storeMe();
            when(pet.getOwner()).thenReturn(player);
            when(pet.getAI()).thenReturn(mock(CreatureAI.class));
            setField(pet, "owner", player);
            setField(pet, "status", mock(CreatureStatus.class));
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any(WorldObject.class))).thenReturn(mock(ZoneRegion.class));

            try (MockedStatic<ZoneManager> manager = mockStatic(ZoneManager.class)) {
                manager.when(ZoneManager::getInstance).thenReturn(zones);
                WorldLoopExtension.runInPass(() -> {
                    carried.setItemLocation(ItemLocation.PET);
                    carried.setCustomType1(7);
                    final PetInventory inventory = new PetInventory(pet);
                    inventory.restore();
                    setField(pet, "inventory", inventory);
                    pet.setSpawned(true);
                    assertThatThrownBy(() -> pet.unSummon(player)).hasMessage("the pet's row");
                    assertThat(pet.isSpawned()).as("the pet is in the world").isFalse();
                });
            }
            save(loop, characterId, loaded, List.of());

            final UUID carriedId = WorldLoopExtension.callInPass(() -> carried.getPersistentId());
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(DATA.template().findById(carriedId, ItemEntity.class))
                    .extracting(ItemEntity::ownerId, ItemEntity::location, ItemEntity::customType1)
                    .containsExactly(characterId, ItemLocation.PET, 7);
        }

        @Test
        void save_shouldDeleteTheRowWithItsChildren_whenTheHeldItemWasDestroyed(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final Item sword = held(characterId);
            final UUID swordId = WorldLoopExtension.callInPass(() -> sword.getPersistentId());
            itemRows.save(WorldLoopExtension.callInPass(() -> sword.toEntity(swordId, characterId)));
            final ItemEntity stored = ItemEntity.builder()
                    .id(swordId)
                    .ownerId(characterId)
                    .itemTemplateId(1060)
                    .count(1)
                    .location(ItemLocation.INVENTORY)
                    .locationSlot(0)
                    .version(1)
                    .augmentation(new ItemAugmentation(101))
                    .elementals(Set.of(new ItemElemental(Elementals.FIRE, 30)))
                    .variables(Set.of(ItemVariable.builder()
                            .name(ItemVariables.TRANSMOG_ID)
                            .content("6379")
                            .build()))
                    .build();
            WorldLoopExtension.runInPass(() -> holding.destroyed(sword));

            save(loop, characterId, loaded, List.of(stored));

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(DATA.template().findById(swordId, ItemEntity.class)).isNull();
            assertThat(JDBC.sql("SELECT count(*) FROM item_variables WHERE item_id = ?")
                            .param(swordId)
                            .query(Long.class)
                            .single())
                    .isZero();
        }

        @Test
        void save_shouldFail_whenAMailMovedTheRow_andWriteMemoryUnderTheStoredVersionNext(Loop loop) {
            final UUID characterId = insertCharacter();
            final Item sword = held(characterId);
            final List<ItemEntity> inventory = stored(characterId, sword);
            WorldLoopExtension.runInPass(() -> sword.setCustomType1(5));
            JDBC.sql("UPDATE items SET version = version + 1 WHERE id = ?")
                    .param(inventory.getFirst().id())
                    .update();
            final WriteBehind writeBehind = register(loop, characterId, inventory, JDBC_TRANSACTIONS);

            saveTwice(writeBehind, characterId);

            assertThat(outcomes)
                    .extracting(outcome -> outcome.getClass().getSimpleName())
                    .containsExactly("Failed", "Committed");
            final ItemEntity actual =
                    DATA.template().findById(inventory.getFirst().id(), ItemEntity.class);
            assertThat(actual.customType1()).isEqualTo(5);
            assertThat(actual.version()).isEqualTo(3);
            assertThat(WorldLoopExtension.callInPass(sword::getVersion)).isEqualTo(3);
        }

        @Test
        void save_shouldAdoptTheStoredVersion_whenTheCommitWasNotAcknowledged(Loop loop) {
            final UUID characterId = insertCharacter();
            final Item sword = held(characterId);
            final List<ItemEntity> inventory = stored(characterId, sword);
            WorldLoopExtension.runInPass(() -> sword.setCustomType1(5));
            final WriteBehind writeBehind = register(loop, characterId, inventory, new LostAcknowledgement());

            saveTwice(writeBehind, characterId);

            assertThat(outcomes)
                    .extracting(outcome -> outcome.getClass().getSimpleName())
                    .containsExactly("Failed", "Committed");
            final ItemEntity actual =
                    DATA.template().findById(inventory.getFirst().id(), ItemEntity.class);
            assertThat(actual.customType1()).isEqualTo(5);
            assertThat(WorldLoopExtension.callInPass(sword::getVersion)).isEqualTo(actual.version());
        }

        private List<ItemEntity> stored(UUID characterId, Item item) {
            final UUID itemId = WorldLoopExtension.callInPass(() -> item.getPersistentId());
            final ItemEntity saved =
                    itemRows.save(WorldLoopExtension.callInPass(() -> item.toEntity(itemId, characterId)));
            WorldLoopExtension.runInPass(() -> item.setVersion(saved.version()));
            when(player.containerItems()).thenReturn(List.of(item));
            return itemRows.findOwned(characterId, Set.of(ItemLocation.INVENTORY, ItemLocation.PAPERDOLL));
        }

        private WriteBehind register(
                Loop loop, UUID characterId, List<ItemEntity> inventory, PlatformTransactionManager transactions) {
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            when(player.characterRow()).thenReturn(loaded);
            final WriteBehind writeBehind = writeBehind(loop, transactions);
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .inventory(inventory)
                    .build();
            WorldLoopExtension.runInPass(() -> writeBehind.register(parts.aggregate(stored, player)));
            return writeBehind;
        }

        private void saveTwice(WriteBehind writeBehind, UUID characterId) {
            for (int i = 0; i < 2; i++) {
                WorldLoopExtension.runInPass(
                        () -> writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add));
                WorldLoopExtension.passAfter(Duration.ZERO);
            }
        }

        private Item held(UUID characterId) {
            try (MockedStatic<OptionData> options = mockStatic(OptionData.class)) {
                options.when(OptionData::getInstance).thenReturn(mock(OptionData.class));
                return WorldLoopExtension.callInPass(() -> {
                    final Item item = new Item(registry.allocateTransient(), SWORD);
                    item.setOwnerId(registry.handleOf(characterId));
                    item.setItemLocation(ItemLocation.INVENTORY);
                    item.setAugmentation(new Augmentation(101));
                    item.setElementAttr(Elementals.FIRE, 30);
                    item.setTransmogId(6379);
                    item.setHolder(holding);
                    return item;
                });
            }
        }

        private void save(Loop loop, UUID characterId, CharacterEntity loaded, List<ItemEntity> inventory) {
            when(player.characterRow()).thenReturn(loaded);
            final WriteBehind writeBehind = writeBehind(loop);
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .inventory(inventory)
                    .build();

            WorldLoopExtension.runInPass(() -> {
                writeBehind.register(parts.aggregate(stored, player));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
        }
    }

    @Nested
    class OfflineTrades {
        @Test
        void save_shouldWriteTheStoreOfMemory_matchingTheItemRowsOfATemplateByTheirKey(Loop loop) {
            final UUID characterId = insertCharacter();
            final OfflineTrade trade = new OfflineTrade(characterId, NOW, PrivateStoreType.BUY, "Mats");
            final OfflineTradeItem stem = buy(characterId, 1864, 5, 1);
            final OfflineTradeItem thread = buy(characterId, 1868, 2, 2);
            DATA.template().insert(trade);
            DATA.template().insertAll(List.of(stem, thread));
            final OfflineTradeItem stemLeft = stem.toBuilder().itemCount(3).build();
            final OfflineTradeItem leather = buy(characterId, 1882, 1, 2);
            WorldLoopExtension.runInPass(() -> StoreTestObjects.leaveOpen(player, trade, List.of(stemLeft, leather)));

            save(loop, characterId, trade, List.of(stem, thread));

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(tradeRows.findById(characterId)).contains(trade);
            assertThat(tradeItemRows.findAllByCharacterId(characterId)).containsExactly(stemLeft, leather);
        }

        @Test
        void save_shouldDeleteTheStore_whenTheTraderClosedIt(Loop loop) {
            final UUID characterId = insertCharacter();
            final OfflineTrade trade = new OfflineTrade(characterId, NOW, PrivateStoreType.BUY, null);
            final OfflineTradeItem stem = buy(characterId, 1864, 5, 1);
            DATA.template().insert(trade);
            DATA.template().insert(stem);

            save(loop, characterId, trade, List.of(stem));

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(tradeRows.findById(characterId)).isEmpty();
            assertThat(tradeItemRows.findAllByCharacterId(characterId)).isEmpty();
        }

        @Test
        void save_shouldFail_whenTheRowOfAListedItemIsGone(Loop loop) {
            final UUID characterId = insertCharacter();
            final OfflineTrade trade = new OfflineTrade(characterId, NOW, PrivateStoreType.BUY, null);
            final OfflineTradeItem stem = buy(characterId, 1864, 5, 1);
            DATA.template().insert(trade);
            final OfflineTradeItem stemLeft = stem.toBuilder().itemCount(3).build();
            WorldLoopExtension.runInPass(() -> StoreTestObjects.leaveOpen(player, trade, List.of(stemLeft)));

            save(loop, characterId, trade, List.of(stem));

            assertThat(outcomes)
                    .extracting(outcome -> outcome.getClass().getSimpleName())
                    .containsExactly("Failed");
        }

        private void save(Loop loop, UUID characterId, OfflineTrade trade, List<OfflineTradeItem> items) {
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            when(player.characterRow()).thenReturn(loaded);
            final WriteBehind writeBehind = writeBehind(loop);
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .offlineTrade(trade)
                    .offlineTradeItems(items)
                    .build();

            WorldLoopExtension.runInPass(() -> {
                writeBehind.register(parts.aggregate(stored, player));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
        }

        private static OfflineTradeItem buy(UUID characterId, int itemTemplateId, long count, int sortOrder) {
            return OfflineTradeItem.builder()
                    .id(OfflineTradeItem.Key.builder()
                            .characterId(characterId)
                            .itemId(null)
                            .targetId(itemTemplateId)
                            .build())
                    .itemCount(count)
                    .price(9)
                    .sortOrder(sortOrder)
                    .build();
        }
    }

    /** Adena moved inside the character is not saved yet when a freight pays its fee from the same stack. */
    @Nested
    @ResourceLock("PlayerConfig")
    class FreightOfUnsavedItems {
        private static final long FEE = 10;
        private static final EtcItem SWORD = new EtcItem(new StatSet(Map.of("item_id", 1060, "name", "Sword")));
        private static final EtcItem ADENA =
                new EtcItem(new StatSet(Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true)));

        private final UUID characterId = insertCharacter();
        private final UUID receiverId = insertCharacter();
        private final PlayerInventory inventory = new PlayerInventory(player);
        private final List<Item> warehouse = new ArrayList<>();
        private final Queue<Runnable> executor = new ArrayDeque<>();
        private final List<Long> adenaAfterEachCommit = new ArrayList<>();
        private final List<FreightOutcome> told = new ArrayList<>();
        private MockedStatic<ItemData> itemData;
        private long maxAdena;
        private int freightSlots;
        private WorldFreight freight;

        @BeforeEach
        void setUp() throws ReflectiveOperationException {
            maxAdena = PlayerConfig.MAX_ADENA;
            freightSlots = PlayerConfig.ALT_FREIGHT_SLOTS;
            PlayerConfig.MAX_ADENA = 1_000_000;
            PlayerConfig.ALT_FREIGHT_SLOTS = 200;
            final ItemData templates = mock(ItemData.class);
            when(templates.getTemplate(SWORD.getId())).thenReturn(SWORD);
            when(templates.getTemplate(ADENA.getId())).thenReturn(ADENA);
            itemData = mockStatic(ItemData.class);
            itemData.when(ItemData::getInstance).thenReturn(templates);
            new ItemManager(itemRows, registry, mock(WorldMail.class), mock(BackgroundQueries.class));

            final Field field = Player.class.getDeclaredField("inventory");
            field.setAccessible(true);
            field.set(player, inventory);
            when(player.getObjectId()).thenReturn(WorldLoopExtension.callInPass(() -> registry.handleOf(characterId)));
            when(player.getCharacterId()).thenReturn(characterId);
            when(player.getInventory()).thenReturn(inventory);
            when(player.getItemHolding()).thenReturn(holding);
            when(player.containerItems()).thenAnswer(call -> {
                final List<Item> items = new ArrayList<>(warehouse);
                inventory.collectItemsIncludingPending(items, item -> true);
                return items;
            });
            WorldLoopExtension.installWriteBehind(
                    new AggregateWriter(JDBC_TEMPLATE, JDBC_TRANSACTIONS, this::queue, new SimpleMeterRegistry()));
            final ItemRowRepository rows = new ItemRowRepository(
                    JDBC,
                    itemRows,
                    new ItemAugmentationRepository(JDBC, registry),
                    new ItemElementalRepository(JDBC, JDBC_TEMPLATE, registry),
                    new PetRepository(JDBC, registry));
            freight = new WorldFreight(
                    registry,
                    new ItemReservations(registry),
                    rows,
                    new ValueTransactionSubmitter(
                            new JdbcValueTransactions(
                                    JDBC_TEMPLATE,
                                    JDBC_TRANSACTIONS,
                                    this::queue,
                                    Clock.systemUTC(),
                                    new SimpleMeterRegistry()),
                            mock(TaskScheduler.class),
                            WorldLoopExtension.callInPass(WorldPartition::writeBehind)),
                    mock(BackgroundQueries.class));
        }

        @AfterEach
        void tearDown() {
            WorldLoopExtension.runInPass(() -> World.removeObject(player));
            itemData.close();
            PlayerConfig.MAX_ADENA = maxAdena;
            PlayerConfig.ALT_FREIGHT_SLOTS = freightSlots;
        }

        @ParameterizedTest(name = "bag {0} to {2}, warehouse {1} to {3}")
        @CsvSource({"100, 0, 60, 40", "60, 40, 90, 10"})
        void send_shouldKeepBothEndsOfAnUnsavedMove_inEveryStateACrashCanLeave(
                long storedBag, long storedWarehouse, long bag, long inWarehouse) {
            final Item adena = hold(storedBag, storedWarehouse);
            move(adena, bag, inWarehouse);

            send();
            WorldLoopExtension.settle(executor);

            assertThat(told).containsExactly(FreightOutcome.SENT);
            assertThat(adenaAfterEachCommit)
                    .as("adena stored after the save and after the freight")
                    .containsExactly(100L, 100L - FEE);
        }

        @Test
        void send_shouldLeaveAPickUpDuringItsSaveToTheNextSave() {
            final Item adena = hold(100, 0);
            move(adena, 60, 40);

            send();
            WorldLoopExtension.runInPass(() -> adena.setCount(adena.getCount() + 5));
            WorldLoopExtension.settle(executor);

            assertThat(adenaAfterEachCommit).containsExactly(100L, 100L - FEE);
            assertThat(WorldLoopExtension.callInPass(adena::getCount)).isEqualTo(60 + 5 - FEE);

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.writeBehind().save(characterId, CommitMode.SYNCHRONOUS, outcomes::add));
            WorldLoopExtension.settle(executor);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(storedAdena()).isEqualTo(100 + 5 - FEE);
        }

        private void queue(Runnable work) {
            executor.add(() -> {
                work.run();
                adenaAfterEachCommit.add(storedAdena());
            });
        }

        private long storedAdena() {
            return JDBC.sql("SELECT sum(count) FROM items WHERE owner_id = ? AND item_template_id = ?")
                    .param(characterId)
                    .param(ADENA.getId())
                    .query(Long.class)
                    .single();
        }

        /** The state both memory and the database hold. */
        private Item hold(long bag, long inWarehouse) {
            final Item adena = WorldLoopExtension.callInPass(() -> item(ADENA, bag));
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            when(player.characterRow()).thenReturn(loaded);
            WorldLoopExtension.runInPass(() -> {
                World.addObject(player);
                inventory.addItem(ItemProcessType.NONE, item(SWORD, 1), null, null);
                inventory.addItem(ItemProcessType.NONE, adena, null, null);
                if (inWarehouse > 0) {
                    warehouse.add(stored(inWarehouse(item(ADENA, inWarehouse))));
                }
                inventory.getItems().forEach(this::stored);
                WorldPartition.writeBehind()
                        .register(parts.aggregate(
                                storedCharacter(characterId, loaded, List.of()).toBuilder()
                                        .inventory(itemRows.findOwned(characterId, Set.of(ItemLocation.INVENTORY)))
                                        .warehouse(itemRows.findOwned(characterId, Set.of(ItemLocation.WAREHOUSE)))
                                        .build(),
                                player));
            });
            return adena;
        }

        private void move(Item adena, long bag, long inWarehouse) {
            WorldLoopExtension.runInPass(() -> {
                adena.setCount(bag);
                if (warehouse.isEmpty()) {
                    warehouse.add(inWarehouse(item(ADENA, inWarehouse)));
                } else {
                    warehouse.getFirst().setCount(inWarehouse);
                }
            });
        }

        private void send() {
            WorldLoopExtension.runInPass(() -> freight.send(
                    player,
                    registry.handleOf(receiverId),
                    List.of(new ItemHolder(
                            inventory.getItemByItemId(SWORD.getId()).getObjectId(), 1)),
                    FEE,
                    told::add));
        }

        private Item item(EtcItem template, long count) {
            final Item item = new Item(registry.allocateTransient(), template);
            item.setCount(count);
            LiveItems.add(item);
            return item;
        }

        private Item inWarehouse(Item item) {
            item.setOwnerId(registry.handleOf(characterId));
            item.setItemLocation(ItemLocation.WAREHOUSE);
            item.setHolder(holding);
            return item;
        }

        private Item stored(Item item) {
            final UUID itemId = item.getPersistentId();
            item.setVersion(itemRows.save(item.toEntity(itemId, characterId)).version());
            return item;
        }
    }

    private static CharacterOfflinePlaySetting setting(
            UUID characterId, OfflinePlayEntryType entryType, Integer targetId) {
        return new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                .characterId(characterId)
                .entryType(entryType)
                .targetId(targetId)
                .build());
    }

    private static CharacterSubclass subclass(UUID characterId, int classIndex, int classId) {
        return CharacterSubclass.builder()
                .id(new CharacterSubclass.Key(characterId, classIndex))
                .classId(classId)
                .exp(0)
                .sp(0)
                .level(40)
                .build();
    }

    private static WriteBehind writeBehind(Loop loop) {
        return writeBehind(loop, JDBC_TRANSACTIONS);
    }

    private static WriteBehind writeBehind(Loop loop, PlatformTransactionManager transactions) {
        return new WriteBehind(
                new AggregateWriter(JDBC_TEMPLATE, transactions, Runnable::run, new SimpleMeterRegistry()),
                new InFlightAggregates(),
                loop,
                WorldLoopExtension.NO_WINDOW,
                WorldLoopExtension.IN_ONE_PASS,
                new SimpleMeterRegistry());
    }

    private static StoredCharacter storedCharacter(
            UUID characterId, CharacterEntity character, List<CharacterSubclass> subclasses) {
        return StoredCharacter.builder()
                .characterId(characterId)
                .character(character)
                .subclasses(subclasses)
                .inventory(List.of())
                .warehouse(List.of())
                .freight(List.of())
                .skills(Map.of())
                .skillSaves(Map.of())
                .ofSlices(SavedRows.NONE)
                .premiumItems(List.of())
                .petItems(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .variables(Map.of())
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .offlinePlaySettings(List.of())
                .shortcuts(Map.of())
                .itemReuses(List.of())
                .offlineTradeItems(List.of())
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .transmogItemIds(List.of())
                        .build())
                .build();
    }

    private static final class LostAcknowledgement extends DataSourceTransactionManager {
        private boolean lost;

        private LostAcknowledgement() {
            super(DATA_SOURCE);
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            super.doCommit(status);
            if (!lost) {
                lost = true;
                throw new TransactionSystemException("The acknowledgement of the commit was lost");
            }
        }
    }
}
