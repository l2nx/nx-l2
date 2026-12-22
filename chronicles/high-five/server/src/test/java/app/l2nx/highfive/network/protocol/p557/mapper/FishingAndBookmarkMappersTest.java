/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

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
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.view.Bookmark;
import app.l2nx.highfive.teleport.view.BookmarksShown;
import app.l2nx.protocol.game.p557.serverpackets.SExUserBookmark;
import app.l2nx.protocol.game.p557.serverpackets.SExUserBookmark.TeleportBookmark;
import app.l2nx.protocol.game.p557.wire.SExFishingEnd;
import app.l2nx.protocol.game.p557.wire.SExFishingHpRegen;
import app.l2nx.protocol.game.p557.wire.SExFishingStart;
import app.l2nx.protocol.game.p557.wire.SExFishingStartCombat;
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
    private static final List<ViewMapping<?>> ROWS = Stream.of(new FishingMappers(), new TeleportMappers())
            .flatMap(table -> table.rows().stream())
            .toList();
    private static final SExFishingStartCombat COMBAT = SExFishingStartCombat.builder()
            .objectId(7)
            .secondsLeft(30)
            .health(500)
            .struggling(true)
            .build();
    private static final SExFishingHpRegen REGEN = SExFishingHpRegen.builder()
            .objectId(7)
            .secondsLeft(30)
            .health(500)
            .penalty(6)
            .deceptive(true)
            .build();

    @ParameterizedTest
    @MethodSource("events")
    void event_shouldBeItsPacket(ViewEvent event, Object packet) {
        assertThat(WorldLoopExtension.callInPass(() -> Rows.packet(ROWS, event)))
                .isEqualTo(packet);
    }

    static Stream<Arguments> events() {
        return Stream.of(
                argumentSet(
                        "line cast",
                        new LineCast(7, FishGroup.HARD_WIDE, new Location(1, -2, 3), true),
                        SExFishingStart.builder()
                                .objectId(7)
                                .fishGroup(7)
                                .x(1)
                                .y(-2)
                                .z(3)
                                .nightLure(true)
                                .build()),
                argumentSet("fish caught", new LineReeledIn(7, true), new SExFishingEnd(7, true)),
                argumentSet("beginner", hooked(Difficulty.BEGINNER), COMBAT),
                argumentSet(
                        "normal",
                        hooked(Difficulty.NORMAL),
                        COMBAT.toBuilder().difficulty(1).build()),
                argumentSet(
                        "upper",
                        hooked(Difficulty.UPPER),
                        COMBAT.toBuilder().difficulty(2).build()),
                argumentSet("a second passed", fought(null, null), REGEN),
                argumentSet(
                        "pumped",
                        fought(Action.PUMPING, Outcome.HURT),
                        REGEN.toBuilder().action(1).outcome(1).build()),
                argumentSet(
                        "resisted",
                        fought(Action.REELING, null),
                        REGEN.toBuilder().action(2).build()),
                argumentSet(
                        "reeled badly",
                        fought(Action.REELING, Outcome.HEALED),
                        REGEN.toBuilder().action(2).outcome(2).build()),
                argumentSet(
                        "bookmark without a tag",
                        new BookmarksShown(
                                9,
                                List.of(Bookmark.builder()
                                        .id(1)
                                        .x(2)
                                        .y(-3)
                                        .z(4)
                                        .name("A")
                                        .icon(5)
                                        .tag("")
                                        .build())),
                        new SExUserBookmark(
                                9,
                                List.of(TeleportBookmark.builder()
                                        .id(1)
                                        .x(2)
                                        .y(-3)
                                        .z(4)
                                        .name("A")
                                        .icon(5)
                                        .build()))));
    }

    private static FishHooked hooked(Difficulty difficulty) {
        return new FishHooked(7, 30, 500, true, false, difficulty);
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
}
