/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.combat.Hostility;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** What the client of a viewer gets for each kind of NPC, byte by byte. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcSightTest {
    private static final Map<String, Object> BASE = Map.of(
            "id", 20_545,
            "baseHpMax", 1_000,
            "baseRunSpd", 160.0,
            "baseWalkSpd", 60.0,
            "basePAtkSpd", 253,
            "collisionRadius", 9.5f,
            "collisionHeight", 24.25f,
            "rhandId", 15,
            "lhandId", 18,
            "weaponEnchant", 4);

    private final Player viewer = mock(Player.class);
    private final List<String> received = new ArrayList<>();
    private MockedStatic<Hostility> hostility;
    private MockedStatic<InstanceManager> instances;
    private boolean levels;

    @BeforeEach
    void setUp() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        hostility = mockStatic(Hostility.class);
        final InstanceManager manager = mock(InstanceManager.class);
        when(manager.getInstance(anyInt())).thenReturn(mock(Instance.class));
        instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        levels = NpcConfig.SHOW_NPC_LEVEL;
        final ClientPort port = mock(ClientPort.class);
        when(viewer.getPort()).thenReturn(port);
        doAnswer(call -> received.add(bytes(call.<ServerPacket>getArgument(0)
                        .serialize(mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT))))
                .when(viewer)
                .sendPacket(any(ServerPacket.class));
        doAnswer(call -> new P267Mappers(List.of(), List.of(new ReplicationMappers()))
                                .serialize(
                                        call.getArgument(0), mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                                .stream()
                                .map(NpcSightTest::bytes)
                                .map(received::add)
                                .toList())
                .when(viewer)
                .tell(any(ViewEvent.class));
    }

    @AfterEach
    void tearDown() {
        NpcConfig.SHOW_NPC_LEVEL = levels;
        instances.close();
        hostility.close();
    }

    private static final String PLACE = "56e9feff" + "dff00300" + "e0f3ffff" + "00400000";
    private static final String SIZE = "0000000000002340" + "0000000000403840";
    private static final String ONE = "01000000";
    private static final String NONE = "00000000";
    private static final String NO_TEXT = "0000";
    private static final String RUN_AND_WALK = "a0000000" + "3c000000";
    private static final String MULTIPLIERS = "e17a14ae47e1ea3f" + "0000002081a2ed3f";

    /** What stands between the brackets differs by the case; the others take {@link #USUAL}. */
    private static final String NPC = "0c" + "<handle>" + "81920f00" + "<attackable>" + PLACE + NONE
            + NONE + "d5000000" + RUN_AND_WALK.repeat(2) + "<flight>" + MULTIPLIERS + SIZE + "<hands>"
            + "01" + "00000000" + "ffffffff" + "<name>" + "ffffffff" + "<title>" + NONE.repeat(8) + "<medium>" + "00"
            + SIZE + "<glow>" + "<flies>" + NONE.repeat(2) + "<targetable><named>" + NONE.repeat(2);

    private static final Map<String, String> USUAL = Map.ofEntries(
            entry("<attackable>", NONE),
            entry("<flight>", NONE.repeat(4)),
            entry("<hands>", "0f000000" + NONE + "12000000"),
            entry("<name>", NO_TEXT),
            entry("<title>", NO_TEXT),
            entry("<medium>", "00"),
            entry("<glow>", "04000000"),
            entry("<flies>", NONE),
            entry("<targetable>", "01"),
            entry("<named>", "01"));

    private static final String IMMOBILE = "92" + "<handle>" + "81920f00" + "<name>" + "<attackable>" + PLACE
            + "000000000000f03f".repeat(2) + SIZE + "<hp>" + ONE + NONE;

    static Stream<Arguments> kinds() {
        final Function<NpcTemplate, Npc> monster = Monster::new;
        final Function<NpcTemplate, Npc> folk = Folk::new;
        final Function<NpcTemplate, Npc> trap = template -> new Trap(template, 0, 5_000) {
            @Override
            public boolean isVisibleFor(Player player) {
                return true;
            }
        };
        return Stream.of(
                arguments("monster", monster, Map.of(), false, frame(NPC, Map.of())),
                arguments("attackable", monster, Map.of(), true, frame(NPC, Map.of("<attackable>", ONE))),
                arguments(
                        "named by the server",
                        folk,
                        Map.of(
                                "name",
                                "Smith",
                                "usingServerSideName",
                                true, //
                                "title",
                                "Guild",
                                "usingServerSideTitle",
                                true),
                        false,
                        frame(NPC, Map.of("<name>", utf16("Smith"), "<title>", utf16("Guild")))),
                arguments(
                        "neither named nor selectable",
                        folk,
                        Map.of("showName", false, "targetable", false),
                        false,
                        frame(NPC, Map.of("<named>", "00", "<targetable>", "00"))),
                arguments(
                        "flying",
                        monster,
                        Map.of("flying", true),
                        false,
                        frame(NPC, Map.of("<flight>", RUN_AND_WALK.repeat(2), "<medium>", "02", "<flies>", ONE))),
                arguments(
                        "trap",
                        trap,
                        Map.of("rhandId", 0, "lhandId", 0, "weaponEnchant", 0),
                        true,
                        frame(NPC, Map.of("<attackable>", ONE, "<hands>", NONE.repeat(3), "<glow>", NONE))),
                arguments(
                        "immobile",
                        folk,
                        Map.of("baseRunSpd", 0.0, "name", "Ward", "usingServerSideName", true),
                        false,
                        frame(IMMOBILE, Map.of("<name>", utf16("Ward"), "<hp>", NONE.repeat(2)))),
                arguments(
                        "immobile and attackable",
                        folk,
                        Map.of("baseRunSpd", 0.0),
                        true,
                        frame(IMMOBILE, Map.of("<attackable>", ONE, "<hp>", NONE + "c2010000"))));
    }

    private static String frame(String layout, Map<String, String> changes) {
        String frame = layout;
        for (Map.Entry<String, String> change : changes.entrySet()) {
            frame = frame.replace(change.getKey(), change.getValue());
        }
        for (Map.Entry<String, String> usual : USUAL.entrySet()) {
            frame = frame.replace(usual.getKey(), usual.getValue());
        }
        return frame;
    }

    private static String utf16(String text) {
        return HexFormat.of().formatHex((text + "\0").getBytes(StandardCharsets.UTF_16LE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kinds")
    void sendInfo_shouldGiveTheClientEveryFieldInItsPlace(
            String name,
            Function<NpcTemplate, Npc> kind,
            Map<String, Object> changes,
            boolean attackable,
            String frame) {
        assertThat(sight(kind, changes, attackable)).containsExactly(frame);
    }

    @Test
    void sendInfo_shouldPutTheLevelIntoTheTitle_whenTheServerIsSetToShowIt() {
        NpcConfig.SHOW_NPC_LEVEL = true;

        assertThat(sight(Monster::new, Map.of("level", 40), false).getFirst()).contains(utf16("Lv 40"));
    }

    @Test
    void broadcastInfo_shouldMakeTwoFrames_whenTheClickOfSomeAttacksIt() {
        final RecordingPort enemy = new RecordingPort();
        final RecordingPort friend = new RecordingPort();
        final RecordingPort anotherFriend = new RecordingPort();

        broadcast(Map.of(friend, false, enemy, true, anotherFriend, false));

        assertThat(enemy.events()).singleElement().extracting("attackable").isEqualTo(true);
        assertThat(friend.events()).singleElement().extracting("attackable").isEqualTo(false);
        assertThat(anotherFriend.events().getFirst()).isSameAs(friend.events().getFirst());
    }

    @ParameterizedTest(name = "attackable {0}")
    @ValueSource(booleans = {true, false})
    void broadcastInfo_shouldMakeOneFrame_whenAllHaveTheSameAnswer(boolean attackable) {
        final RecordingPort one = new RecordingPort();
        final RecordingPort other = new RecordingPort();

        broadcast(Map.of(one, attackable, other, attackable));

        assertThat(one.events()).singleElement().extracting("attackable").isEqualTo(attackable);
        assertThat(other.events().getFirst()).isSameAs(one.events().getFirst());
    }

    @Test
    void broadcastInfo_shouldCalculateNothing_whenNobodyLooks() {
        final Monster unseen = WorldLoopExtension.callInPass(() -> spy(new Monster(template(Map.of()))));

        WorldLoopExtension.runInPass(unseen::broadcastInfo);

        verify(unseen, never()).getMovementSpeedMultiplier();
    }

    private void broadcast(Map<RecordingPort, Boolean> answers) {
        final List<Player> viewers = new ArrayList<>();
        answers.forEach((port, attacks) -> {
            final Player player = mock(Player.class);
            when(player.getPort()).thenReturn(port);
            hostility.when(() -> Hostility.attacksOnClick(eq(player), any())).thenReturn(attacks);
            viewers.add(player);
        });
        WorldLoopExtension.runInPass(() -> new Monster(template(Map.of())) {
            @Override
            public void forEachViewer(Consumer<Player> action) {
                viewers.forEach(action);
            }

            @Override
            public void forEachViewerPort(Consumer<ClientPort> action) {
                answers.keySet().forEach(action);
            }
        }.broadcastInfo());
    }

    private static NpcTemplate template(Map<String, Object> changes) {
        final Map<String, Object> values = new HashMap<>(BASE);
        values.putAll(changes);
        final NpcTemplate template = new NpcTemplate(new StatSet(values));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        return template;
    }

    private List<String> sight(Function<NpcTemplate, Npc> kind, Map<String, Object> changes, boolean attackable) {
        received.clear();
        hostility.when(() -> Hostility.attacksOnClick(any(), any())).thenReturn(attackable);
        WorldLoopExtension.runInPass(() -> {
            final Npc npc = kind.apply(template(changes));
            npc.setXYZ(-71_338, 258_271, -3_104);
            npc.setHeading(16_384);
            final String handle = ByteBufUtil.hexDump(Unpooled.buffer().writeIntLE(npc.getObjectId()));
            npc.sendInfo(viewer);
            received.replaceAll(frame -> frame.replaceFirst(handle, "<handle>"));
        });
        return List.copyOf(received);
    }

    private static String bytes(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
