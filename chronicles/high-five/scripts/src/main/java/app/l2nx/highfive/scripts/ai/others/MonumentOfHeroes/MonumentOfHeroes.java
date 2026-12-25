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
package app.l2nx.highfive.scripts.ai.others.MonumentOfHeroes;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;

/**
 * The Monuments of Heroes give the heroes their circlet and one weapon.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class MonumentOfHeroes implements Script {
    private static final int[] MONUMENTS = {31690, 31769, 31770, 31771, 31772};
    private static final int WINGS_OF_DESTINY_CIRCLET = 6842;
    private static final int[] WEAPONS = {
        6611, // Infinity Blade
        6612, // Infinity Cleaver
        6613, // Infinity Axe
        6614, // Infinity Rod
        6615, // Infinity Crusher
        6616, // Infinity Scepter
        6617, // Infinity Stinger
        6618, // Infinity Fang
        6619, // Infinity Bow
        6620, // Infinity Wing
        6621, // Infinity Spear
        9388, // Infinity Rapier
        9389, // Infinity Sword
        9390, // Infinity Shooter
    };

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        if (!GameSettings.OLYMPIAD.get().enabled()) {
            return;
        }

        final NpcHooks monuments =
                on.npc(MONUMENTS).link("HeroWeapon", this::offerWeapons).link("HeroCirclet", this::giveCirclet);
        for (int weapon : WEAPONS) {
            monuments.link(Integer.toString(weapon), click -> giveWeapon(click, weapon));
        }
    }

    private void offerWeapons(Click click) {
        final Player player = click.player();
        if (!Ranks.isHero(player)) {
            click.open("no_hero_weapon.htm");
        } else {
            click.open(hasWeapon(player) ? "already_have_weapon.htm" : "weapon_list.htm");
        }
    }

    private void giveCirclet(Click click) {
        final Player player = click.player();
        if (!Ranks.isHero(player)) {
            click.open("no_hero_circlet.htm");
        } else if (items.has(player, WINGS_OF_DESTINY_CIRCLET)) {
            click.open("already_have_circlet.htm");
        } else {
            items.give(player, WINGS_OF_DESTINY_CIRCLET, 1);
        }
    }

    private void giveWeapon(Click click, int weapon) {
        final Player player = click.player();
        if (!Ranks.isHero(player)) {
            click.open("no_hero_weapon.htm");
        } else if (hasWeapon(player)) {
            click.open("already_have_weapon.htm");
        } else {
            items.give(player, weapon, 1);
        }
    }

    private boolean hasWeapon(Player player) {
        return Arrays.stream(WEAPONS).anyMatch(weapon -> items.has(player, weapon));
    }
}
