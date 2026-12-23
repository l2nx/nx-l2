/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.NpcRef;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.message.ServerText;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The server remembers which service it opened for a player and at which NPC. The client only says "do it", so each
 * packet of a service asks here first.
 */
public final class NpcServices {
    private static final ComponentKey<OpenServices> OPEN_SERVICES = ComponentKey.of(OpenServices.class);

    private NpcServices() {}

    /** The caller sends the window. */
    public static void open(Player player, NpcService service, Npc npc) {
        OpenServices open = OPEN_SERVICES.get(player);
        if (open == null) {
            open = new OpenServices();
            OPEN_SERVICES.attach(player, open);
        }
        open.put(service, NpcRef.of(npc));
    }

    /**
     * Whether the NPC that opened the service still serves the player: it is there, in reach, and the player is alive and
     * trades with nobody. A player it does not serve is told so. The service stays open afterwards, a player may use it
     * many times.
     */
    public static boolean admits(Player player, NpcService service) {
        return admits(player, service, _ -> true);
    }

    /** @param offers whether the NPC is the one for what the packet names: its own auction, its own castle */
    public static boolean admits(Player player, NpcService service, Predicate<Npc> offers) {
        final boolean served = serves(player, service, offers);
        if (!served) {
            player.tell(ServerText.TALK_TO_THE_NPC_AGAIN);
        }
        return served;
    }

    /** As {@link #admits(Player, NpcService)}, for a caller that tells the player itself. */
    public static boolean serves(Player player, NpcService service) {
        return serves(player, service, _ -> true);
    }

    private static boolean serves(Player player, NpcService service, Predicate<Npc> offers) {
        if (player.isGM()) {
            return true;
        }

        final OpenServices open = OPEN_SERVICES.get(player);
        final NpcRef opener = open == null ? null : open.get(service);
        if (opener == null) {
            RefusalLog.write(player, service, "no NPC opened it");
            return false;
        }

        final Npc npc = opener.find();
        final boolean served =
                (npc != null) && npc.canInteract(player) && !Exchanges.isOpen(player) && offers.test(npc);
        if (!served) {
            RefusalLog.write(player, service, "the NPC " + opener.npcId() + " that opened it does not serve now");
        }
        return served;
    }

    /** @return the NPC that opened the service; {@code null} when none did or it left the world */
    public static Npc npcOf(Player player, NpcService service) {
        final OpenServices open = OPEN_SERVICES.get(player);
        final NpcRef opener = open == null ? null : open.get(service);
        return opener == null ? null : opener.find();
    }

    public static void closeAll(Player player) {
        OPEN_SERVICES.detach(player);
    }

    /** The services NPCs opened for a player; each keeps its own NPC, since two windows may be open at once. */
    private static final class OpenServices {
        private final Map<NpcService, NpcRef> npcs = new EnumMap<>(NpcService.class);

        public void put(NpcService service, NpcRef npc) {
            npcs.put(service, npc);
        }

        /** @return {@code null} when nobody opened it */
        public NpcRef get(NpcService service) {
            return npcs.get(service);
        }
    }
}
