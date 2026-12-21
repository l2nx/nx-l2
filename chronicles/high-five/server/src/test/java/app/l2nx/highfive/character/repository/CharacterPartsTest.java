/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.RowChanges;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.Macro;
import app.l2nx.highfive.entity.actor.holders.player.MacroList;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterHennaRepository;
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
import app.l2nx.highfive.repository.character.model.CharacterHenna;
import app.l2nx.highfive.repository.character.model.CharacterInstanceTime;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterMacro;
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
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.repository.forum.BbsFavoriteRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlayPartyMember;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import app.l2nx.highfive.repository.offline.model.OfflinePlayEntryType;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.repository.social.model.CharacterContact;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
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
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharacterPartsTest {
    private static final UUID CHARACTER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");
    private static final UUID OTHER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000002");
    private static final UUID ADDED_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000003");
    private static final Instant REENTER_AT = Instant.parse("2027-01-15T09:00:00Z");
    private static final CharacterEntity CHARACTER = CharacterEntity.builder()
            .id(CHARACTER_ID)
            .name("Loaded")
            .karma(0)
            .onlineStatus(OnlineStatus.ONLINE)
            .lastAccessAt(Instant.parse("2027-01-15T08:00:00Z"))
            .build();

    private final Player player = mock(Player.class);
    private final MacroList macros = new MacroList(player);
    private final CharacterParts parts = new CharacterParts(
            mock(JdbcAggregateOperations.class),
            mock(CharacterRepository.class),
            mock(CharacterSubclassRepository.class),
            mock(CharacterSkillRepository.class),
            mock(CharacterSkillSaveRepository.class),
            mock(CharacterHennaRepository.class),
            mock(CharacterMacroRepository.class),
            mock(CharacterRecipeRepository.class),
            mock(CharacterRecipeShopRepository.class),
            mock(CharacterTeleportBookmarkRepository.class),
            mock(CharacterRecommendationRepository.class),
            mock(CharacterQuestRepository.class),
            mock(CharacterVariableRepository.class),
            mock(CharacterContactRepository.class),
            mock(CharacterRelationRepository.class),
            mock(CharacterPremiumItemRepository.class),
            mock(CharacterPremiumRepository.class),
            mock(CharacterRebirthRepository.class),
            mock(CharacterTransmogRepository.class),
            mock(CharacterInstanceTimeRepository.class),
            mock(CharacterSummonRepository.class),
            mock(SummonSkillSaveRepository.class),
            mock(CharacterOfflinePlayPartyMemberRepository.class),
            mock(CharacterOfflinePlaySettingRepository.class),
            mock(OfflinePlaySettingWriter.class),
            mock(CharacterShortcutRepository.class),
            mock(CharacterItemReuseRepository.class),
            mock(OfflineTradeRepository.class),
            mock(OfflineTradeItemRepository.class),
            mock(OfflineTradeItemWriter.class),
            mock(BbsFavoriteRepository.class),
            mock(ItemRepository.class),
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));

    @BeforeEach
    void bindMemory() {
        when(player.getMacros()).thenReturn(macros);
        when(player.characterRow()).thenReturn(memoryOf(CHARACTER));
        when(player.getItemHolding()).thenReturn(new ItemHolding(() -> null));
    }

    private static CharacterEntity memoryOf(CharacterEntity row) {
        return row.toBuilder().onlineStatus(null).lastAccessAt(null).build();
    }

    private static StoredCharacter.StoredCharacterBuilder stored() {
        return StoredCharacter.builder()
                .characterId(CHARACTER_ID)
                .character(CHARACTER)
                .subclasses(List.of())
                .petItems(List.of())
                .inventory(List.of())
                .warehouse(List.of())
                .freight(List.of())
                .skills(Map.of())
                .skillSaves(Map.of())
                .hennas(Map.of())
                .macros(List.of())
                .recipes(List.of())
                .recipeShop(List.of())
                .bookmarks(List.of())
                .premiumItems(List.of())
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
                        .build());
    }

    private RowChanges<?, ?> changes(StoredCharacter stored, String table) {
        final AggregatePart<?, ?> part = parts.aggregate(stored, player).parts().stream()
                .filter(candidate -> candidate.table().equals(table))
                .findFirst()
                .orElseThrow();
        return WorldLoopExtension.callInPass(part::changes);
    }

    @Nested
    class Aggregate {
        @Test
        void aggregate_shouldListTheCharacterRowFirst() {
            final List<String> actual = parts.aggregate(stored().build(), player).parts().stream()
                    .map(AggregatePart::table)
                    .toList();

            assertThat(actual)
                    .startsWith("characters")
                    .contains(
                            "character_subclasses",
                            "character_skills",
                            "character_skill_saves",
                            "character_hennas",
                            "character_macros",
                            "character_recipes",
                            "character_recipe_shop_items",
                            "character_teleport_bookmarks",
                            "character_recommendations",
                            "character_quests",
                            "character_variables",
                            "character_contacts",
                            "character_relations",
                            "character_premium_items",
                            "character_rebirths",
                            "character_instance_times",
                            "character_summons",
                            "character_summon_skill_saves",
                            "character_offline_play_party_members",
                            "character_offline_play_settings",
                            "bbs_favorites");
        }

        // Their rows reference item rows, which other writers still insert and delete.
        @Test
        void aggregate_shouldListThePartsReferencingItems_last() {
            final boolean premium = PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED;
            final boolean accountWide = PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM;
            final boolean transmog = TransmogConfig.ENABLE_TRANSMOG;
            final boolean shared = TransmogConfig.TRANSMOG_SHARE_ACCOUNT;
            PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED = true;
            PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = false;
            TransmogConfig.ENABLE_TRANSMOG = true;
            TransmogConfig.TRANSMOG_SHARE_ACCOUNT = false;
            final List<String> actual;
            try {
                actual = parts.aggregate(stored().build(), player).parts().stream()
                        .map(AggregatePart::table)
                        .toList();
            } finally {
                PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED = premium;
                PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = accountWide;
                TransmogConfig.ENABLE_TRANSMOG = transmog;
                TransmogConfig.TRANSMOG_SHARE_ACCOUNT = shared;
            }

            assertThat(actual)
                    .endsWith(
                            "character_shortcuts",
                            "character_item_reuse_saves",
                            "character_offline_trades",
                            "character_offline_trade_items");
        }
    }

    @Nested
    class Characters {
        @Test
        void changes_shouldUpdateTheRow_andKeepTheColumnsOtherWritersOwn() {
            when(player.characterRow())
                    .thenReturn(memoryOf(CHARACTER).toBuilder().karma(5).build());

            final RowChanges<?, ?> actual = changes(stored().build(), "characters");

            assertThat(actual.inserts()).isEmpty();
            assertThat(actual.deletes()).isEmpty();
            assertThat(List.copyOf(actual.updates().values()))
                    .isEqualTo(List.of(CHARACTER.toBuilder().karma(5).build()));
        }

        @Test
        void changes_shouldBeEmpty_whenTheMemoryIsAsLoaded() {
            assertThat(changes(stored().build(), "characters").isEmpty()).isTrue();
        }
    }

    @Nested
    class Recommendations {
        @Test
        void changes_shouldInsertTheRow_whenNoneIsStored() {
            final CharacterRecommendation row = CharacterRecommendation.builder()
                    .characterId(CHARACTER_ID)
                    .received(4)
                    .build();
            when(player.recommendationRow()).thenReturn(row);

            final RowChanges<?, ?> actual = changes(stored().build(), "character_recommendations");

            assertThat(List.copyOf(actual.inserts().values())).isEqualTo(List.of(row));
        }
    }

    @Nested
    class Rebirths {
        @Test
        void changes_shouldUpdateTheRow_whenTheCharacterIsRebornAgain() {
            when(player.rebirthRow())
                    .thenReturn(Optional.of(CharacterRebirth.builder()
                            .characterId(CHARACTER_ID)
                            .rebirthCount(2)
                            .selectedSkillIds(List.of(3))
                            .build()));

            final RowChanges<?, ?> actual =
                    changes(stored().rebirthCount(1).rebirthSkillIds(List.of(3)).build(), "character_rebirths");

            assertThat(actual.inserts()).isEmpty();
            assertThat(List.copyOf(actual.updates().values()))
                    .extracting(row -> ((CharacterRebirth) row).rebirthCount())
                    .containsExactly(2);
        }

        @Test
        void changes_shouldBeEmpty_whenTheCharacterWasNeverReborn() {
            assertThat(changes(stored().build(), "character_rebirths").isEmpty())
                    .isTrue();
        }
    }

    @Nested
    class Premiums {
        private final boolean enabled = PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED;
        private final boolean accountWide = PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM;

        @AfterEach
        void restoreConfig() {
            PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED = enabled;
            PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = accountWide;
        }

        @Test
        void changes_shouldDeleteTheRow_whenThePremiumOfTheCharacterEnded() {
            PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED = true;
            PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = false;
            final StoredCharacter stored = stored().worldEntry(StoredCharacter.WorldEntry.builder()
                            .questStates(List.of())
                            .questVariables(List.of())
                            .premiumEndsAt(REENTER_AT)
                            .transmogItemIds(List.of())
                            .build())
                    .build();

            final RowChanges<?, ?> actual = changes(stored, "character_premiums");

            assertThat(List.copyOf(actual.deletes().values()))
                    .isEqualTo(List.of(new CharacterPremium(CHARACTER_ID, REENTER_AT)));
        }

        @Test
        void aggregate_shouldHaveNoPremiumPart_whenThePremiumIsAccountWide() {
            PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED = true;
            PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = true;

            assertThat(parts.aggregate(stored().build(), player).parts())
                    .extracting(AggregatePart::table)
                    .doesNotContain("character_premiums");
        }
    }

    @Nested
    class Transmogs {
        private final boolean enabled = TransmogConfig.ENABLE_TRANSMOG;
        private final boolean shared = TransmogConfig.TRANSMOG_SHARE_ACCOUNT;

        @AfterEach
        void restoreConfig() {
            TransmogConfig.ENABLE_TRANSMOG = enabled;
            TransmogConfig.TRANSMOG_SHARE_ACCOUNT = shared;
        }

        @Test
        void changes_shouldInsertTheUnlockOfTheCharacter() {
            TransmogConfig.ENABLE_TRANSMOG = true;
            TransmogConfig.TRANSMOG_SHARE_ACCOUNT = false;
            final CharacterTransmog added = new CharacterTransmog(new CharacterTransmog.Key(CHARACTER_ID, 6379));
            when(player.transmogRows())
                    .thenReturn(List.of(new CharacterTransmog(new CharacterTransmog.Key(CHARACTER_ID, 6378)), added));
            final StoredCharacter stored = stored().worldEntry(StoredCharacter.WorldEntry.builder()
                            .questStates(List.of())
                            .questVariables(List.of())
                            .transmogItemIds(List.of(6378))
                            .build())
                    .build();

            final RowChanges<?, ?> actual = changes(stored, "character_transmogs");

            assertThat(List.copyOf(actual.inserts().values())).isEqualTo(List.of(added));
            assertThat(actual.deletes()).isEmpty();
        }

        @Test
        void aggregate_shouldHaveNoTransmogPart_whenTheUnlocksAreSharedByTheAccount() {
            TransmogConfig.ENABLE_TRANSMOG = true;
            TransmogConfig.TRANSMOG_SHARE_ACCOUNT = true;

            assertThat(parts.aggregate(stored().build(), player).parts())
                    .extracting(AggregatePart::table)
                    .doesNotContain("character_transmogs");
        }
    }

    @Nested
    class RowsOfMemory {
        @ParameterizedTest(name = "{0}")
        @MethodSource("tables")
        void changes_shouldInsertTheRowOfMemory_andDeleteTheRowGone(
                String table,
                Consumer<StoredCharacter.StoredCharacterBuilder> saved,
                Consumer<Player> memory,
                Object gone,
                Object added) {
            final StoredCharacter.StoredCharacterBuilder stored = stored();
            saved.accept(stored);
            memory.accept(player);

            final RowChanges<?, ?> actual = changes(stored.build(), table);

            assertThat(List.copyOf(actual.inserts().values())).isEqualTo(List.of(added));
            assertThat(actual.updates()).isEmpty();
            assertThat(List.copyOf(actual.deletes().values())).isEqualTo(List.of(gone));
        }

        static Stream<Arguments> tables() {
            final CharacterSubclass subclassGone = subclass(1);
            final CharacterSubclass subclassAdded = subclass(2);
            final CharacterSkill skillGone = skill(1, 3);
            final CharacterSkill skillAdded = skill(0, 3);
            final CharacterSkillSave saveGone = save(0, 1068);
            final CharacterSkillSave saveAdded = save(1, 1068);
            final CharacterHenna hennaGone = henna(0, 1);
            final CharacterHenna hennaAdded = henna(0, 2);
            final CharacterRecipe recipeGone = recipe(0, 10);
            final CharacterRecipe recipeAdded = recipe(0, 11);
            final CharacterRecipeShopItem shopGone = shopItem(10);
            final CharacterRecipeShopItem shopAdded = shopItem(11);
            final CharacterTeleportBookmark bookmarkGone = bookmark(1);
            final CharacterTeleportBookmark bookmarkAdded = bookmark(2);
            final CharacterQuestVariable questGone = quest("Q00255_Tutorial");
            final CharacterQuestVariable questAdded = quest("Q00257_TheGuardIsBusy");
            final CharacterVariable variableAdded = variable("NEW", "2");
            final CharacterContact contactAdded = new CharacterContact(CharacterContact.Key.builder()
                    .characterId(CHARACTER_ID)
                    .contactCharacterId(ADDED_ID)
                    .build());
            final CharacterRelation relationAdded = relation(ADDED_ID, RelationType.BLOCK);
            final CharacterPremiumItem premiumItemGone = premiumItem(1);
            final CharacterPremiumItem premiumItemAdded = premiumItem(2);
            final CharacterInstanceTime instanceTimeAdded = instanceTime(81);
            final CharacterSummon summonGone = summon(1129);
            final CharacterSummon summonAdded = summon(1128);
            final CharacterSummonSkillSave summonSaveGone = summonSave(0, 1068);
            final CharacterSummonSkillSave summonSaveAdded = summonSave(1, 1068);
            final CharacterShortcut shortcutGone = shortcut(1, 4);
            final CharacterShortcut shortcutAdded = shortcut(0, 4);
            final CharacterItemReuse reuseGone = itemReuse(OTHER_ID);
            final CharacterItemReuse reuseAdded = itemReuse(ADDED_ID);
            final OfflineTradeItem tradeItemGone = tradeItem(1864);
            final OfflineTradeItem tradeItemAdded = tradeItem(1868);
            return Stream.of(
                    Arguments.of(
                            "character_subclasses",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.subclasses(List.of(subclassGone)),
                            (Consumer<Player>)
                                    player -> when(player.subclassRows()).thenReturn(List.of(subclassAdded)),
                            subclassGone,
                            subclassAdded),
                    Arguments.of(
                            "character_skills",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.skills(Map.of(1, List.of(skillGone))),
                            (Consumer<Player>)
                                    player -> when(player.skillRows()).thenReturn(List.of(skillAdded)),
                            skillGone,
                            skillAdded),
                    Arguments.of(
                            "character_skill_saves",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.skillSaves(Map.of(0, List.of(saveGone))),
                            (Consumer<Player>)
                                    player -> when(player.skillSaveRows()).thenReturn(List.of(saveAdded)),
                            saveGone,
                            saveAdded),
                    Arguments.of(
                            "character_hennas",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.hennas(Map.of(0, List.of(hennaGone))),
                            (Consumer<Player>)
                                    player -> when(player.hennaRows()).thenReturn(List.of(hennaAdded)),
                            hennaGone,
                            hennaAdded),
                    Arguments.of(
                            "character_recipes",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.recipes(List.of(recipeGone)),
                            (Consumer<Player>)
                                    player -> when(player.recipeRows()).thenReturn(List.of(recipeAdded)),
                            recipeGone,
                            recipeAdded),
                    Arguments.of(
                            "character_recipe_shop_items",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.recipeShop(List.of(shopGone)),
                            (Consumer<Player>)
                                    player -> when(player.recipeShopRows()).thenReturn(List.of(shopAdded)),
                            shopGone,
                            shopAdded),
                    Arguments.of(
                            "character_teleport_bookmarks",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.bookmarks(List.of(bookmarkGone)),
                            (Consumer<Player>)
                                    player -> when(player.bookmarkRows()).thenReturn(List.of(bookmarkAdded)),
                            bookmarkGone,
                            bookmarkAdded),
                    Arguments.of(
                            "character_quests",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.worldEntry(StoredCharacter.WorldEntry.builder()
                                            .questStates(List.of(questGone))
                                            .questVariables(List.of())
                                            .transmogItemIds(List.of())
                                            .build()),
                            (Consumer<Player>)
                                    player -> when(player.questRows()).thenReturn(List.of(questAdded)),
                            questGone,
                            questAdded),
                    Arguments.of(
                            "character_variables",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.variables(Map.of("OLD", "1")),
                            (Consumer<Player>)
                                    player -> when(player.variableRows()).thenReturn(List.of(variableAdded)),
                            variable("OLD", "1"),
                            variableAdded),
                    Arguments.of(
                            "character_contacts",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.contacts(Map.of(OTHER_ID, "Gone")),
                            (Consumer<Player>)
                                    player -> when(player.contactRows()).thenReturn(List.of(contactAdded)),
                            new CharacterContact(CharacterContact.Key.builder()
                                    .characterId(CHARACTER_ID)
                                    .contactCharacterId(OTHER_ID)
                                    .build()),
                            contactAdded),
                    Arguments.of(
                            "character_relations",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.friends(List.of(OTHER_ID)),
                            (Consumer<Player>)
                                    player -> when(player.relationRows()).thenReturn(List.of(relationAdded)),
                            relation(OTHER_ID, RelationType.FRIEND),
                            relationAdded),
                    Arguments.of(
                            "character_premium_items",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.premiumItems(List.of(premiumItemGone)),
                            (Consumer<Player>)
                                    player -> when(player.premiumItemRows()).thenReturn(List.of(premiumItemAdded)),
                            premiumItemGone,
                            premiumItemAdded),
                    Arguments.of(
                            "character_instance_times",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.instanceTimes(Map.of(80, REENTER_AT)),
                            (Consumer<Player>)
                                    player -> when(player.instanceTimeRows()).thenReturn(List.of(instanceTimeAdded)),
                            instanceTime(80),
                            instanceTimeAdded),
                    Arguments.of(
                            "character_summons",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.summons(List.of(summonGone)),
                            (Consumer<Player>)
                                    player -> when(player.summonRows()).thenReturn(List.of(summonAdded)),
                            summonGone,
                            summonAdded),
                    Arguments.of(
                            "character_summon_skill_saves",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.summonSkillSaves(List.of(summonSaveGone)),
                            (Consumer<Player>)
                                    player -> when(player.summonSkillSaveRows()).thenReturn(List.of(summonSaveAdded)),
                            summonSaveGone,
                            summonSaveAdded),
                    Arguments.of(
                            "character_shortcuts",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.shortcuts(Map.of(1, List.of(shortcutGone))),
                            (Consumer<Player>)
                                    player -> when(player.shortcutRows()).thenReturn(List.of(shortcutAdded)),
                            shortcutGone,
                            shortcutAdded),
                    Arguments.of(
                            "character_item_reuse_saves",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.itemReuses(List.of(reuseGone)),
                            (Consumer<Player>)
                                    player -> when(player.itemReuseRows()).thenReturn(List.of(reuseAdded)),
                            reuseGone,
                            reuseAdded),
                    Arguments.of(
                            "character_offline_trade_items",
                            (Consumer<StoredCharacter.StoredCharacterBuilder>)
                                    stored -> stored.offlineTradeItems(List.of(tradeItemGone)),
                            (Consumer<Player>) player ->
                                    when(player.offlineTradeItemRows()).thenReturn(List.of(tradeItemAdded)),
                            tradeItemGone,
                            tradeItemAdded));
        }

        private static CharacterShortcut shortcut(int classIndex, int slot) {
            return CharacterShortcut.builder()
                    .id(CharacterShortcut.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .page(0)
                            .slot(slot)
                            .build())
                    .shortcutType(ShortcutType.ACTION)
                    .targetId(2)
                    .build();
        }

        private static OfflineTradeItem tradeItem(int itemTemplateId) {
            return OfflineTradeItem.builder()
                    .id(OfflineTradeItem.Key.builder()
                            .characterId(CHARACTER_ID)
                            .itemId(null)
                            .targetId(itemTemplateId)
                            .build())
                    .itemCount(3)
                    .price(9)
                    .sortOrder(1)
                    .build();
        }

        private static CharacterItemReuse itemReuse(UUID itemId) {
            return CharacterItemReuse.builder()
                    .id(CharacterItemReuse.Key.builder()
                            .characterId(CHARACTER_ID)
                            .itemId(itemId)
                            .build())
                    .itemTemplateId(1060)
                    .reuseDelayMs(60_000)
                    .reuseEndsAt(REENTER_AT)
                    .build();
        }

        private static CharacterQuestVariable quest(String questName) {
            return CharacterQuestVariable.builder()
                    .id(CharacterQuestVariable.Key.builder()
                            .characterId(CHARACTER_ID)
                            .questName(questName)
                            .name("<state>")
                            .build())
                    .content("Started")
                    .build();
        }

        private static CharacterVariable variable(String name, String content) {
            return CharacterVariable.builder()
                    .id(new CharacterVariable.Key(CHARACTER_ID, name))
                    .content(content)
                    .build();
        }

        private static CharacterRelation relation(UUID targetId, RelationType relation) {
            return new CharacterRelation(CharacterRelation.Key.builder()
                    .characterId(CHARACTER_ID)
                    .targetCharacterId(targetId)
                    .relation(relation)
                    .build());
        }

        private static CharacterPremiumItem premiumItem(int itemNum) {
            return CharacterPremiumItem.builder()
                    .id(new CharacterPremiumItem.Key(CHARACTER_ID, itemNum))
                    .itemTemplateId(57)
                    .count(10)
                    .senderName("Shop")
                    .build();
        }

        private static CharacterInstanceTime instanceTime(int instanceTemplateId) {
            return CharacterInstanceTime.builder()
                    .id(new CharacterInstanceTime.Key(CHARACTER_ID, instanceTemplateId))
                    .reenterAt(REENTER_AT)
                    .build();
        }

        private static CharacterSummon summon(int summonSkillId) {
            return CharacterSummon.builder()
                    .id(new CharacterSummon.Key(CHARACTER_ID, summonSkillId))
                    .currentHp(300)
                    .currentMp(100)
                    .lifeRemainingMs(60_000)
                    .build();
        }

        private static CharacterSummonSkillSave summonSave(int classIndex, int skillId) {
            return CharacterSummonSkillSave.builder()
                    .id(CharacterSummonSkillSave.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .summonSkillId(1129)
                            .skillId(skillId)
                            .skillLevel(1)
                            .build())
                    .remainingMs(30_000L)
                    .buffIndex(1)
                    .build();
        }

        private static CharacterSubclass subclass(int classIndex) {
            return CharacterSubclass.builder()
                    .id(new CharacterSubclass.Key(CHARACTER_ID, classIndex))
                    .classId(88)
                    .level(40)
                    .build();
        }

        private static CharacterSkill skill(int classIndex, int skillId) {
            return CharacterSkill.builder()
                    .id(CharacterSkill.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .skillId(skillId)
                            .build())
                    .skillLevel(1)
                    .build();
        }

        private static CharacterSkillSave save(int classIndex, int skillId) {
            return CharacterSkillSave.builder()
                    .id(CharacterSkillSave.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .skillId(skillId)
                            .skillLevel(1)
                            .build())
                    .restoreType(SkillRestoreType.EFFECT)
                    .buffOrder(1)
                    .build();
        }

        private static CharacterHenna henna(int classIndex, int slot) {
            return CharacterHenna.builder()
                    .id(CharacterHenna.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .slot(slot)
                            .build())
                    .hennaId(20)
                    .build();
        }

        private static CharacterRecipe recipe(int classIndex, int recipeId) {
            return CharacterRecipe.builder()
                    .id(CharacterRecipe.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .recipeId(recipeId)
                            .build())
                    .build();
        }

        private static CharacterRecipeShopItem shopItem(int recipeId) {
            return CharacterRecipeShopItem.builder()
                    .id(new CharacterRecipeShopItem.Key(CHARACTER_ID, recipeId))
                    .price(100)
                    .sortOrder(1)
                    .build();
        }

        private static CharacterTeleportBookmark bookmark(int bookmarkId) {
            return CharacterTeleportBookmark.builder()
                    .id(new CharacterTeleportBookmark.Key(CHARACTER_ID, bookmarkId))
                    .name("Gate")
                    .build();
        }
    }

    @Nested
    class OfflinePlaySettings {
        @Test
        void changes_shouldDeleteTheSavedRowWithoutTarget_whenMemoryDroppedIt() {
            final CharacterOfflinePlaySetting skill = setting(OfflinePlayEntryType.AUTO_SKILL, 1177);
            final CharacterOfflinePlaySetting potions = setting(OfflinePlayEntryType.CUSTOM_AUTO_POTION_SYSTEM, null);
            when(player.offlinePlaySettingRows()).thenReturn(List.of(skill));

            final RowChanges<?, ?> actual = changes(
                    stored().offlinePlaySettings(List.of(skill, potions)).build(), "character_offline_play_settings");

            assertThat(actual.inserts()).isEmpty();
            assertThat(actual.updates()).isEmpty();
            assertThat(List.copyOf(actual.deletes().values())).isEqualTo(List.of(potions));
        }

        private static CharacterOfflinePlaySetting setting(OfflinePlayEntryType entryType, Integer targetId) {
            return new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                    .characterId(CHARACTER_ID)
                    .entryType(entryType)
                    .targetId(targetId)
                    .build());
        }
    }

    @Nested
    class OfflinePlayPartyMembers {
        private final CharacterOfflinePlayPartyMember row = CharacterOfflinePlayPartyMember.builder()
                .characterId(CHARACTER_ID)
                .leaderCharacterId(OTHER_ID)
                .distributionType(PartyDistributionType.RANDOM)
                .build();

        @Test
        void changes_shouldInsertTheRow_whenTheCharacterJoinedAnOfflineGroup() {
            when(player.offlinePlayPartyMemberRow()).thenReturn(Optional.of(row));

            final RowChanges<?, ?> actual = changes(stored().build(), "character_offline_play_party_members");

            assertThat(List.copyOf(actual.inserts().values())).isEqualTo(List.of(row));
        }

        @Test
        void changes_shouldBeEmpty_whenTheRestoredGroupIsAsLoaded() {
            when(player.offlinePlayPartyMemberRow()).thenReturn(Optional.of(row));

            final RowChanges<?, ?> actual =
                    changes(stored().offlinePlayPartyMember(row).build(), "character_offline_play_party_members");

            assertThat(actual.isEmpty()).isTrue();
        }
    }

    @Nested
    class Macros {
        private final CharacterMacro saved = CharacterMacro.builder()
                .id(new CharacterMacro.Key(CHARACTER_ID, 1000))
                .icon(1)
                .name("Heal")
                .build();

        @Test
        void changes_shouldInsertARegisteredMacro_andDeleteARemovedOne() {
            final StoredCharacter stored = stored().macros(List.of(saved)).build();
            WorldLoopExtension.runInPass(() -> {
                macros.restore(stored.macros());
                macros.deleteMacro(1000);
                macros.registerMacro(new Macro(1001, 2, "Buff", null, null, List.of()));
            });

            final RowChanges<?, ?> actual = changes(stored, "character_macros");

            assertThat(List.copyOf(actual.inserts().keySet()))
                    .isEqualTo(List.of(new CharacterMacro.Key(CHARACTER_ID, 1001)));
            assertThat(actual.updates()).isEmpty();
            assertThat(List.copyOf(actual.deletes().values())).isEqualTo(List.of(saved));
        }

        @Test
        void changes_shouldBeEmpty_whenTheMacrosAreAsLoaded() {
            final StoredCharacter stored = stored().macros(List.of(saved)).build();
            WorldLoopExtension.runInPass(() -> macros.restore(stored.macros()));

            assertThat(changes(stored, "character_macros").isEmpty()).isTrue();
        }
    }
}
