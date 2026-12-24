/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.DialogWindows.FollowedLink;
import app.l2nx.highfive.html.UntypedLinks;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class FollowLinkHandler implements ContextCommandHandler<Player, FollowLink> {
    private final Map<Class<?>, DialogActionHandler<?>> handlers;
    private final UntypedLinks untyped;

    /** Fails the start when two handlers claim one type. */
    FollowLinkHandler(List<DialogActionHandler<?>> handlers, UntypedLinks untyped) {
        this.handlers =
                handlers.stream().collect(Collectors.toMap(DialogActionHandler::actionType, Function.identity()));
        this.untyped = untyped;
    }

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, FollowLink command) {
        final String link = command.link();
        // Before the lookup, so a flood of forged links is throttled before it is logged.
        if (link.isBlank() || !player.getClient().getFloodProtectors().admits(PacketLimit.FOLLOW_LINK)) {
            return;
        }

        if (untyped.followBuiltByClient(player, link)) {
            return;
        }

        final FollowedLink followed = DialogWindows.follow(player, link);
        if (followed == null) {
            untyped.refused(player, link);
            return;
        }

        final Npc npc = offeringNpc(followed);
        // Not logged: the page may still be open when the player has run too far or the NPC is gone.
        if ((followed.npcHandle() != 0) && ((npc == null) || !canReach(player, npc))) {
            return;
        }

        final DialogActionHandler<?> handler = handlers.get(followed.action().getClass());
        if (handler == null) {
            untyped.follow(player, npc, link);
        } else if (npc == null) {
            if (!handler.needsNpc()) {
                follow(handler, player, null, followed);
            }
        } else {
            try {
                if (npc.answers(player)) {
                    follow(handler, player, npc, followed);
                }
            } finally {
                // The client waits for an answer after a click on the page of an NPC.
                player.getPort().emit(ActionCancelled.INSTANCE);
            }
        }
    }

    /** @return {@code null} when it left the world; its handle may name another NPC by now */
    private static Npc offeringNpc(FollowedLink followed) {
        final WorldObject offering = World.findObject(followed.npcHandle());
        return ((offering != null) && offering.isNpc() && (offering.getId() == followed.npcId()))
                ? offering.asNpc()
                : null;
    }

    private static boolean canReach(Player player, Npc npc) {
        return !npc.isDead()
                && (player.getInstanceId() == npc.getInstanceId())
                && (player.calculateDistance3D(npc) <= Npc.INTERACTION_DISTANCE);
    }

    private static <A extends DialogAction> void follow(
            DialogActionHandler<A> handler, Player player, Npc npc, FollowedLink link) {
        handler.follow(player, npc, handler.actionType().cast(link.action()), link.input());
    }
}
