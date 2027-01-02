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
package app.l2nx.highfive.scripts.custom.events.Wedding;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.couple.Couples;
import app.l2nx.highfive.couple.Weddings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.PageClick;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Andromeda marries two engaged players.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Wedding implements Script {
    private static final int ANDROMEDA = 50007;
    private static final int FORMAL_WEAR = 6408;
    private static final int WEDDING_MARCH = 2230;
    private static final SkillHolder LARGE_FIREWORK = new SkillHolder(2025, 1);

    private final Weddings weddings;
    private final Casting casting;
    private final Speech speech;

    /** Shows a page to one of the two. */
    @FunctionalInterface
    private interface Pages {
        void open(Player reader, String page, Map<String, String> values);

        default void open(Player reader, String page) {
            open(reader, page, Map.of());
        }

        default void openForBoth(Player player, Player partner, String page) {
            openForBoth(player, partner, page, Map.of());
        }

        default void openForBoth(Player player, Player partner, String page, Map<String, String> values) {
            open(partner, page, values);
            open(player, page, values);
        }
    }

    @FunctionalInterface
    private interface Answer {
        void give(Player player, Player partner, Pages pages);
    }

    @Override
    public void register(ScriptRegistration on) {
        // Andromeda is one of the custom NPCs.
        if (!GameSettings.DATAPACK.get().custom().npcs()) {
            return;
        }

        on.npc(ANDROMEDA)
                .firstTalk(Wedding::greet)
                .link("ask", click -> answerAtAndromeda(click, this::ask))
                .link("accept", click -> answerAtAndromeda(click, this::accept))
                .link("decline", click -> answerAtAndromeda(click, this::decline));
        // The partner gets the question wherever they are, on a page of no NPC.
        on.link("accept", click -> answerAnywhere(click, this::accept));
        on.link("decline", click -> answerAnywhere(click, this::decline));
    }

    private static void greet(Talk talk) {
        talk.open("Start.html", Map.of("fee", price()));
    }

    private static String price() {
        return String.valueOf(GameSettings.COUPLE.get().price());
    }

    private static void answerAtAndromeda(Click click, Answer answer) {
        answer(click.player(), answer, (reader, page, values) -> {
            if (reader == click.player()) {
                click.open(page, values);
            } else {
                click.openFor(reader, page, values);
            }
        });
    }

    private static void answerAnywhere(PageClick click, Answer answer) {
        answer(click.player(), answer, click::openFor);
    }

    private static void answer(Player player, Answer answer, Pages pages) {
        if (!Couples.isInCouple(player)) {
            pages.open(player, "NoPartner.html");
            return;
        }

        final Player partner = World.getPlayer(Couples.partnerOf(player));
        if ((partner == null) || !partner.isOnline()) {
            pages.open(player, "NotFound.html");
        } else if (Couples.isMarried(player)) {
            pages.open(player, "Already.html");
        } else if (Couples.hasGivenVow(player)) {
            pages.open(player, "WaitForPartner.html");
        } else {
            answer.give(player, partner, pages);
        }
    }

    private void ask(Player player, Player partner, Pages pages) {
        if (!areDressed(player, partner)) {
            pages.openForBoth(player, partner, "NoFormal.html");
        } else if (Couples.hasGivenVow(partner)) {
            pages.open(player, "Ask.html", Map.of("player", partner.getName()));
        } else {
            Couples.giveVow(player);
            pages.open(partner, "Ask.html", Map.of("player", player.getName()));
            pages.open(player, "Requested.html", Map.of("player", partner.getName()));
        }
    }

    private void accept(Player player, Player partner, Pages pages) {
        if (!Couples.hasGivenVow(partner)) {
            player.tell(ScriptText.PARTNER_HAS_TO_ASK_AGAIN);
        } else if (!areDressed(player, partner)) {
            pages.openForBoth(player, partner, "NoFormal.html");
        } else if (!weddings.hold(player, partner)) {
            pages.openForBoth(player, partner, "Adena.html", Map.of("fee", price()));
        } else {
            celebrate(player, partner);
            pages.openForBoth(player, partner, "Accepted.html");
        }
    }

    private void celebrate(Player player, Player partner) {
        for (Player one : List.of(player, partner)) {
            one.tell(ScriptText.MARRIED);
            Replication.emit(one, SkillAnimationPlayed.of(one, WEDDING_MARCH, 1, 1));
            casting.castThemselves(one, LARGE_FIREWORK);
        }
        speech.announce(ServerLineShown.announcing(ScriptText.WEDDING_CONGRATULATIONS)
                .player(player.getName())
                .player(partner.getName())
                .build());
    }

    private void decline(Player player, Player partner, Pages pages) {
        Couples.refuseToMarry(player, partner);
        player.tell(ScriptText.MARRIAGE_DECLINED);
        partner.tell(ScriptText.MARRIAGE_DECLINED_BY_PARTNER);
        pages.openForBoth(player, partner, "Declined.html");
    }

    private static boolean areDressed(Player player, Player partner) {
        return !GameSettings.COUPLE.get().formalWear() || (isInFormalWear(player) && isInFormalWear(partner));
    }

    private static boolean isInFormalWear(Player player) {
        final Item chest = player.getChestArmorInstance();
        return (chest != null) && (chest.getId() == FORMAL_WEAR);
    }
}
