/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.form.ZoneNPoly;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExServerPrimitive;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.network.codec.PacketWriter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminZoneTest {
    private static final int HEIGHT = -3500;
    private static final int LARGEST_PACKET = 65_535;

    private final Player gameMaster = mock(Player.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private final HtmCache pages = mock(HtmCache.class);
    private MockedStatic<ZoneManager> zoneBridge;
    private MockedStatic<HtmCache> pageBridge;

    @BeforeEach
    void standInTheZones() {
        when(gameMaster.getZ()).thenReturn(HEIGHT);
        when(pages.getHtm(any(), anyString())).thenReturn("<html></html>");
        zoneBridge = mockStatic(ZoneManager.class);
        zoneBridge.when(ZoneManager::getInstance).thenReturn(zones);
        pageBridge = mockStatic(HtmCache.class);
        pageBridge.when(HtmCache::getInstance).thenReturn(pages);
    }

    @AfterEach
    void releaseManagers() {
        zoneBridge.close();
        pageBridge.close();
    }

    @Nested
    class ZoneVisual {
        @Test
        void onCommand_shouldDrawEveryEdgeAndLayNoItem_whenAnEdgeIsVeryLong() {
            final ZoneType hellbound = zone(new ZoneNPoly(
                    new int[] {-32768, 32768, 32768, -32768},
                    new int[] {229376, 229376, 262143, 262143},
                    -30000,
                    30000));
            when(zones.getZoneById(40101)).thenReturn(hellbound);

            try (MockedStatic<GroundItem> items = mockStatic(GroundItem.class)) {
                run("admin_zone_visual 40101");
                items.verifyNoInteractions();
            }

            assertThat(green(drawings()))
                    .containsExactlyInAnyOrder(
                            new Line(-32768, 229376, HEIGHT, 32768, 229376, HEIGHT),
                            new Line(32768, 229376, HEIGHT, 32768, 262143, HEIGHT),
                            new Line(32768, 262143, HEIGHT, -32768, 262143, HEIGHT),
                            new Line(-32768, 262143, HEIGHT, -32768, 229376, HEIGHT));
        }

        /** As many as lie over each other in the datapack at most. */
        @Test
        void onCommand_shouldSplitTheLinesOverThePackets_whenOneCannotHoldThem() {
            final int[] corners = new int[44];
            final ZoneType zone = zone(new ZoneNPoly(corners, corners, -30000, 30000));
            when(zones.getZones(gameMaster)).thenReturn(Collections.nCopies(44, zone));
            when(zones.getSpawnTerritories(gameMaster))
                    .thenReturn(List.of(new NpcSpawnTerritory("territory", new ZoneCuboid(0, 10, 0, 10, -100, 100))));

            run("admin_zone_visual all");

            assertThat(green(drawings())).hasSize((44 * 44) + 4);
            assertThat(drawings())
                    .allSatisfy(drawing -> assertThat(drawing.bytes()).isLessThan(LARGEST_PACKET));
        }
    }

    @Nested
    class ZoneVisualClear {
        @Test
        void onCommand_shouldReplaceEveryDrawing() {
            final ZoneType zone = zone(new ZoneCuboid(0, 10, 0, 10, -100, 100));
            when(zones.getZoneById(1)).thenReturn(zone);
            run("admin_zone_visual 1");
            final List<Drawing> drawn = drawings();

            run("admin_zone_visual_clear");

            final List<Drawing> cleared = drawings().subList(drawn.size(), 2 * drawn.size());
            assertThat(cleared)
                    .extracting(Drawing::name)
                    .containsExactlyElementsOf(drawn.stream().map(Drawing::name).toList());
            assertThat(cleared)
                    .allSatisfy(drawing -> assertThat(drawing.black()).isEqualTo(1));
            assertThat(green(cleared)).isEmpty();
        }
    }

    private static ZoneType zone(ZoneForm form) {
        return WorldLoopExtension.callInPass(() -> {
            final ZoneType zone = new ScriptZone(1);
            zone.setZone(form);
            return zone;
        });
    }

    private void run(String command) {
        WorldLoopExtension.runInPass(() -> new AdminZone().onCommand(command, gameMaster));
    }

    private static List<Line> green(List<Drawing> drawings) {
        return drawings.stream().flatMap(drawing -> drawing.green().stream()).toList();
    }

    private List<Drawing> drawings() {
        final ArgumentCaptor<ExServerPrimitive> sent = ArgumentCaptor.forClass(ExServerPrimitive.class);
        verify(gameMaster, atLeastOnce()).sendPacket(sent.capture());
        return sent.getAllValues().stream().map(AdminZoneTest::read).toList();
    }

    private static Drawing read(ExServerPrimitive packet) {
        final ByteBuf frame = Unpooled.buffer();
        packet.writeImpl(null, new PacketWriter(frame));
        final int bytes = frame.readableBytes();
        frame.skipBytes(3);
        final String name = readString(frame);
        frame.skipBytes(5 * Integer.BYTES);
        final int count = frame.readIntLE();
        final List<Line> green = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            assertThat(frame.readByte()).as("a line").isEqualTo((byte) 2);
            readString(frame);
            final int colour = frame.readIntLE() + frame.readIntLE() + frame.readIntLE();
            frame.skipBytes(Integer.BYTES);
            final Line line = new Line(
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE());
            if (colour != 0) {
                green.add(line);
            }
        }
        return new Drawing(name, bytes, count - green.size(), green);
    }

    private static String readString(ByteBuf frame) {
        final StringBuilder text = new StringBuilder();
        for (char next = (char) frame.readShortLE(); next != 0; next = (char) frame.readShortLE()) {
            text.append(next);
        }
        return text.toString();
    }

    private record Line(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {}

    /** @param black the lines nobody sees, far below the ground */
    private record Drawing(String name, int bytes, int black, List<Line> green) {}
}
