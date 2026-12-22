/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.NpcRef;
import app.l2nx.highfive.npcservice.NpcService;
import java.util.EnumMap;
import java.util.Map;

/** The services NPCs opened for a player; each keeps its own NPC, since two windows may be open at once. */
public final class OpenServices {
    public static final ComponentKey<OpenServices> KEY = ComponentKey.of(OpenServices.class);

    private final Map<NpcService, NpcRef> npcs = new EnumMap<>(NpcService.class);

    public void put(NpcService service, NpcRef npc) {
        npcs.put(service, npc);
    }

    /** @return {@code null} when nobody opened it */
    public NpcRef get(NpcService service) {
        return npcs.get(service);
    }
}
