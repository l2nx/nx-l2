/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.fishing.view.FishFought;
import app.l2nx.highfive.fishing.view.FishFought.Action;
import app.l2nx.highfive.fishing.view.FishFought.Outcome;
import app.l2nx.highfive.fishing.view.FishHooked;
import app.l2nx.highfive.fishing.view.FishHooked.Difficulty;
import app.l2nx.highfive.fishing.view.LineCast;
import app.l2nx.highfive.fishing.view.LineReeledIn;
import app.l2nx.highfive.mechanics.fishing.FishGroup;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.view.Bookmark;
import app.l2nx.highfive.teleport.view.BookmarksShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FishingAndBookmarkMappersTest {
    private static final P267Mappers MAPPERS = new P267Mappers(List.of(
            new BookmarksShownMapper(),
            new FishFoughtMapper(),
            new FishHookedMapper(),
            new LineCastMapper(),
            new LineReeledInMapper()));
    private static final String HANDLE = "07000000";
    private static final Bookmark BOOKMARK =
            Bookmark.builder().id(1).x(2).y(-3).z(4).name("A").icon(5).tag("B").build();

    @ParameterizedTest
    @MethodSource("events")
    void event_shouldBeItsFrame(ViewEvent event, String expected) {
        assertThat(WorldLoopExtension.callInPass(() -> wire(event))).isEqualTo(expected);
    }

    static Stream<Arguments> events() {
        return Stream.of(
                argumentSet(
                        "line cast",
                        new LineCast(7, FishGroup.HARD_WIDE, new Location(1, -2, 3), true),
                        "fe1e00" + HANDLE + "07000000" + "01000000" + "feffffff" + "03000000" + "01" + "00"),
                argumentSet("fish caught", new LineReeledIn(7, true), "fe1f00" + HANDLE + "01"),
                argumentSet("line empty", new LineReeledIn(7, false), "fe1f00" + HANDLE + "00"),
                argumentSet("beginner", hooked(Difficulty.BEGINNER), hookedFrame("00")),
                argumentSet("normal", hooked(Difficulty.NORMAL), hookedFrame("01")),
                argumentSet("upper", hooked(Difficulty.UPPER), hookedFrame("02")),
                argumentSet("a second passed", fought(null, null), foughtFrame("00", "00")),
                argumentSet("pumped", fought(Action.PUMPING, Outcome.HURT), foughtFrame("01", "01")),
                argumentSet("reeled badly", fought(Action.REELING, Outcome.HEALED), foughtFrame("02", "02")),
                argumentSet(
                        "bookmarks",
                        new BookmarksShown(9, List.of(BOOKMARK)),
                        "fe8400" + "00000000" + "09000000" + "01000000" + "01000000" + "02000000" + "fdffffff"
                                + "04000000" + "41000000" + "05000000" + "42000000"));
    }

    private static FishHooked hooked(Difficulty difficulty) {
        return new FishHooked(7, 30, 500, true, false, difficulty);
    }

    private static String hookedFrame(String difficulty) {
        return "fe2700" + HANDLE + "1e000000" + "f4010000" + "01" + difficulty + "00";
    }

    private static FishFought fought(Action action, Outcome outcome) {
        return FishFought.builder()
                .handle(7)
                .secondsLeft(30)
                .health(500)
                .deceptive(true)
                .action(action)
                .outcome(outcome)
                .penalty(6)
                .build();
    }

    private static String foughtFrame(String outcome, String action) {
        return "fe2800" + HANDLE + "1e000000" + "f4010000" + "00" + outcome + action + "06000000" + "01";
    }

    private static String wire(ViewEvent event) {
        final ByteBuf frame = MAPPERS.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
