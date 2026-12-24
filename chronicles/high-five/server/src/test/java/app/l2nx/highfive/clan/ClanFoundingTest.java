/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanFoundingTest {
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final ClanTable table = new ClanTable(
            mock(ClanRepository.class),
            mock(ClanNoticeRepository.class),
            mock(ClanRankPrivilegeRepository.class),
            mock(ClanSkillRepository.class),
            mock(ClanSubPledgeRepository.class),
            mock(ClanWarRepository.class),
            mock(CastleStateRepository.class),
            characters,
            mock(JdbcAggregateOperations.class),
            registry,
            mock(PlayerPersistenceManager.class));
    private final ClanFounding founding =
            new ClanFounding(characters, registry, new BackgroundQueries(executor::add, mock(TaskScheduler.class)));
    private static final int CREATOR = 268_435_480;

    private final Player creator = mock(Player.class);
    private final List<Boolean> answers = new ArrayList<>();
    private MockedStatic<World> world;

    @BeforeEach
    void setUpCreator() {
        new IdManager(registry);
        when(creator.getObjectId()).thenReturn(CREATOR);
        when(creator.getLevel()).thenReturn(10);
        when(creator.getCharacterId()).thenReturn(EntityIds.next());
        when(creator.getName()).thenReturn("Founder");
        when(creator.changedState(any())).thenReturn(new ChangedState());
        when(creator.getPlayerClass()).thenReturn(PlayerClass.KNIGHT);
        when(creator.getRace()).thenReturn(Race.HUMAN);
        when(creator.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        doAnswer(call -> when(creator.getClan()).thenReturn(call.getArgument(0)))
                .when(creator)
                .setClan(any());
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(CREATOR)).thenReturn(creator);
    }

    @AfterEach
    void closeWorld() {
        world.close();
    }

    @Test
    void found_shouldGiveTheClanOnlyOnceItsRowIsStored() {
        final boolean known = WorldLoopExtension.callInPass(() -> {
            founding.found(creator, "Newcomers", answers::add);
            return table.getClanByName("Newcomers") != null;
        });

        WorldLoopExtension.drain(executor);

        assertThat(known).as("in memory before the row is stored").isFalse();
        assertThat(answers).containsExactly(true);
        final Clan actual = WorldLoopExtension.callInPass(() -> table.getClanByName("Newcomers"));
        verify(creator).setClan(actual);
        assertThat(WorldLoopExtension.callInPass(
                        () -> WorldPartition.writeBehind().find(actual.getPersistentId())))
                .isPresent();
    }

    @Test
    void found_shouldRefuseTheName_whileAnotherCreationStoresIt() {
        final Player second = mock(Player.class);
        when(second.getObjectId()).thenReturn(CREATOR + 1);
        when(second.getLevel()).thenReturn(10);
        when(second.getCharacterId()).thenReturn(EntityIds.next());

        WorldLoopExtension.runInPass(() -> {
            founding.found(creator, "Newcomers", answers::add);
            founding.found(second, "newcomers", answers::add);
        });

        WorldLoopExtension.drain(executor);
        assertThat(answers).containsExactly(false, true);
        verify(characters).foundClan(any());
    }

    // Their last save waits for it, and must not take them out of the clan again.
    @Test
    void found_shouldLeaveTheClanWithItsLeader_whenTheyLeaveMeanwhile() {
        WorldLoopExtension.runInPass(() -> founding.found(creator, "Newcomers", answers::add));
        world.when(() -> World.getPlayer(CREATOR)).thenReturn(null);

        WorldLoopExtension.drain(executor);

        assertThat(answers).containsExactly(true);
        final Clan actual = WorldLoopExtension.callInPass(() -> table.getClanByName("Newcomers"));
        verify(creator).setClan(actual);
        assertThat(WorldLoopExtension.callInPass(() -> List.of(actual.getLeaderId(), actual.getOnlineMembersCount())))
                .containsExactly(CREATOR, 0);
    }
}
