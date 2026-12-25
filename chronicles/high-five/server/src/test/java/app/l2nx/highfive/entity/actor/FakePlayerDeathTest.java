/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** What the death of a fake player brings the player who has killed it. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("FakePlayersConfig")
class FakePlayerDeathTest {
    private final boolean murders = FakePlayersConfig.FAKE_PLAYER_KILL_KARMA;
    private final boolean wins = FakePlayersConfig.FAKE_PLAYER_KILL_PVP;
    private final Player killer = WorldTestObjects.player(0x7ffe_0201);

    private record Outcome(int karma, int murders, int won) {}

    @BeforeEach
    void set() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        FakePlayersConfig.FAKE_PLAYER_KILL_KARMA = true;
        FakePlayersConfig.FAKE_PLAYER_KILL_PVP = true;
    }

    @AfterEach
    void restore() {
        FakePlayersConfig.FAKE_PLAYER_KILL_KARMA = murders;
        FakePlayersConfig.FAKE_PLAYER_KILL_PVP = wins;
    }

    @ParameterizedTest(name = "flagged {0}, with karma {1}: karma {2}, murders {3}, won {4}")
    @CsvSource({"0, 0, 720, 1, 0", "1, 0, 0, 0, 1", "0, 100, 0, 0, 1", "1, 100, 0, 0, 1"})
    void doDie_shouldCountAsTheDeathOfAPlayer(int flag, int karma, int karmaOfTheKiller, int murders, int won) {
        assertThat(kill(flag, karma)).isEqualTo(new Outcome(karmaOfTheKiller, murders, won));
    }

    @Test
    void doDie_shouldMakeNoMurderer_whenTheServerSaysSo() {
        FakePlayersConfig.FAKE_PLAYER_KILL_KARMA = false;

        assertThat(kill(0, 0)).isEqualTo(new Outcome(0, 0, 0));
    }

    @Test
    void doDie_shouldMakeNoMurderer_inAnArena() {
        when(killer.isInsideZone(ZoneId.PVP)).thenReturn(true);

        assertThat(kill(0, 0)).isEqualTo(new Outcome(0, 0, 0));
    }

    private Outcome kill(int flag, int karma) {
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));
        try (MockedStatic<ZoneManager> manager = mockStatic(ZoneManager.class);
                MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
                MockedStatic<CharInfoTable> names = mockStatic(CharInfoTable.class)) {
            manager.when(ZoneManager::getInstance).thenReturn(zones);
            instances.when(InstanceManager::getInstance).thenReturn(mock(InstanceManager.class));
            // The template of a fake player asks whether its name is taken.
            names.when(CharInfoTable::getInstance).thenReturn(mock(CharInfoTable.class));
            return WorldLoopExtension.callInPass(() -> {
                final FakePlayer victim = new FakePlayer();
                victim.setScriptValue(flag);
                Karma.set(victim, karma);
                victim.doDie(killer);
                return new Outcome(Karma.of(killer), Kills.murders(killer), Kills.won(killer));
            });
        }
    }

    private static final class FakePlayer extends Attackable {
        private final CreatureAI ai = mock(CreatureAI.class);

        private FakePlayer() {
            super(template());
        }

        private static NpcTemplate template() {
            final NpcTemplate template =
                    new NpcTemplate(new StatSet(Map.of("id", 80_000, "baseHpMax", 1_000, "fakePlayer", true)));
            template.setSkills(Map.of());
            template.setParameters(new StatSet());
            return template;
        }

        @Override
        public CreatureAI getAI() {
            return ai;
        }

        @Override
        public void doItemDrop(Creature mainDamageDealer) {}
    }
}
