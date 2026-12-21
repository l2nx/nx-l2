/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.olympiad.HeroDiaryRepository;
import app.l2nx.highfive.repository.olympiad.HeroRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.repository.olympiad.model.HeroRow;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("OlympiadConfig")
class HeroTest {
    private static final int CHARACTER_ID = 268_480_000;
    private static final UUID HEROES_ID = AggregateIds.named(HeroesAggregate.TYPE);

    private final HeroRepository heroRows = mock(HeroRepository.class);
    private final HeroDiaryRepository diary = mock(HeroDiaryRepository.class);
    private final ItemRepository items = mock(ItemRepository.class);
    private final ClanTable clanTable = mock(ClanTable.class);
    private final IdManager ids = mock(IdManager.class);
    private final WorldMail worldMail = mock(WorldMail.class);
    private final List<Runnable> offLoop = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private boolean olympiadEnabled;
    private Hero hero;

    @BeforeEach
    void createHero() {
        olympiadEnabled = OlympiadConfig.OLYMPIAD_ENABLED;
        OlympiadConfig.OLYMPIAD_ENABLED = true;
        bind(ClanTable.class, ClanTable::getInstance, clanTable);
        bind(CharInfoTable.class, CharInfoTable::getInstance, mock(CharInfoTable.class));
        bind(IdManager.class, IdManager::getInstance, ids);
        when(ids.findId(CHARACTER_ID)).thenReturn(Optional.of(UUID.randomUUID()));
        hero = new Hero(
                heroRows,
                diary,
                mock(OlympiadFightRepository.class),
                items,
                new BackgroundQueries(offLoop::add, mock(TaskScheduler.class)),
                worldMail,
                mock(JdbcAggregateOperations.class));
    }

    @AfterEach
    void restore() {
        bridges.forEach(MockedStatic::close);
        OlympiadConfig.OLYMPIAD_ENABLED = olympiadEnabled;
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
    }

    @Nested
    class ClaimHero {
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
}
