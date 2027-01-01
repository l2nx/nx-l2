/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.holders.player.ClassInfoHolder;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.olympiad.OlympiadSettings;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.olympiad.HeroDiaryRepository;
import app.l2nx.highfive.repository.olympiad.HeroRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.repository.olympiad.model.HeroRow;
import app.l2nx.highfive.repository.olympiad.model.OlympiadFight;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.OLYMPIAD")
class HeroTest {
    private static final int CHARACTER_ID = 268_480_000;
    private static final UUID HEROES_ID = AggregateIds.named(HeroesAggregate.TYPE);

    private final HeroRepository heroRows = mock(HeroRepository.class);
    private final HeroDiaryRepository diary = mock(HeroDiaryRepository.class);
    private final OlympiadFightRepository fights = mock(OlympiadFightRepository.class);
    private final ItemRepository items = mock(ItemRepository.class);
    private final ClanTable clanTable = mock(ClanTable.class);
    private final IdManager ids = mock(IdManager.class);
    private final WorldMail worldMail = mock(WorldMail.class);
    private final List<Runnable> offLoop = new ArrayList<>();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    // Retries of a failed write, as the scheduler would run them after their pause.
    private final List<Runnable> retries = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private final ChangedSetting<OlympiadSettings> olympiadSettings =
            ChangedSetting.of(GameSettings.OLYMPIAD, new String[0]);
    private Hero hero;

