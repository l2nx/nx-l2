/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.ai.others.CastleTeleporter;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The Mass Gatekeeper of a castle brings everybody in the room to the inner castle, a while after somebody asks for it.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class CastleTeleporter implements Script {
    private static final int[] MASS_GATEKEEPERS = {
        35095, // Mass Gatekeeper (Gludio)
        35137, // Mass Gatekeeper (Dion)
        35179, // Mass Gatekeeper (Giran)
        35221, // Mass Gatekeeper (Oren)
        35266, // Mass Gatekeeper (Aden)
        35311, // Mass Gatekeeper (Innadril)
        35355, // Mass Gatekeeper (Goddard)
        35502, // Mass Gatekeeper (Rune)
        35547, // Mass Gatekeeper (Schuttgart)
    };

    private static final Duration DELAY = Duration.ofSeconds(30);
    private static final Duration DELAY_WITHOUT_TOWERS = Duration.ofMinutes(8);

    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Passage> passages = ScriptState.of(Passage.class, Passage::new);

    private static final class Passage {
        private boolean isComing;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MASS_GATEKEEPERS).firstTalk(this::welcome).link("TELEPORT_START", this::begin);
    }

    private void welcome(Talk talk) {
        final Npc gatekeeper = talk.npc();
        if (passages.of(gatekeeper).isComing) {
            talk.open("teleporter-03.html");
        } else {
            talk.open(haveTowersFallen(gatekeeper) ? "teleporter-02.html" : "teleporter-01.html");
        }
    }

    private void begin(Click click) {
        final Npc gatekeeper = click.npc();
        final Passage passage = passages.of(gatekeeper);
        if (!passage.isComing) {
            passage.isComing = true;
            final Duration delay = haveTowersFallen(gatekeeper) ? DELAY_WITHOUT_TOWERS : DELAY;
            timers.with(gatekeeper).after(delay, () -> bringEverybody(gatekeeper));
        }
        click.open("teleporter-03.html");
    }

    private void bringEverybody(Npc gatekeeper) {
        final Castle castle = gatekeeper.getCastle();
        castle.oustAllPlayers();
        passages.of(gatekeeper).isComing = false;
        speech.shoutInRegion(
                gatekeeper,
                NpcStringId.THE_DEFENDERS_OF_S1_CASTLE_WILL_BE_TELEPORTED_TO_THE_INNER_CASTLE,
                castle.getName());
    }

    private static boolean haveTowersFallen(Npc gatekeeper) {
        final Siege siege = gatekeeper.getCastle().getSiege();
        return siege.isInProgress() && (siege.getControlTowerCount() == 0);
    }
}
