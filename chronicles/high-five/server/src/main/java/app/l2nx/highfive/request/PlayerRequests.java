/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.request;

import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** A player is part of one request at a time, as the one who asks or as the one who is asked. */
@Component
public class PlayerRequests implements PlayerLifecycle {
    private static final ComponentKey<OpenRequest> OPEN_REQUEST = ComponentKey.of(OpenRequest.class);
    private static final Duration TIME_TO_ANSWER = Duration.ofSeconds(15);

    /**
     * For the older requests, which keep their state themselves. Tells the asking player why not. Who is on the block list of the other one is turned away first, so that they cannot
     * keep them busy.
     */
    public static boolean mayAsk(Player asking, Player asked) {
        final MessageShown refusal;
        if (BlockList.isBlocked(asked, asking)) {
            refusal = MessageShown.builder(MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST)
                    .text(asked.getName())
                    .build();
        } else if (asking.isProcessingRequest()) {
            refusal = MessageShown.of(MessageKey.WAITING_FOR_ANOTHER_REPLY);
        } else if (asked.isProcessingRequest()) {
            refusal = MessageShown.builder(MessageKey.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER)
                    .text(asked.getName())
                    .build();
        } else {
            return true;
        }
        asking.tell(refusal);
        return false;
    }

    /** @return {@code false} when it is not possible now; the asking player knows why */
    public static boolean ask(Player asking, Player asked, PlayerRequest request) {
        if (!mayAsk(asking, asked)) {
            return false;
        }
        final long expiresAt = GameTime.ticks() + (TIME_TO_ANSWER.toSeconds() * GameTime.TICKS_PER_SECOND);
        OPEN_REQUEST.attach(asking, new OpenRequest(asked.getObjectId(), false, request, expiresAt));
        OPEN_REQUEST.attach(asked, new OpenRequest(asking.getObjectId(), true, request, expiresAt));
        return true;
    }

    /** Of the requests of this slice; {@link Player#isProcessingRequest()} knows the older ones as well. */
    public static boolean isOpen(Player player) {
        return openOf(player) != null;
    }

    /**
     * The asked player answers, whatever the answer is: both are free again.
     *
     * @return {@code null} when nobody asks for this, or the answer comes too late
     */
    public static <R extends PlayerRequest> ReceivedRequest<R> take(Player asked, Class<R> kind) {
        final OpenRequest open = openOf(asked);
        if ((open == null) || !open.answers() || !kind.isInstance(open.request())) {
            return null;
        }
        final Player asking = World.getPlayer(open.partner());
        end(asked);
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
}
