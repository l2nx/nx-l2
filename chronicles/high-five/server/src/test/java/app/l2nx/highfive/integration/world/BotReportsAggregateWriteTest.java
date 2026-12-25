/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.BotReportTable;
import app.l2nx.highfive.data.BotReportsAggregate;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.social.BotReportRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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

/** The bot reports: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("bot_reports")
class BotReportsAggregateWriteTest extends RepositoryTest {
    private static final UUID REPORTS_ID = AggregateIds.named(BotReportsAggregate.TYPE);
    private static final AtomicInteger IPS = new AtomicInteger();

    private final BotReportRepository repository = new BotReportRepository(JDBC, registry);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final UUID botId = insertCharacter();
    private final UUID firstId = insertCharacter();
    private final UUID secondId = insertCharacter();
    private final Player bot = player(botId);
    private final Player otherBot = player(insertCharacter());
    private final Player first = player(firstId);
    private final Player third = player(insertCharacter());

    private boolean enabled;
    private String[] resetHour;
    private long delay;
    private boolean sameClan;
    private BotReportTable table;
    private MockedStatic<SkillData> skills;

    @BeforeEach
    void storeReports() {
        enabled = GeneralConfig.BOTREPORT_ENABLE;
        resetHour = GeneralConfig.BOTREPORT_RESETPOINT_HOUR;
        delay = GeneralConfig.BOTREPORT_REPORT_DELAY;
        sameClan = GeneralConfig.BOTREPORT_ALLOW_REPORTS_FROM_SAME_CLAN_MEMBERS;
        GeneralConfig.BOTREPORT_ENABLE = true;
        GeneralConfig.BOTREPORT_RESETPOINT_HOUR = new String[] {"12", "00"};
        GeneralConfig.BOTREPORT_REPORT_DELAY = 0;
        GeneralConfig.BOTREPORT_ALLOW_REPORTS_FROM_SAME_CLAN_MEMBERS = true;
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM bot_reports").update();
        insertReport(botId, firstId);
        insertReport(botId, secondId);
        skills = mockStatic(SkillData.class);
        final SkillData known = mock(SkillData.class);
        when(known.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));
        skills.when(SkillData::getInstance).thenReturn(known);
        load();
    }

    @AfterEach
    void restoreConfig() {
        skills.close();
        GeneralConfig.BOTREPORT_ENABLE = enabled;
        GeneralConfig.BOTREPORT_RESETPOINT_HOUR = resetHour;
        GeneralConfig.BOTREPORT_REPORT_DELAY = delay;
        GeneralConfig.BOTREPORT_ALLOW_REPORTS_FROM_SAME_CLAN_MEMBERS = sameClan;
    }

    private Player player(UUID characterId) {
        final Player player = mock(Player.class);
        final int handle = registry.handleOf(characterId);
        when(player.getObjectId()).thenReturn(handle);
        when(player.asCreature()).thenReturn(player);
        when(player.controller()).thenReturn(player);
        when(player.isPlayer()).thenReturn(true);
        when(player.getExp()).thenReturn(100L);
        when(player.getStat()).thenReturn(mock(PlayerStat.class));
        when(player.getName()).thenReturn("c" + handle);
        final GameClient client = mock(GameClient.class);
        when(client.getIp()).thenReturn("10.0.0." + IPS.incrementAndGet() % 250);
        when(player.getClient()).thenReturn(client);
        return player;
    }

    private static void insertReport(UUID bot, UUID reporter) {
        JDBC.sql("INSERT INTO bot_reports (bot_character_id, reporter_character_id, reported_at) VALUES (?, ?, ?)")
                .params(bot, reporter, JdbcTimes.utc(WorldLoopExtension.WALL_START.minusSeconds(3600)))
                .update();
    }

    private void load() {
        table = new BotReportTable(repository);
        WorldLoopExtension.runInPass(table::load);
    }

    private void report(Player reporter, WorldObject target) {
        when(reporter.getTarget()).thenReturn(target);
        WorldLoopExtension.runInPass(() -> table.reportBot(reporter));
    }

    private boolean unsaved() {
        return WorldLoopExtension.callInPass(() -> WorldPartition.writeBehind().hasUnsavedChanges(REPORTS_ID));
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(REPORTS_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        assertThat(repository.findAll())
                .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(table::reportRows));
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheReportsAsMemoryHoldsThem(Consumer<BotReportsAggregateWriteTest> change) {
            change.accept(BotReportsAggregateWriteTest.this);

            save();

            assertStoredAsMemoryHolds();
        }

        static Stream<Named<Consumer<BotReportsAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("insert: another report of a reported bot", t -> t.report(t.third, t.bot)),
                    Named.of("insert: the first report of a bot", t -> t.report(t.first, t.otherBot)));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            assertThat(unsaved()).isFalse();
        }

        @Test
        void save_shouldInsertTheFirstReport_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM bot_reports").update();
            load();
            report(first, bot);

            save();

            assertStoredAsMemoryHolds();
            assertThat(repository.findAll()).hasSize(1);
        }

        @Test
        void save_shouldWriteNothing_whenAFakePlayerIsReported() {
            final Npc fake = mock(Npc.class, RETURNS_DEEP_STUBS);
            when(fake.asCreature()).thenReturn(fake);
            when(fake.isFakePlayer()).thenReturn(true);
            when(fake.asNpc().getTemplate().getFakePlayerInfo().isTalkable()).thenReturn(true);
            when(fake.getObjectId()).thenReturn(0x7ffe_4001);
            when(fake.getClan()).thenReturn(null);
            when(fake.getName()).thenReturn("Fake");

            report(third, fake);

            assertThat(unsaved()).isFalse();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("deletedCharacters")
        void save_shouldWriteNothing_whenADeletedCharacterIsForgotten(boolean deletedIsBot) {
            final UUID deleted = deletedIsBot ? botId : firstId;
            JDBC.sql("DELETE FROM characters WHERE id = ?").param(deleted).update();
            WorldLoopExtension.runInPass(() -> table.forgetCharacter(registry.handleOf(deleted), deleted));

            final boolean actual = unsaved();

            assertThat(actual).isFalse();
            assertThat(WorldLoopExtension.callInPass(table::reportRows))
                    .containsExactlyInAnyOrderElementsOf(repository.findAll());
        }

        static Stream<Named<Boolean>> deletedCharacters() {
            return Stream.of(Named.of("the bot", true), Named.of("a reporter", false));
        }
    }
}
