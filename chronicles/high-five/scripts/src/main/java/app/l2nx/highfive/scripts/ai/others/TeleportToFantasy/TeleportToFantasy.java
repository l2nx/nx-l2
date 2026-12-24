/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.ai.others.TeleportToFantasy;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.GatekeeperPlaces;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The gatekeepers lead to Fantasy Isle, Paddies leads back.
 *
 * @author Mobius
 */
@RequiredArgsConstructor
public final class TeleportToFantasy implements Script {
    private static final int PADDIES = 32378;
    /** The gatekeeper of Rune, the town nearest to the isle. */
    private static final int ILYANA = 31320;

    private static final List<Location> ISLE = List.of(
            new Location(-58752, -56898, -2032),
            new Location(-59716, -57868, -2032),
            new Location(-60691, -56893, -2032),
            new Location(-59720, -55921, -2032));

    private static final CharacterValue CAME_FROM = CharacterValue.named("TeleportToFantasy", "gatekeeper");

    private final Movements movements;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GatekeeperPlaces.BY_NPC_ID.keySet().stream()
                        .mapToInt(Integer::intValue)
                        .toArray())
                .link("TELEPORT", this::leadToTheIsle);
        on.npc(PADDIES).link("TELEPORT", this::leadBack);
    }

    private void leadToTheIsle(Click click) {
        movements.teleport(click.player(), ISLE.get(ClockBridge.random().nextInt(ISLE.size())), 0);
        CAME_FROM.set(click.player(), click.npc().getId());
    }

    private void leadBack(Click click) {
        final Player player = click.player();
        final int returnId = (int) CAME_FROM.of(player);
        if (returnId > 30000) {
            movements.teleport(player, GatekeeperPlaces.BY_NPC_ID.get(returnId), 0);
            CAME_FROM.set(player, 0);
        } else {
            speech.sayInGeneralChat(
                    click.npc(),
                    NpcStringId
                            .IF_YOUR_MEANS_OF_ARRIVAL_WAS_A_BIT_UNCONVENTIONAL_THEN_I_LL_BE_SENDING_YOU_BACK_TO_RUNE_TOWNSHIP_WHICH_IS_THE_NEAREST_TOWN);
            movements.teleport(player, GatekeeperPlaces.BY_NPC_ID.get(ILYANA), 0);
        }
    }
}
