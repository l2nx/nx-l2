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
package app.l2nx.highfive.scripts.ai.areas.TribeSupport;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.TeleportLists;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the camps of the Ketra Orcs and of the Varka Silenos do for a player in their alliance. */
@Component
@RequiredArgsConstructor
public class TribeSupport {
    // By the level of the alliance, from none to the fifth.
    private static final List<String> PAGES_OF_A_FRIEND =
            List.of("no", "friend", "friend", "friend", "friend", "friend");
    private static final List<String> PAGES_OF_THE_SOUL_GUIDE = List.of("03", "01", "01", "04", "04", "04");
    private static final List<String> PAGES_OF_THE_WAREHOUSE_KEEPER = List.of("no", "01", "02", "02", "02", "02");
    private static final List<String> PAGES_OF_THE_TRADER = List.of("no", "01", "01", "02", "02", "03");
    private static final List<String> PAGES_OF_THE_GATEKEEPER = List.of("no", "01", "01", "01", "02", "03");

    private static final int HIGHEST_LEVEL = 5;
    private static final int LAST_LEVEL_WITHOUT_THE_GATE = 3;

    private static final Map<String, Buff> BUFFS = Map.of(
            "1", new Buff(4359, 2), // Focus
            "2", new Buff(4360, 2), // Death Whisper
            "3", new Buff(4345, 3), // Might
            "4", new Buff(4355, 3), // Acumen
            "5", new Buff(4352, 3), // Berserker
            "6", new Buff(4354, 3), // Vampiric Rage
            "7", new Buff(4356, 6), // Empower
            "8", new Buff(4357, 6)); // Haste

    private final Items items;
    private final Casting casting;
    private final TeleportLists teleportLists;

    private record Buff(int skillId, int price) {}

    /**
     * @param firstMark the mark of the first level of the alliance; those of the others follow it
     * @param payment for the buffs of the soul guide
     */
    @Builder(toBuilder = true)
    public record Tribe(
            int hierarch,
            int messenger,
            int soulGuide,
            int grocer,
            int warehouseKeeper,
            int trader,
            int gatekeeper,
            int firstMark,
            int payment) {}

    public void register(ScriptRegistration on, Tribe tribe) {
        on.npc(tribe.hierarch(), tribe.messenger(), tribe.grocer())
                .firstTalk(talk -> welcome(talk, tribe, PAGES_OF_A_FRIEND));
        on.npc(tribe.warehouseKeeper()).firstTalk(talk -> welcome(talk, tribe, PAGES_OF_THE_WAREHOUSE_KEEPER));
        on.npc(tribe.trader()).firstTalk(talk -> welcome(talk, tribe, PAGES_OF_THE_TRADER));
        final NpcHooks soulGuide =
                on.npc(tribe.soulGuide()).firstTalk(talk -> welcome(talk, tribe, PAGES_OF_THE_SOUL_GUIDE));
        BUFFS.forEach((link, buff) -> soulGuide.link(link, click -> sell(click, tribe, buff)));
        on.npc(tribe.gatekeeper())
                .firstTalk(talk -> welcome(talk, tribe, PAGES_OF_THE_GATEKEEPER))
                .link("TELEPORT", click -> openTheGate(click, tribe));
    }

    private void welcome(Talk talk, Tribe tribe, List<String> pages) {
        talk.open(talk.npc().getId() + "-" + pages.get(allianceOf(talk.player(), tribe)) + ".html");
    }

    /** @return the level of the lowest mark the player has, 0 for none */
    private int allianceOf(Player player, Tribe tribe) {
        return IntStream.rangeClosed(1, HIGHEST_LEVEL)
                .filter(level -> items.has(player, tribe.firstMark() + level - 1))
                .findFirst()
                .orElse(0);
    }

    private void sell(Click click, Tribe tribe, Buff buff) {
        if (items.take(click.player(), tribe.payment(), buff.price())) {
            casting.cast(click.npc(), click.player(), new SkillHolder(buff.skillId(), 1));
            // The buffs cost it more mana than it has.
            Health.fillHpMp(click.npc());
        } else {
            click.open(click.npc().getId() + "-02.html");
        }
    }

    private void openTheGate(Click click, Tribe tribe) {
        final int list = allianceOf(click.player(), tribe) - LAST_LEVEL_WITHOUT_THE_GATE;
        if (list > 0) {
            teleportLists.open(click.npc(), click.player(), "list" + list);
        }
    }
}
