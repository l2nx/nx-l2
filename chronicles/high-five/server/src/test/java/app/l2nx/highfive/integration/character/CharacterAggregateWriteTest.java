/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.OfflinePlaySettingWriter;
import app.l2nx.highfive.character.repository.OfflineTradeItemWriter;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.Macro;
import app.l2nx.highfive.entity.actor.holders.player.MacroList;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.henna.model.DrawnHennas;
import app.l2nx.highfive.henna.repository.CharacterHenna;
import app.l2nx.highfive.henna.repository.CharacterHennaRepository;
import app.l2nx.highfive.henna.repository.HennaTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.BbsFavoriteManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.variables.ItemVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterMacroRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterQuestRepository;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeShopRepository;
import app.l2nx.highfive.repository.character.CharacterRecommendationRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTeleportBookmarkRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterInstanceTime;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import app.l2nx.highfive.repository.character.model.CharacterRecipe;
import app.l2nx.highfive.repository.character.model.CharacterRecipeShopItem;
import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.CharacterTeleportBookmark;
import app.l2nx.highfive.repository.character.model.CharacterTransmog;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.repository.forum.BbsFavoriteRepository;
import app.l2nx.highfive.repository.forum.model.BbsFavorite;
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
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharacterAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final PlatformTransactionManager JDBC_TRANSACTIONS = new DataSourceTransactionManager(DATA_SOURCE);

    private final CharacterRepository characterRows = new CharacterRepository(JDBC, registry, DATA.template());
    private final CharacterSubclassRepository subclassRows = DATA.repository(CharacterSubclassRepository.class);
    private final CharacterSkillRepository skillRows = DATA.repository(CharacterSkillRepository.class);
    private final CharacterSkillSaveRepository skillSaveRows = DATA.repository(CharacterSkillSaveRepository.class);
    private final CharacterHennaRepository hennaRows = DATA.repository(CharacterHennaRepository.class);
    private final CharacterMacroRepository macroRows = DATA.repository(CharacterMacroRepository.class);
    private final CharacterRecipeRepository recipeRows = DATA.repository(CharacterRecipeRepository.class);
    private final CharacterRecipeShopRepository recipeShopRows = DATA.repository(CharacterRecipeShopRepository.class);
    private final CharacterTeleportBookmarkRepository bookmarkRows =
            DATA.repository(CharacterTeleportBookmarkRepository.class);
    private final CharacterRecommendationRepository recommendationRows =
            DATA.repository(CharacterRecommendationRepository.class);
    private final CharacterQuestRepository questRows = DATA.repository(CharacterQuestRepository.class);
    private final CharacterVariableRepository variableRows = DATA.repository(CharacterVariableRepository.class);
    private final CharacterContactRepository contactRows = DATA.repository(CharacterContactRepository.class);
    private final CharacterRelationRepository relationRows = DATA.repository(CharacterRelationRepository.class);
    private final CharacterPremiumItemRepository premiumItemRows =
            DATA.repository(CharacterPremiumItemRepository.class);
    private final CharacterPremiumRepository premiumRows = DATA.repository(CharacterPremiumRepository.class);
    private final CharacterRebirthRepository rebirthRows = DATA.repository(CharacterRebirthRepository.class);
    private final CharacterTransmogRepository transmogRows = DATA.repository(CharacterTransmogRepository.class);
    private final CharacterInstanceTimeRepository instanceTimeRows =
            DATA.repository(CharacterInstanceTimeRepository.class);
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
    private final ItemRepository itemRows =
            new ItemRepository(JDBC, registry, DATA.template(), new PetRepository(JDBC, registry));
    private final BbsFavoriteRepository favoriteRows = DATA.repository(BbsFavoriteRepository.class);
    private final CharacterParts parts = parts();
    private final Player player = mock(Player.class);
    private final MacroList macros = new MacroList(player);
    private final ItemHolding holding = new ItemHolding(() -> null);
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    @BeforeEach
    void heldItems() {
        new IdManager(registry);
        when(player.getItemHolding()).thenReturn(holding);
    }

    private CharacterParts parts(PlayerTable<?, ?>... tables) {
        return new CharacterParts(
                DATA.template(),
                characterRows,
                subclassRows,
                skillRows,
                skillSaveRows,
                List.of(tables),
                macroRows,
                recipeRows,
                recipeShopRows,
                bookmarkRows,
                recommendationRows,
                questRows,
                variableRows,
                contactRows,
                relationRows,
                premiumItemRows,
                premiumRows,
                rebirthRows,
                transmogRows,
                instanceTimeRows,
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
                favoriteRows,
                itemRows,
                registry);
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
                    .onlineStatus(null)
                    .lastAccessAt(null)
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
            final List<CharacterRecipeShopItem> shop = List.of(CharacterRecipeShopItem.builder()
                    .id(new CharacterRecipeShopItem.Key(characterId, 11))
                    .price(1_000)
                    .sortOrder(1)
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
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(character);
            when(player.subclassRows()).thenReturn(subclasses);
            when(player.skillRows()).thenReturn(skills);
            when(player.skillSaveRows()).thenReturn(saves);
            when(player.recipeRows()).thenReturn(recipes);
            when(player.recipeShopRows()).thenReturn(shop);
            when(player.bookmarkRows()).thenReturn(bookmarks);
            when(player.recommendationRow()).thenReturn(recommendation);
            final WriteBehind writeBehind = new WriteBehind(
                    new AggregateWriter(
                            JDBC_TEMPLATE,
                            new DataSourceTransactionManager(DATA_SOURCE),
                            Runnable::run,
                            new SimpleMeterRegistry()),
                    new InFlightAggregates(),
                    loop,
                    WorldLoopExtension.NO_WINDOW,
                    new SimpleMeterRegistry());
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of());

            WorldLoopExtension.runInPass(() -> {
                when(player.getCharacterId()).thenReturn(characterId);
                final DrawnHennas drawn = new DrawnHennas();
                drawn.of(0)[0] = 20;
                DrawnHennas.KEY.attach(player, drawn);
                writeBehind.register(parts(new HennaTable(hennaRows)).aggregate(stored, player));
                macros.registerMacro(new Macro(1000, 2, "Heal", "Heals", "HL", List.of()));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(characterRows.findById(characterId))
                    .contains(character.toBuilder()
                            .onlineStatus(loaded.onlineStatus())
                            .lastAccessAt(loaded.lastAccessAt())
                            .build());
            assertThat(subclassRows.findAllByCharacterId(characterId)).isEqualTo(subclasses);
            assertThat(skillRows.findAllByCharacterId(characterId)).isEqualTo(skills);
            assertThat(skillSaveRows.findAllByCharacterId(characterId)).isEqualTo(saves);
            assertThat(hennaRows.findAllByCharacterId(characterId)).isEqualTo(hennas);
            assertThat(macroRows.findAllByCharacterId(characterId))
                    .containsExactlyElementsOf(WorldLoopExtension.callInPass(() -> macros.rows(characterId)));
            assertThat(recipeRows.findAllByCharacterId(characterId)).isEqualTo(recipes);
            assertThat(recipeShopRows.findAllByCharacterId(characterId)).isEqualTo(shop);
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
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.subclassRows()).thenReturn(swapped);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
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
                final List<CharacterQuestVariable> quests = List.of(
                        CharacterQuestVariable.builder()
                                .id(CharacterQuestVariable.Key.builder()
                                        .characterId(characterId)
                                        .questName("Q00255_Tutorial")
                                        .name("<state>")
                                        .build())
                                .content("Started")
                                .build(),
                        CharacterQuestVariable.builder()
                                .id(CharacterQuestVariable.Key.builder()
                                        .characterId(characterId)
                                        .questName("Q00255_Tutorial")
                                        .name("cond")
                                        .build())
                                .build());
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
                final List<CharacterInstanceTime> instanceTimes = List.of(CharacterInstanceTime.builder()
                        .id(new CharacterInstanceTime.Key(characterId, 80))
                        .reenterAt(NOW.plusSeconds(3_600))
                        .build());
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
                when(player.getMacros()).thenReturn(macros);
                when(player.characterRow()).thenReturn(loaded);
                when(player.recommendationRow())
                        .thenReturn(CharacterRecommendation.builder()
                                .characterId(characterId)
                                .build());
                when(player.questRows()).thenReturn(quests);
                when(player.variableRows()).thenReturn(variables);
                when(player.contactRows()).thenReturn(contacts);
                when(player.relationRows()).thenReturn(relations);
                when(player.premiumItemRows()).thenReturn(premiumItems);
                when(player.premiumRow()).thenReturn(Optional.of(premium));
                when(player.rebirthRow()).thenReturn(Optional.of(rebirth));
                when(player.transmogRows()).thenReturn(transmogs);
                when(player.instanceTimeRows()).thenReturn(instanceTimes);
                when(player.summonRows()).thenReturn(summons);
                when(player.summonSkillSaveRows()).thenReturn(summonSaves);
                final WriteBehind writeBehind = writeBehind(loop);

                WorldLoopExtension.runInPass(() -> {
                    writeBehind.register(parts.aggregate(storedCharacter(characterId, loaded, List.of()), player));
                    writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
                });
                WorldLoopExtension.passAfter(Duration.ZERO);

                assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
                assertThat(questRows.findAllByCharacterId(characterId)).containsExactlyInAnyOrderElementsOf(quests);
                assertThat(variableRows.findAllByCharacterId(characterId)).isEqualTo(variables);
                assertThat(contactRows.findAllByCharacterId(characterId)).isEqualTo(contacts);
                assertThat(relationRows.findAllByCharacterId(characterId)).isEqualTo(relations);
                assertThat(premiumItemRows.findAllByCharacterId(characterId)).isEqualTo(premiumItems);
                assertThat(premiumRows.findById(characterId)).contains(premium);
                assertThat(rebirthRows.findById(characterId)).contains(rebirth);
                assertThat(transmogRows.findAllByCharacterId(characterId)).isEqualTo(transmogs);
                assertThat(instanceTimeRows.findAllByCharacterId(characterId)).isEqualTo(instanceTimes);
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
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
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
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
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
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
            when(player.shortcutRows()).thenReturn(List.of(itemShortcut));
            when(player.itemReuseRows()).thenReturn(List.of(reuse));
            final WriteBehind writeBehind = writeBehind(loop);
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .shortcuts(Map.of(1, List.of(gone)))
                    .build();

            WorldLoopExtension.runInPass(() -> {
                writeBehind.register(parts.aggregate(stored, player));
                writeBehind.save(characterId, CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(shortcutRows.findAllByCharacterId(characterId)).containsExactly(itemShortcut);
            assertThat(itemReuseRows.findAllByCharacterId(characterId)).containsExactly(reuse);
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

            final UUID swordId = WorldLoopExtension.callInPass(() -> registry.idOf(sword.getObjectId()));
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

            final UUID collarId = WorldLoopExtension.callInPass(() -> registry.idOf(collar.getObjectId()));
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(DATA.template().findById(collarId, ItemEntity.class).pet())
                    .isEqualTo(pet);
        }

        @Test
        void save_shouldDeleteTheRowWithItsChildren_whenTheHeldItemWasDestroyed(Loop loop) {
            final UUID characterId = insertCharacter();
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            final Item sword = held(characterId);
            final UUID swordId = WorldLoopExtension.callInPass(() -> registry.idOf(sword.getObjectId()));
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
            final UUID itemId = WorldLoopExtension.callInPass(() -> registry.idOf(item.getObjectId()));
            final ItemEntity saved =
                    itemRows.save(WorldLoopExtension.callInPass(() -> item.toEntity(itemId, characterId)));
            WorldLoopExtension.runInPass(() -> item.setVersion(saved.version()));
            when(player.containerItems()).thenReturn(List.of(item));
            return itemRows.findOwned(characterId, Set.of(ItemLocation.INVENTORY, ItemLocation.PAPERDOLL));
        }

        private WriteBehind register(
                Loop loop, UUID characterId, List<ItemEntity> inventory, PlatformTransactionManager transactions) {
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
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
                    item.addScript(new ItemVariables(List.of(ItemVariable.builder()
                            .name(ItemVariables.TRANSMOG_ID)
                            .content("6379")
                            .build())));
                    item.setHolder(holding);
                    return item;
                });
            }
        }

        private void save(Loop loop, UUID characterId, CharacterEntity loaded, List<ItemEntity> inventory) {
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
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
            when(player.offlineTradeRow()).thenReturn(Optional.of(trade));
            when(player.offlineTradeItemRows()).thenReturn(List.of(stemLeft, leather));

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

        private void save(Loop loop, UUID characterId, OfflineTrade trade, List<OfflineTradeItem> items) {
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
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

    @Nested
    class BbsFavorites {
        private final BbsFavoriteManager manager = new BbsFavoriteManager(
                DATA.template(), new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
        private final Map<Integer, BbsFavorite> favorites = new HashMap<>();

        private UUID characterId;
        private BbsFavorite home;

        @BeforeEach
        void registerCharacter() {
            WorldLoopExtension.installWriteBehind(
                    new AggregateWriter(JDBC_TEMPLATE, JDBC_TRANSACTIONS, Runnable::run, new SimpleMeterRegistry()));
            characterId = insertCharacter();
            home = DATA.template()
                    .insert(BbsFavorite.builder()
                            .characterId(characterId)
                            .title("Home")
                            .bypass("_bbshome")
                            .addedAt(NOW)
                            .build());
            favorites.put(home.id(), home);
            final CharacterEntity loaded = characterRows.findById(characterId).orElseThrow();
            when(player.getCharacterId()).thenReturn(characterId);
            when(player.getMacros()).thenReturn(macros);
            when(player.characterRow()).thenReturn(loaded);
            when(player.recommendationRow())
                    .thenReturn(CharacterRecommendation.builder()
                            .characterId(characterId)
                            .build());
            when(player.getBbsFavorites()).thenReturn(favorites);
            when(player.bbsFavoriteRows()).thenAnswer(invocation -> List.copyOf(favorites.values()));
            final StoredCharacter stored = storedCharacter(characterId, loaded, List.of()).toBuilder()
                    .bbsFavorites(favoriteRows.findAllByCharacterId(characterId))
                    .build();
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().register(parts.aggregate(stored, player)));
        }

        private void save() {
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.writeBehind().save(characterId, CommitMode.SYNCHRONOUS, outcomes::add));
            WorldLoopExtension.passAfter(Duration.ZERO);
        }

        private void assertStoredAsMemoryHolds() {
            assertThat(favoriteRows.findAllByCharacterId(characterId))
                    .containsExactlyInAnyOrderElementsOf(favorites.values());
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.writeBehind().hasUnsavedChanges(characterId)))
                    .isFalse();
        }

        @Test
        void addFavorite_shouldStoreTheLink_andLeaveNothingUnsaved() {
            final List<String> shown = new ArrayList<>();

            WorldLoopExtension.runInPass(
                    () -> manager.addFavorite(player, "Clan", "_bbsclan", NOW, () -> shown.add("Clan")));
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(shown).containsExactly("Clan");
            assertThat(favorites).hasSize(2);
            assertStoredAsMemoryHolds();
        }

        @Test
        void addFavorite_shouldEndTheCharacterMark_whenTheCharacterLeftMemoryDuringTheInsert() {
            final Deque<Runnable> executor = new ArrayDeque<>();
            final BbsFavoriteManager deferred = new BbsFavoriteManager(
                    DATA.template(), new BackgroundQueries(executor::add, mock(TaskScheduler.class)));
            final List<String> shown = new ArrayList<>();
            WorldLoopExtension.runInPass(
                    () -> deferred.addFavorite(player, "Clan", "_bbsclan", NOW, () -> shown.add("Clan")));
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().unregister(characterId));

            WorldLoopExtension.settle(executor);

            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.inFlightAggregates().isInFlight(characterId)))
                    .as("the character's mark")
                    .isFalse();
            assertThat(shown).isEmpty();
            assertThat(favorites).containsOnlyKeys(home.id());
            assertThat(favoriteRows.findAllByCharacterId(characterId)).hasSize(2);
        }

        @Test
        void addFavorite_shouldStoreTheLink_whenTheSameLinkWasDeletedBeforeTheWindow() {
            WorldLoopExtension.runInPass(() -> {
                manager.deleteFavorite(player, home.id());
                manager.addFavorite(player, "Home again", "_bbshome", NOW.plusSeconds(1), () -> {});
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(favorites.values())
                    .singleElement()
                    .extracting(BbsFavorite::title)
                    .isEqualTo("Home again");
            assertStoredAsMemoryHolds();
        }

        @Test
        void addFavorite_shouldRenameAndMoveUpTheLink_whenItIsBookmarked() {
            WorldLoopExtension.runInPass(
                    () -> manager.addFavorite(player, "Start", "_bbshome", NOW.plusSeconds(1), () -> {}));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(favoriteRows.findAllByCharacterId(characterId))
                    .containsExactly(home.toBuilder()
                            .title("Start")
                            .addedAt(NOW.plusSeconds(1))
                            .build());
            assertStoredAsMemoryHolds();
        }

        @Test
        void deleteFavorite_shouldDeleteTheRowOnTheWindow() {
            WorldLoopExtension.runInPass(() -> manager.deleteFavorite(player, home.id()));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(favoriteRows.findAllByCharacterId(characterId)).isEmpty();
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
                .macros(List.of())
                .recipes(List.of())
                .recipeShop(List.of())
                .bookmarks(List.of())
                .premiumItems(List.of())
                .petItems(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .variables(Map.of())
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .instanceTimes(Map.of())
                .offlinePlaySettings(List.of())
                .shortcuts(Map.of())
                .itemReuses(List.of())
                .offlineTradeItems(List.of())
                .bbsFavorites(List.of())
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .questStates(List.of())
                        .questVariables(List.of())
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
