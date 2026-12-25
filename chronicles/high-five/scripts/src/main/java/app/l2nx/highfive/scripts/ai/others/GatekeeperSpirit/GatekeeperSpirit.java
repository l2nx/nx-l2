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
package app.l2nx.highfive.scripts.ai.others.GatekeeperSpirit;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The gatekeeper spirits let the winners of the Seven Signs to Lilith and Anakim, and out again after their death.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class GatekeeperSpirit implements Script {
    private static final int GATEKEEPER_SPIRIT_ENTER = 31111;
    private static final int GATEKEEPER_SPIRIT_EXIT = 31112;
    private static final int LILITH = 25283;
    private static final int ANAKIM = 25286;
    private static final Location EXIT_FROM_LILITH = new Location(184410, -10111, -5488);
    private static final Location EXIT_FROM_ANAKIM = new Location(184410, -13102, -5488);
    private static final Location IN_FRONT_OF_ANAKIM = new Location(184464, -13104, -5504);
    private static final Location IN_FRONT_OF_LILITH = new Location(184448, -10112, -5504);
    private static final Location OUTSIDE = new Location(182960, -11904, -4897);
    private static final Duration UNTIL_THE_EXIT = Duration.ofSeconds(10);
    private static final Duration EXIT_STAYS = Duration.ofMinutes(15);

    private final Movements movements;
    private final Spawns spawns;
    private final Timers timers;
    private final SevenSigns sevenSigns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GATEKEEPER_SPIRIT_ENTER).firstTalk("31111.html").link("ENTER", this::letIn);
        on.npc(GATEKEEPER_SPIRIT_EXIT)
                .firstTalk("31112.html")
                .link("EXIT", click -> movements.teleportNear(click.player(), OUTSIDE));
        on.npc(LILITH).kill(kill -> openTheExit(EXIT_FROM_LILITH));
        on.npc(ANAKIM).kill(kill -> openTheExit(EXIT_FROM_ANAKIM));
    }

    private void letIn(Click click) {
        final int winner = sevenSigns.getCabalHighestScore();
        final boolean isOfTheWinners = sevenSigns.isSealValidationPeriod()
                && (sevenSigns.getPlayerCabal(click.player().getObjectId()) == winner)
                && (sevenSigns.getSealOwner(SevenSigns.SEAL_AVARICE) == winner);
        if (isOfTheWinners && (winner == SevenSigns.CABAL_DUSK)) {
            movements.teleport(click.player(), IN_FRONT_OF_ANAKIM);
        } else if (isOfTheWinners && (winner == SevenSigns.CABAL_DAWN)) {
            movements.teleport(click.player(), IN_FRONT_OF_LILITH);
        } else {
            click.open("31111-no.html");
        }
    }

    /** Not a timer of the dead one: its body may be gone before. */
    private void openTheExit(Location place) {
        timers.with(Lives.begin()).after(UNTIL_THE_EXIT, () -> {
            final Npc exit = spawns.spawn(GATEKEEPER_SPIRIT_EXIT, place);
            timers.with(exit).after(EXIT_STAYS, () -> spawns.despawn(exit));
        });
    }
}
