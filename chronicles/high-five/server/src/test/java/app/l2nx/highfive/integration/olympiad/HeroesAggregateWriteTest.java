/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.HeroesAggregate;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.olympiad.OlympiadSettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.olympiad.HeroDiaryRepository;
import app.l2nx.highfive.repository.olympiad.HeroRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

/** The heroes: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.OLYMPIAD")
class HeroesAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID HEROES_ID = AggregateIds.named(HeroesAggregate.TYPE);

    private final HeroRepository heroRows = DATA.repository(HeroRepository.class);
    private final Hero hero = new Hero(
            heroRows,
            new HeroDiaryRepository(JDBC, registry),
            new OlympiadFightRepository(JDBC, registry),
            mock(ItemRepository.class),
            new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
            mock(WorldMail.class),
            DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private final ChangedSetting<OlympiadSettings> olympiadSettings =
            ChangedSetting.of(GameSettings.OLYMPIAD, new String[0]);
    private int currentHero;
    private int formerHero;

    @BeforeEach
    void storeHeroes() {
        bridges.add(mockStatic(RankChanges.class));
        new IdManager(registry);
        bind(ClanTable.class, ClanTable::getInstance, mock(ClanTable.class));
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getNameById(anyInt())).thenAnswer(call -> "hero" + call.getArgument(0));
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM heroes").update();
        final UUID currentHeroId = insertCharacter();
        final UUID formerHeroId = insertCharacter();
        currentHero = registry.handleOf(currentHeroId);
        formerHero = registry.handleOf(formerHeroId);
        JDBC.sql("""
            INSERT INTO heroes (character_id, class_id, hero_count, played, claimed, message)
            VALUES (?, 88, 1, true, false, 'Glory'), (?, 92, 2, false, true, 'Old words')\
            """).params(currentHeroId, formerHeroId).update();
        WorldLoopExtension.runInPass(hero::load);
    }

    @AfterEach
    void restore() {
        bridges.forEach(MockedStatic::close);
        olympiadSettings.close();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        return player;
    }

    private List<StatSet> newHeroes() {
        final StatSet newHero = new StatSet();
        newHero.set(Olympiad.CHAR_ID, registry.handleOf(insertCharacter()));
        newHero.set(Olympiad.CHAR_NAME, "newcomer");
        newHero.set(Olympiad.CLASS_ID, 93);
        return List.of(newHero);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(HEROES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheHeroesAsMemoryHoldsThem(Consumer<HeroesAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(HeroesAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(heroRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(hero::heroRows));
        }

        static Stream<Named<Consumer<HeroesAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "insert and update: the heroes of a new period",
                            t -> t.hero.computeNewHeroes(t.newHeroes())),
                    Named.of("update: the hero claimed", t -> t.hero.claimHero(t.player(t.currentHero))),
                    Named.of(
                            "update: a message written",
                            t -> t.hero.setHeroMessage(t.player(t.currentHero), "For the realm")),
                    Named.of("update: the message cleared", t -> t.hero.setHeroMessage(t.player(t.currentHero), " ")),
                    Named.of(
                            "delete: a deleted character",
                            t -> t.hero.forgetCharacter(t.formerHero, t.registry.assignId(t.formerHero))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(HEROES_ID));

            assertThat(actual).isFalse();
        }
    }
}
