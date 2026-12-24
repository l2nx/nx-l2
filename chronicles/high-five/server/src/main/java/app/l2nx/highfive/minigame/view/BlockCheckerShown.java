/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import java.util.List;

/** What a player of Handy's Block Checker sees of it: the list of the teams before the game, the points in it. */
public sealed interface BlockCheckerShown extends ViewEvent {
    /** The list opens. */
    record Teams(int arena, List<Member> blue, List<Member> red) implements BlockCheckerShown {
        public static Teams of(int arena, List<Player> blue, List<Player> red) {
            return new Teams(
                    arena,
                    blue.stream().map(Member::of).toList(),
                    red.stream().map(Member::of).toList());
        }
    }

    record Member(int handle, String name) {
        public static Member of(Player player) {
            return new Member(player.getObjectId(), player.getName());
        }
    }

    record Joined(Member member, boolean red) implements BlockCheckerShown {}

    record Left(int handle, boolean red) implements BlockCheckerShown {}

    record TeamChanged(int handle, boolean fromRed) implements BlockCheckerShown {}

    /** The client asks whether the player is ready. */
    record ReadyAsked() implements BlockCheckerShown {
        public static final ReadyAsked INSTANCE = new ReadyAsked();
    }

    record StartsIn(int seconds) implements BlockCheckerShown {}

    /** The list closes. */
    record Closed() implements BlockCheckerShown {
        public static final Closed INSTANCE = new Closed();
    }

    record Points(int secondsLeft, int blue, int red) implements BlockCheckerShown {}

    /** What a player has added to the points of its team; the client shows it at the end. */
    record PointsOfPlayer(Points points, int handle, boolean ofRed, int own) implements BlockCheckerShown {}

    record Ended(boolean redWon) implements BlockCheckerShown {}
}
