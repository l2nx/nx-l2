/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.door;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DoorsTest {
    /** A door that closes itself would go on in the next test. */
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int STAYS_OPEN = -1;

    private final DoorData data = mock(DoorData.class);
    private MockedStatic<DoorData> doors;

    @BeforeEach
    void bindTheDoors() {
        doors = mockStatic(DoorData.class);
        doors.when(DoorData::getInstance).thenReturn(data);
    }

    @AfterEach
    void release() {
        doors.close();
    }

    /** A closed door of the world. */
    private Door door(int id, int closeSeconds) {
        final DoorTemplate template = mock(DoorTemplate.class);
        when(template.getCloseTime()).thenReturn(closeSeconds);
        final Door door = mock(Door.class);
        when(door.getId()).thenReturn(id);
        when(door.getTemplate()).thenReturn(template);
        doCallRealMethod().when(door).isOpen();
        doCallRealMethod().when(door).setOpen(anyBoolean());
        when(data.getDoor(id)).thenReturn(door);
        return door;
    }

    private void group(Door... members) {
        final Set<Integer> ids = new LinkedHashSet<>();
        for (Door member : members) {
            ids.add(member.getId());
            when(member.getGroupName()).thenReturn("gate");
        }
        when(data.getDoorsByGroup("gate")).thenReturn(ids);
    }

    private static void open(Door door) {
        WorldLoopExtension.runInPass(() -> Doors.open(door));
    }

    private static void close(Door door) {
        WorldLoopExtension.runInPass(() -> Doors.close(door));
    }

    private static List<Boolean> areOpen(Door... asked) {
        return WorldLoopExtension.callInPass(
                () -> Arrays.stream(asked).map(Door::isOpen).toList());
    }

    @Test
    void open_shouldShowTheDoor_onlyWhenItWasClosed() {
        final Door door = door(1, STAYS_OPEN);

        open(door);
        open(door);

        assertThat(areOpen(door)).containsExactly(true);
        verify(door).broadcastStatusUpdate();
    }

    @Test
    void open_shouldCloseTheDoorAgain_afterItsTime() {
        final Door door = door(1, 10);

        open(door);
        WorldLoopExtension.passAfter(Duration.ofSeconds(9));
        assertThat(areOpen(door)).containsExactly(true);
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        assertThat(areOpen(door)).containsExactly(false);
    }

    @Test
    void open_shouldGiveAnOpenDoorItsWholeTimeAgain() {
        final Door door = door(1, 10);

        open(door);
        WorldLoopExtension.passAfter(Duration.ofSeconds(9));
        open(door);
        WorldLoopExtension.passAfter(Duration.ofSeconds(9));
        assertThat(areOpen(door)).containsExactly(true);
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        assertThat(areOpen(door)).containsExactly(false);
    }

    @Test
    void close_shouldForgetTheTimeOfTheFirstOpening() {
        final Door door = door(1, 10);

        open(door);
        WorldLoopExtension.passAfter(Duration.ofSeconds(5));
        close(door);
        open(door);
        WorldLoopExtension.passAfter(Duration.ofSeconds(6));

        assertThat(areOpen(door)).containsExactly(true);
    }

    @Test
    void open_shouldOpenTheWholeGroup_whichClosesTogether() {
        final Door left = door(1, 10);
        final Door right = door(2, 10);
        group(left, right);

        open(right);
        assertThat(areOpen(left, right)).containsExactly(true, true);
        WorldLoopExtension.passAfter(Duration.ofSeconds(10));

        assertThat(areOpen(left, right)).containsExactly(false, false);
    }

    @Test
    void open_shouldMoveTheDoorThatHangsOnIt_asItsDataSays() {
        final Door master = door(1, STAYS_OPEN);
        final Door child = door(2, STAYS_OPEN);
        when(master.getChildId()).thenReturn(2);
        when(child.getTemplate().getMasterDoorOpen()).thenReturn((byte) 1);
        when(child.getTemplate().getMasterDoorClose()).thenReturn((byte) -1);

        open(master);
        assertThat(areOpen(master, child)).containsExactly(true, true);
        close(master);

        assertThat(areOpen(master, child)).containsExactly(false, false);
    }

    @Test
    void open_shouldNotCloseTheDoorOfAHall_byItself() {
        final Door door = door(1, 10);
        when(door.getTemplate().getClanHallId()).thenReturn(22);

        open(door);
        WorldLoopExtension.passAfter(Duration.ofSeconds(20));

        assertThat(areOpen(door)).containsExactly(true);
    }

    /** The first wait is the other way round: a closed door waits its closing time before it opens. */
    @Test
    void startClock_shouldOpenAndCloseTheDoor_byItsTimes() {
        final Door door = door(1, 15);
        when(door.getTemplate().getOpenTime()).thenReturn(20);
        when(door.isOpenableByTime()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> Doors.startClock(door));

        assertThat(secondsUntilItMoves(door)).as("closed at first").isEqualTo(15);
        assertThat(secondsUntilItMoves(door)).as("open").isEqualTo(15);
        assertThat(secondsUntilItMoves(door)).as("closed").isEqualTo(20);
        assertThat(secondsUntilItMoves(door)).as("open again").isEqualTo(15);
    }

    private static int secondsUntilItMoves(Door door) {
        final List<Boolean> before = areOpen(door);
        int seconds = 0;
        while (areOpen(door).equals(before) && (seconds < 60)) {
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            seconds++;
        }
        return seconds;
    }
}
