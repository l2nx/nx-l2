/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.residence.CastleDoorUpgradeRepository;
import app.l2nx.highfive.repository.residence.CastleFunctionRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.network.codec.PacketWriter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ExSendManorListTest {
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    @BeforeEach
    void loadTheCastles() {
        final CastleData data = mock(CastleData.class);
        final List<CastleTemplate> castles = List.of(castle(3, "Giran"), castle(1, "Gludio"), castle(2, "Dion"));
        when(data.getCastles()).thenReturn(castles);
        castles.forEach(castle -> when(data.getCastle(castle.id())).thenReturn(castle));
        bind(CastleData.class, CastleData::getInstance, data);
        final SkillTreeData skillTree = mock(SkillTreeData.class);
        when(skillTree.getAvailableResidentialSkills(anyInt())).thenReturn(List.of());
        bind(SkillTreeData.class, SkillTreeData::getInstance, skillTree);
        bind(SiegeManager.class, SiegeManager::getInstance, mock(SiegeManager.class));
        final CastleManager manager = new CastleManager(
                mock(CastleStateRepository.class),
                mock(CastleFunctionRepository.class),
                mock(CastleDoorUpgradeRepository.class),
                mock(ItemRepository.class),
                mock(JdbcAggregateOperations.class),
                mock(PlayerPersistenceManager.class));
        WorldLoopExtension.runInPass(manager::loadInstances);
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    @Nested
    class WriteImpl {
        // The list comes from the manager itself: a mocked one would hide that it is read-only.
        @Test
        void writeImpl_shouldWriteTheLoadedCastlesByTheirId() {
            final ByteBuf buffer = Unpooled.buffer();

            WorldLoopExtension.runInPass(() -> new ExSendManorList().writeImpl(null, new PacketWriter(buffer)));

            buffer.skipBytes(3);
            final List<Map.Entry<Integer, String>> actual = new ArrayList<>();
            final int count = buffer.readIntLE();
            for (int i = 0; i < count; i++) {
                actual.add(Map.entry(buffer.readIntLE(), readString(buffer)));
            }
            assertThat(actual).containsExactly(Map.entry(1, "gludio"), Map.entry(2, "dion"), Map.entry(3, "giran"));
            assertThat(buffer.isReadable()).isFalse();
        }
    }

    private static CastleTemplate castle(int id, String name) {
        return new CastleTemplate(id, name, List.of());
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private static String readString(ByteBuf buffer) {
        final StringBuilder text = new StringBuilder();
        for (char c = (char) buffer.readShortLE(); c != 0; c = (char) buffer.readShortLE()) {
            text.append(c);
        }

        return text.toString();
    }
}
