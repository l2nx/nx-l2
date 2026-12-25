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
package app.l2nx.highfive.scripts.ai.areas.DragonValley.SeparatedSoul;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The separated souls of the dragons' lands send players along and make a blood crystal of Antharas.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class SeparatedSoul implements Script {
    private static final int[] SEPARATED_SOULS = {32864, 32865, 32866, 32867, 32868, 32869, 32870, 32891};
    private static final int WILL_OF_ANTHARAS = 17266;
    private static final int SEALED_BLOOD_CRYSTAL = 17267;
    private static final int ANTHARAS_BLOOD_CRYSTAL = 17268;
    private static final int MIN_LEVEL = 80;
    private static final Map<String, Location> PLACES = Map.of(
            "HuntersVillage", new Location(117031, 76769, -2696),
            "AntharasLair", new Location(131116, 114333, -3704),
            "AntharasLairDeep", new Location(148447, 110582, -3944),
            "AntharasLairMagicForceFieldBridge", new Location(146129, 111232, -3568),
            "DragonValley", new Location(73122, 118351, -3714),
            "DragonValleyCenter", new Location(99218, 110383, -3696),
            "DragonValleyNorth", new Location(116992, 113716, -3056),
            "DragonValleySouth", new Location(113203, 121063, -3712));

    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks souls = on.npc(SEPARATED_SOULS).link("Synthesis", this::makeABloodCrystal);
        PLACES.forEach((link, place) -> souls.link(link, click -> send(click, place)));
    }

    private void send(Click click, Location place) {
        if (click.player().getLevel() >= MIN_LEVEL) {
            movements.teleportNear(click.player(), place);
        } else {
            click.open("no-level.htm");
        }
    }

    private void makeABloodCrystal(Click click) {
        final Exchanged outcome = items.exchange(
                click.player(),
                List.of(Items.item(WILL_OF_ANTHARAS, 1), Items.item(SEALED_BLOOD_CRYSTAL, 1)),
                List.of(Items.item(ANTHARAS_BLOOD_CRYSTAL, 1)));
        if (outcome == Exchanged.NOT_ENOUGH) {
            click.open("no-items.htm");
        }
    }
}
