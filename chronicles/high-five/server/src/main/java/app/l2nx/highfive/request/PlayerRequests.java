/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.request;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.util.PacketLimit;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** A player is part of one request at a time, as the one who asks or as the one who is asked. */
@Component
public class PlayerRequests implements PlayerLifecycle {
    private static final ComponentKey<OpenRequest> OPEN_REQUEST = ComponentKey.of(OpenRequest.class);
    private static final ComponentKey<Declined> DECLINED = ComponentKey.of(Declined.class);
    private static final Duration TIME_TO_ANSWER = Duration.ofSeconds(15);
    private static final Duration REST_AFTER_A_REFUSAL = Duration.ofSeconds(10);

    /** @return {@code false} when it is not possible now; the asking player knows why */
    public static boolean ask(Player asking, Player asked, PlayerRequest request) {
        final ViewEvent refusal = refusal(asking, asked);
        if (refusal != null) {
            asking.tell(refusal);
            return false;
        }
        // Last: it counts the questions that are really asked.
        if (!asking.getClient().getFloodProtectors().admits(PacketLimit.QUESTION)) {
            asking.tell(ServerText.ASKING_TOO_FAST);
            return false;
        }
        final long expiresAt = in(TIME_TO_ANSWER);
        OPEN_REQUEST.attach(asking, new OpenRequest(asked.getObjectId(), false, request, expiresAt));
        OPEN_REQUEST.attach(asked, new OpenRequest(asking.getObjectId(), true, request, expiresAt));
        return true;
    }

    /** Who is on the block list of the other one is turned away first, so that they cannot keep them busy. */
    private static ViewEvent refusal(Player asking, Player asked) {
        if (BlockLists.isBlocked(asked, asking)) {
            return MessageShown.builder(MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST)
                    .text(asked.getName())
                    .build();
        }
        if (hasJustDeclined(asked, asking)) {
            return ServerTextShown.builder(ServerText.DECLINED_JUST_NOW)
                    .text(asked.getName())
                    .build();
        }
        if (isOpen(asking)) {
            return MessageShown.of(MessageKey.WAITING_FOR_ANOTHER_REPLY);
        }
        return isOpen(asked)
                ? MessageShown.builder(MessageKey.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER)
                        .text(asked.getName())
                        .build()
                : null;
    }

    /** Has asked another player for something, or is asked, whatever it is. */
    public static boolean isOpen(Player player) {
        return openOf(player) != null;
    }

    /**
     * The asked player answers, whatever the answer is: both are free again. Who was declined cannot ask this player again
     * at once, for whatever it is.
     *
     * @return {@code null} when nobody asks for this, or the answer comes too late
     */
    public static <R extends PlayerRequest> ReceivedRequest<R> take(Player asked, Class<R> kind, boolean accepted) {
        final OpenRequest open = openOf(asked);
        if ((open == null) || !open.answers() || !kind.isInstance(open.request())) {
            return null;
        }
        final Player asking = World.getPlayer(open.partner());
        end(asked);
        if (!accepted) {
            decline(asked, open.partner());
        }
        return asking == null ? null : new ReceivedRequest<>(asking, kind.cast(open.request()));
    }

    /** Who comes back is not asked any more, and gets no late answer. */
    @Override
    public void leaving(Player player) {
        end(player);
    }

    private static void end(Player player) {
        final OpenRequest ended = OPEN_REQUEST.get(player);
        if (ended == null) {
            return;
        }
        OPEN_REQUEST.detach(player);
        final Player partner = World.getPlayer(ended.partner());
        final OpenRequest ofPartner = partner == null ? null : OPEN_REQUEST.get(partner);
        if ((ofPartner != null) && (ofPartner.partner() == player.getObjectId())) {
            OPEN_REQUEST.detach(partner);
        }
    }

    private static void decline(Player asked, int asking) {
        Declined declined = DECLINED.get(asked);
        if (declined == null) {
            declined = new Declined(new Int2LongOpenHashMap());
            DECLINED.attach(asked, declined);
        }
        declined.until().values().removeIf((long until) -> until <= GameTime.ticks());
        declined.until().put(asking, in(REST_AFTER_A_REFUSAL));
    }

    private static boolean hasJustDeclined(Player asked, Player asking) {
        final Declined declined = DECLINED.get(asked);
        return (declined != null) && (declined.until().get(asking.getObjectId()) > GameTime.ticks());
    }

    private static long in(Duration time) {
        return GameTime.ticks() + (time.toSeconds() * GameTime.TICKS_PER_SECOND);
    }

    private static OpenRequest openOf(Player player) {
        final OpenRequest open = OPEN_REQUEST.get(player);
        return (open != null) && (open.expiresAt() > GameTime.ticks()) ? open : null;
    }

    /**
     * @param partner handle of the other one
     * @param answers this player is the one who was asked
     * @param expiresAt in ticks of the game time
     */
    private record OpenRequest(int partner, boolean answers, PlayerRequest request, long expiresAt) {}

    /** @param until in ticks of the game time, by the handle of the player who was declined */
    private record Declined(Int2LongMap until) {}
}
