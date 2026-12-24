/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class InstancePlacesTest {
    private static final int ID = 300_001;
    private static final int HANDLE = 0x7ffe_1001;
    private static final Location INSIDE = new Location(-88_000, -220_000, -7_900);
    private static final Location EXIT = new Location(183_000, -81_000, -5_300);

    private final InstanceManager instances = mock(InstanceManager.class);
    private final MapRegionData regions = mock(MapRegionData.class);
    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final MockedStatic<MapRegionData> maps = mockStatic(MapRegionData.class);
    private final Player player = mock(Player.class);
    private Instance instance;
    private Location stands = INSIDE;

    @BeforeEach
    void setUp() {
        managers.when(InstanceManager::getInstance).thenReturn(instances);
        maps.when(MapRegionData::getInstance).thenReturn(regions);
        instance = WorldLoopExtension.callInPass(() -> new Instance(ID));
        when(instances.getInstance(ID)).thenReturn(instance);
        when(player.getObjectId()).thenReturn(HANDLE);
        when(player.changedState(any())).thenReturn(new ChangedState());
        when(player.getX()).thenAnswer(_ -> stands.getX());
        when(player.getY()).thenAnswer(_ -> stands.getY());
        when(player.getZ()).thenAnswer(_ -> stands.getZ());
        doAnswer(call -> stands = new Location(call.getArgument(0), call.getArgument(1), call.getArgument(2)))
                .when(player)
                .setXYZ(anyInt(), anyInt(), anyInt());
        isIn(ID);
        WorldLoopExtension.runInPass(() -> instance.addPlayer(HANDLE));
    }

    @AfterEach
    void close() {
        managers.close();
        maps.close();
    }

    @Test
    void toSave_shouldBeTheExit_whileThePlayerIsInside() {
        hasAnExit();

        assertThat(saved()).isEqualTo(EXIT);
    }

    @Test
    void toSave_shouldBeOneTown_howeverOftenItIsAsked_whenTheInstanceHasNoExit() {
        when(regions.getNearestTownRespawn(player)).thenReturn(new Location(1, 2, 3), new Location(4, 5, 6));

        assertThat(saved()).isEqualTo(new Location(1, 2, 3));
        assertThat(saved()).isEqualTo(new Location(1, 2, 3));
    }

    @Test
    void toSave_shouldBeWhereThePlayerStands_inTheOpenWorld() {
        isIn(0);

        assertThat(saved()).isEqualTo(INSIDE);
    }

    /** What is stored stays outside until the player is in the world: its client may never come so far. */
    @Test
    void comeBack_shouldPutThePlayerWhereItLeft_andKeepTheExitStored() {
        leavesAndIsLoadedAgain();

        final boolean actual = call(() -> InstancePlaces.comeBack(player, instance));

        assertThat(actual).isTrue();
        assertThat(stands).isEqualTo(INSIDE);
        assertThat(saved()).isEqualTo(EXIT);
    }

    @Test
    void comeBack_shouldLeaveThePlayerOutside_whenTheInstanceDoesNotKnowIt() {
        isIn(0);
        stands = EXIT;

        final boolean actual = call(() -> InstancePlaces.comeBack(player, instance));

        assertThat(actual).isFalse();
        assertThat(stands).isEqualTo(EXIT);
        assertThat(call(() -> instance.containsPlayer(HANDLE))).isFalse();
    }

    @Test
    void closedSince_shouldBeTheExit_whenTheInstanceClosedWhileTheClientLoaded() {
        leavesAndIsLoadedAgain();
        call(() -> InstancePlaces.comeBack(player, instance));
        when(instances.getInstance(ID)).thenReturn(null);

        assertThat(call(() -> InstancePlaces.closedSince(player))).isEqualTo(EXIT);
    }

    @Test
    void closedSince_shouldBeNothing_forWhoIsInItsInstanceAgain() {
        leavesAndIsLoadedAgain();
        call(() -> InstancePlaces.comeBack(player, instance));
        isIn(ID);

        assertThat(call(() -> InstancePlaces.closedSince(player))).isNull();
        assertThat(saved()).isEqualTo(EXIT);
    }

    private void leavesAndIsLoadedAgain() {
        hasAnExit();
        WorldLoopExtension.runInPass(() -> InstancePlaces.leave(player, stands));
        isIn(0);
        stands = EXIT;
    }

    private void hasAnExit() {
        WorldLoopExtension.runInPass(() -> instance.setExitLoc(EXIT));
    }

    private void isIn(int id) {
        when(player.getInstanceId()).thenReturn(id);
    }

    private ILocational saved() {
        return call(() -> InstancePlaces.toSave(player, stands));
    }

    private static <T> T call(Supplier<T> question) {
        return WorldLoopExtension.callInPass(question);
    }
}
