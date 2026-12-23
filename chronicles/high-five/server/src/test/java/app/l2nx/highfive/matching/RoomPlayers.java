/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.model.ReentryLocks;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.mockito.MockedStatic;

/** Players in the world, all of them in one region, who remember what they were told. */
public final class RoomPlayers implements AutoCloseable {
    public static final int REGION = 5;

    private final RequestingPlayers world = new RequestingPlayers();
    private final Map<Player, RecordingPort> told = new HashMap<>();
    private final MockedStatic<MapRegionData> regions = mockStatic(MapRegionData.class);
    private final MockedStatic<CharInfoTable> names = mockStatic(CharInfoTable.class);
    private final CharInfoTable handles = mock(CharInfoTable.class);

    public RoomPlayers() {
        final MapRegionData region = mock(MapRegionData.class);
        when(region.getBBs(any())).thenReturn(REGION);
        regions.when(MapRegionData::getInstance).thenReturn(region);
        names.when(CharInfoTable::getInstance).thenReturn(handles);
    }

    public Player enter(String name, int level) {
        final Player player = world.enter(name);
        final int handle = player.getObjectId();
        when(handles.getIdByName(name)).thenReturn(handle);
        final RecordingPort port = new RecordingPort();
        told.put(player, port);
        when(player.getLevel()).thenReturn(level);
        when(player.getPort()).thenReturn(port);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        doAnswer(call -> tell(port, call.getArgument(0))).when(player).tell(any(ViewEvent.class));
        doAnswer(call -> tell(port, MessageShown.of(call.getArgument(0))))
                .when(player)
                .tell(any(MessageKey.class));
        doAnswer(call -> tell(port, ServerTextShown.of(call.getArgument(0))))
                .when(player)
                .tell(any(ServerText.class));
        WorldLoopExtension.runInPass(() -> ReentryLocks.KEY.attach(player, new ReentryLocks()));
        return player;
    }

    private static Object tell(RecordingPort port, ViewEvent event) {
        port.emit(event);
        return null;
    }

    /** The first of them leads it. */
    public static Party party(Player... members) {
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(members));
        when(party.isLeader(members[0])).thenReturn(true);
        for (Player member : members) {
            when(member.isInParty()).thenReturn(true);
            when(member.getParty()).thenReturn(party);
        }
        return party;
    }

    public List<ViewEvent> told(Player player) {
        return told.get(player).events();
    }

    @Override
    public void close() {
        names.close();
        regions.close();
        world.close();
    }
}