    @BeforeEach
    void createHero() {
        bind(ClanTable.class, ClanTable::getInstance, clanTable);
        bind(CharInfoTable.class, CharInfoTable::getInstance, mock(CharInfoTable.class));
        bind(IdManager.class, IdManager::getInstance, ids);
        when(ids.findId(CHARACTER_ID)).thenReturn(Optional.of(UUID.randomUUID()));
        when(scheduler.getClock()).thenReturn(Clock.systemUTC());
        when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
            retries.add(call.getArgument(0));
            return null;
        });
        hero = new Hero(
                heroRows,
                diary,
                fights,
                items,
                new BackgroundQueries(offLoop::add, scheduler),
                worldMail,
                mock(JdbcAggregateOperations.class));
    }

    @AfterEach
    void restore() {
        bridges.forEach(MockedStatic::close);
        olympiadSettings.close();
    }

    private void runOffLoopAndRetries() {
        while (!offLoop.isEmpty() || !retries.isEmpty()) {
            final List<Runnable> queued = new ArrayList<>(offLoop);
            queued.addAll(retries);
            offLoop.clear();
            retries.clear();
            queued.forEach(Runnable::run);
        }
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    @Nested
    class ProcessHeros {
        @Test
        void processHeros_shouldUseNoClanDefaults_whenNoClanHoldsTheCharacter() {
            when(clanTable.findClanOfMember(CHARACTER_ID)).thenReturn(Optional.empty());
            final StatSet stats = new StatSet();

            hero.processHeros(CHARACTER_ID, stats);

            assertThat(stats.contains(Hero.CLAN_NAME)).isFalse();
            assertThat(stats.contains(Hero.ALLY_NAME)).isFalse();
            assertThat(stats.getInt(Hero.CLAN_CREST)).isZero();
            assertThat(stats.getInt(Hero.ALLY_CREST)).isZero();
        }

        @Test
        void processHeros_shouldCopyClanAndAlly_whenTheCharacterIsAMember() {
            final Clan clan = mock(Clan.class);
            when(clan.getName()).thenReturn("Clan");
            when(clan.getCrestId()).thenReturn(11);
            when(clan.getAllyId()).thenReturn(7);
            when(clan.getAllyName()).thenReturn("Ally");
            when(clan.getAllyCrestId()).thenReturn(22);
            when(clanTable.findClanOfMember(CHARACTER_ID)).thenReturn(Optional.of(clan));
            final StatSet stats = new StatSet();

            hero.processHeros(CHARACTER_ID, stats);

            assertThat(stats.getString(Hero.CLAN_NAME)).isEqualTo("Clan");
            assertThat(stats.getInt(Hero.CLAN_CREST)).isEqualTo(11);
            assertThat(stats.getString(Hero.ALLY_NAME)).isEqualTo("Ally");
            assertThat(stats.getInt(Hero.ALLY_CREST)).isEqualTo(22);
        }
    }

    @Nested
    class ComputeNewHeroes {
        @Test
        void computeNewHeroes_shouldPurgeTheHeroItemsInMail_throughTheMailLedger() {
            WorldLoopExtension.runInPass(() -> hero.computeNewHeroes(List.of()));

            final ArgumentCaptor<List<Integer>> templates = ArgumentCaptor.captor();
            verify(worldMail).purgeItemTemplates(templates.capture());
            assertThat(templates.getValue()).contains(6842, 6611, 9390);
        }

        @Test
        void computeNewHeroes_shouldPurgeTheHeroItemsOfAbsentOwnersOffTheLoop() {
            WorldLoopExtension.runInPass(() -> hero.computeNewHeroes(List.of()));
            verify(items, never()).deleteExceptStaff(anyCollection(), anyCollection());

            offLoop.forEach(Runnable::run);

            verify(items).deleteExceptStaff(anyCollection(), anyCollection());
        }

        @Test
        void computeNewHeroes_shouldSpareWhoComesInWhileTheDeleteWaits() {
            final UUID entered = UUID.randomUUID();
            final List<Runnable> before = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                OfflineRows.writeForEverybody(before::add);
                hero.computeNewHeroes(List.of());
                WorldPartition.loadedCharacters().startLoading(entered);
            });
            offLoop.forEach(Runnable::run);
            offLoop.clear();
            verify(items, never()).deleteExceptStaff(anyCollection(), anyCollection());

            try {
                WorldLoopExtension.runInPass(before.getFirst());
                offLoop.forEach(Runnable::run);

                verify(items).deleteExceptStaff(anyCollection(), eq(Set.of(entered)));
            } finally {
                WorldLoopExtension.runInPass(
                        () -> WorldPartition.loadedCharacters().loadEnded(entered));
            }
        }

        /** The database did not answer, and the delete is made after the hero has taken the items of the new period and left. */
        @Test
        void computeNewHeroes_shouldLeaveTheItemsOfWhoIsAHeroByNow() {
            final UUID characterId = UUID.randomUUID();
            when(ids.findId(CHARACTER_ID)).thenReturn(Optional.of(characterId));
            when(ids.findHandle(characterId)).thenReturn(OptionalInt.of(CHARACTER_ID));
            when(items.findOwnersOfTemplates(anyCollection(), eq(Set.of(characterId))))
                    .thenReturn(Set.of(characterId));
            final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
            bind(PlayerPersistenceManager.class, PlayerPersistenceManager::getInstance, persistence);
            final List<Runnable> before = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                OfflineRows.writeForEverybody(before::add);
                hero.computeNewHeroes(List.of(chosen(CHARACTER_ID)));
                hero.getHeroes().get(CHARACTER_ID).set(Hero.CLAIMED, true);
            });
            offLoop.forEach(Runnable::run);
            offLoop.clear();

            WorldLoopExtension.runInPass(before.getFirst());
            offLoop.forEach(Runnable::run);
            WorldLoopExtension.runInPass(() -> {});

            verify(items).deleteExceptStaff(anyCollection(), eq(Set.of(characterId)));
            verifyNoInteractions(persistence);
        }

        /** The rows of who is loaded are spared, the items are not. */
        @Test
        void computeNewHeroes_shouldTakeTheItemsInMemory_ofWhoCameInBeforeTheDelete() {
            final Player player = online(CHARACTER_ID);
            final UUID characterId = player.getCharacterId();
            final Item sword = mock(Item.class);
            final PlayerInventory bag = player.getInventory();
            when(sword.isHeroItem()).thenReturn(true);
            when(sword.getCount()).thenReturn(1L);
            when(bag.getItems()).thenReturn(List.of(sword));
            when(player.getAccessLevel()).thenReturn(mock(AccessLevel.class));
            when(ids.findHandle(characterId)).thenReturn(OptionalInt.of(CHARACTER_ID));
            when(items.findOwnersOfTemplates(anyCollection(), eq(Set.of(characterId))))
                    .thenReturn(Set.of(characterId));
            final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
            bind(PlayerPersistenceManager.class, PlayerPersistenceManager::getInstance, persistence);
            doAnswer(call -> {
                        call.<Consumer<Player>>getArgument(1).accept(player);
                        return null;
                    })
                    .when(persistence)
                    .applyToCharacter(eq(CHARACTER_ID), any(), any());
            final List<Runnable> before = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                OfflineRows.writeForEverybody(before::add);
                hero.computeNewHeroes(List.of());
                WorldPartition.writeBehind()
                        .register(CharacterAggregate.builder()
                                .id(characterId)
                                .player(player)
                                .parts(List.of())
                                .build());
            });
            offLoop.forEach(Runnable::run);
            offLoop.clear();

            try (MockedStatic<Items> charges = mockStatic(Items.class)) {
                WorldLoopExtension.runInPass(before.getFirst());
                offLoop.forEach(Runnable::run);
                WorldLoopExtension.runInPass(() -> {});

                verify(items).deleteExceptStaff(anyCollection(), eq(Set.of(characterId)));
                charges.verify(() -> Items.charge(ItemProcessType.DESTROY, player, sword, 1, null));
            } finally {
                WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().unregister(characterId));
            }
        }

        /** Their own saves delete the items, and what fails for one of them must not stop the end of the period. */
        @Test
        void computeNewHeroes_shouldLeaveTheFormerHeroesOnlineToTheirSaves_alsoWhenOneOfThemFails() {
            final Player failing = online(CHARACTER_ID);
            final Player other = online(CHARACTER_ID + 1);
            final Set<UUID> expected = Set.of(failing.getCharacterId(), other.getCharacterId());
            try (MockedStatic<RankChanges> changes = mockStatic(RankChanges.class)) {
                changes.when(() -> RankChanges.setHero(failing, false))
                        .thenThrow(new IllegalStateException("thrown by the test"));
                WorldLoopExtension.runInPass(() -> {
                    World.addObject(failing);
                    World.addObject(other);
                    hero.computeNewHeroes(List.of(chosen(CHARACTER_ID), chosen(CHARACTER_ID + 1)));
                });
                offLoop.forEach(Runnable::run);
                offLoop.clear();
                WorldLoopExtension.runInPass(() -> {});

                WorldLoopExtension.runInPass(() -> hero.computeNewHeroes(List.of()));
                offLoop.forEach(Runnable::run);

                changes.verify(() -> RankChanges.setHero(other, false));
            } finally {
                WorldLoopExtension.runInPass(() -> {
                    World.removeObject(failing);
                    World.removeObject(other);
                });
            }
            verify(items).deleteExceptStaff(anyCollection(), eq(expected));
        }

        @Test
        void computeNewHeroes_shouldShowAFormerHeroWithTheClanOfToday() {
            final StatSet actual = chosenAgain(Optional.of(clan("B", 12)));

            assertThat(actual.getString(Hero.CLAN_NAME)).isEqualTo("B");
            assertThat(actual.getInt(Hero.CLAN_CREST)).isEqualTo(12);
        }

        @Test
        void computeNewHeroes_shouldShowAFormerHeroWithoutAClan_whenItHasLeft() {
            final StatSet actual = chosenAgain(Optional.empty());

            assertThat(actual.contains(Hero.CLAN_NAME)).isFalse();
            assertThat(actual.getInt(Hero.CLAN_CREST)).isZero();
        }

        /** A hero of an earlier period, who was in clan A when the server started. */
        private StatSet chosenAgain(Optional<Clan> clanOfToday) {
            final Optional<Clan> former = Optional.of(clan("A", 11));
            when(heroRows.findAll())
                    .thenReturn(List.of(HeroRow.builder()
                            .characterId(UUID.randomUUID())
                            .classId(88)
                            .heroCount(1)
                            .build()));
            when(ids.handleOf(any())).thenReturn(CHARACTER_ID);
            when(clanTable.findClanOfMember(CHARACTER_ID)).thenReturn(former);
            WorldLoopExtension.runInPass(hero::load);
            when(clanTable.findClanOfMember(CHARACTER_ID)).thenReturn(clanOfToday);

            return WorldLoopExtension.callInPass(() -> {
                hero.computeNewHeroes(List.of(chosen(CHARACTER_ID)));
                return hero.getHeroes().get(CHARACTER_ID);
            });
        }

        private static Clan clan(String name, int crest) {
            final Clan clan = mock(Clan.class);
            when(clan.getName()).thenReturn(name);
            when(clan.getCrestId()).thenReturn(crest);
            return clan;
        }

        private static StatSet chosen(int objectId) {
            final StatSet chosen = new StatSet();
            chosen.set(Olympiad.CHAR_ID, objectId);
            chosen.set(Olympiad.CHAR_NAME, "hero" + objectId);
            chosen.set(Olympiad.CLASS_ID, 88);
            return chosen;
        }

        private static Player online(int objectId) {
            final Player player = mock(Player.class);
            final UUID characterId = UUID.randomUUID();
            final PlayerInventory bag = mock(PlayerInventory.class);
            when(bag.getItems()).thenReturn(List.of());
            when(player.getObjectId()).thenReturn(objectId);
            when(player.getCharacterId()).thenReturn(characterId);
            when(player.isPlayer()).thenReturn(true);
            when(player.controller()).thenReturn(player);
            when(player.getInventory()).thenReturn(bag);
            return player;
        }

        @Test
        void computeNewHeroes_shouldPurgeAgainOnALoopTimer_keepingTheOwnersBusyThen() {
            final UUID loading = UUID.randomUUID();
            doThrow(new IllegalStateException("database down"))
                    .doNothing()
                    .when(items)
                    .deleteExceptStaff(anyCollection(), anyCollection());
            WorldLoopExtension.runInPass(() -> hero.computeNewHeroes(List.of()));
            offLoop.forEach(Runnable::run);
            offLoop.clear();
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(loading));

            try {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                offLoop.forEach(Runnable::run);

                verify(items).deleteExceptStaff(anyCollection(), eq(Set.of()));
                verify(items).deleteExceptStaff(anyCollection(), eq(Set.of(loading)));
            } finally {
                WorldLoopExtension.runInPass(
                        () -> WorldPartition.loadedCharacters().loadEnded(loading));
            }
        }
    }

    @Nested
    class SetDiaryData {
        @ParameterizedTest(name = "{0}")
        @MethodSource("failures")
        void setDiaryData_shouldWriteTheEntryAgainUnderItsId_unlessTheDatabaseRefusedIt(
                RuntimeException failure, int expectedWrites) {
            final List<UUID> written = new ArrayList<>();
            doAnswer(call -> {
                        written.add(call.getArgument(0));
                        if (written.size() == 1) {
                            throw failure;
                        }
                        return null;
                    })
                    .when(diary)
                    .insert(any(), anyInt(), any(), anyInt(), anyInt());

            WorldLoopExtension.runInPass(() -> hero.setDiaryData(CHARACTER_ID, Hero.ACTION_RAID_KILLED, 25001));
            runOffLoopAndRetries();

            assertThat(written).hasSize(expectedWrites).containsOnly(written.getFirst());
        }

        static Stream<Arguments> failures() {
            return Stream.of(
                    Arguments.of(
                            Named.of("a failed write", new DataAccessResourceFailureException("database down")), 2),
                    Arguments.of(Named.of("a refused write", new DataIntegrityViolationException("refused")), 1));
        }
    }

    @Nested
    class ClaimHero {
        private final MockedStatic<RankChanges> changes = mockStatic(RankChanges.class);

        @AfterEach
        void closeChanges() {
            changes.close();
        }

        @Test
        void claimHero_shouldLinkTheHeroesToTheMove_whenClaimedInsideOne() {
            when(heroRows.findAll())
                    .thenReturn(List.of(HeroRow.builder()
                            .characterId(UUID.randomUUID())
                            .classId(88)
                            .heroCount(1)
                            .played(true)
                            .build()));
            when(ids.handleOf(any())).thenReturn(CHARACTER_ID);
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(CHARACTER_ID);
            when(player.getPort()).thenReturn(ClientPort.DETACHED);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                hero.load();
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    hero.claimHero(player);
                });
                return WorldPartition.writeBehind().isLinked(HEROES_ID);
            });

            assertThat(actual).isTrue();
        }

        @Test
        void claimHero_shouldReadTheDiaryOffTheLoop() {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(CHARACTER_ID);
            when(player.getPort()).thenReturn(ClientPort.DETACHED);

            WorldLoopExtension.runInPass(() -> hero.claimHero(player));
            verify(diary, never()).findByCharacter(CHARACTER_ID);

            offLoop.forEach(Runnable::run);

            verify(diary).findByCharacter(CHARACTER_ID);
        }
    }

    @Nested
    class GetHeroes {
        @Test
        void getHeroes_shouldBeReadOnly() {
            assertThatThrownBy(() ->
                            WorldLoopExtension.runInPass(() -> hero.getHeroes().put(CHARACTER_ID, new StatSet())))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class Pages {
        // The first row of the last one overflows.
        @ParameterizedTest(name = "page {0}")
        @ValueSource(ints = {0, -5, 350_000_000})
        void show_shouldDoNothing_whenTheClientNamesAPageThatCannotExist(int page) throws ReflectiveOperationException {
            final Player player = mock(Player.class);
            for (String history : List.of("heroDiary", "fightHistory")) {
                final Field field = Hero.class.getDeclaredField(history);
                field.setAccessible(true);
                field.set(hero, Map.of(CHARACTER_ID, List.of(new StatSet())));
            }

            WorldLoopExtension.runInPass(() -> {
                hero.showHeroDiary(player, 88, CHARACTER_ID, page);
                hero.showHeroFights(player, 88, CHARACTER_ID, page);
            });

            verifyNoInteractions(player);
        }

        @Test
        void showHeroFights_shouldBeginWithTheLatestMatch() {
            final HtmCache pages = mock(HtmCache.class);
            when(pages.getHtm(any(), any())).thenReturn("<html>%list%|%buttprev%|%buttnext%</html>");
            bind(HtmCache.class, HtmCache::getInstance, pages);
            final ClassListData classes = mock(ClassListData.class);
            when(classes.getClass(anyInt()))
                    .thenReturn(ClassInfoHolder.builder().className("Duelist").build());
            bind(ClassListData.class, ClassListData::getInstance, classes);
            final CharInfoTable names = CharInfoTable.getInstance();
            when(names.getNameById(anyInt())).thenAnswer(call -> "Rival" + call.getArgument(0));
            when(heroRows.findAll())
                    .thenReturn(List.of(HeroRow.builder()
                            .characterId(UUID.randomUUID())
                            .classId(88)
                            .heroCount(1)
                            .played(true)
                            .build()));
            when(ids.handleOf(any())).thenReturn(CHARACTER_ID);
            when(fights.findByCharacterStartedBefore(eq(CHARACTER_ID), any()))
                    .thenReturn(IntStream.rangeClosed(1, 21)
                            .mapToObj(rival -> OlympiadFight.builder()
                                    .firstObjectId(CHARACTER_ID)
                                    .secondObjectId(rival)
                                    .winner(1)
                                    .startedAt(Instant.EPOCH.plus(Duration.ofDays(rival)))
                                    .build())
                            .toList());
            WorldLoopExtension.runInPass(hero::load);

            final String first = fightsPage(1);
            final String second = fightsPage(2);

            assertThat(rivals(first))
                    .containsExactlyElementsOf(IntStream.iterate(21, rival -> rival > 1, rival -> rival - 1)
                            .boxed()
                            .toList());
            assertThat(first).contains("Prev").doesNotContain("Next");
            assertThat(rivals(second)).containsExactly(1);
            assertThat(second).contains("Next").doesNotContain("Prev");
        }

        private String fightsPage(int page) {
            final Player player = mock(Player.class);
            WorldLoopExtension.runInPass(() -> hero.showHeroFights(player, 88, CHARACTER_ID, page));
            final ArgumentCaptor<HtmlDialog> shown = ArgumentCaptor.captor();
            verify(player).showHtml(shown.capture());
            return shown.getValue().getHtml();
        }

        private static List<Integer> rivals(String page) {
            return Pattern.compile("vs Rival(\\d+)")
                    .matcher(page)
                    .results()
                    .map(found -> Integer.valueOf(found.group(1)))
                    .toList();
        }
    }
}
