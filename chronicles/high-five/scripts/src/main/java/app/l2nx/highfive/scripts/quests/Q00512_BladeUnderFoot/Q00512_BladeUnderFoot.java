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
package app.l2nx.highfive.scripts.quests.Q00512_BladeUnderFoot;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.Refusal;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Blade Under Foot (512)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q00512_BladeUnderFoot implements Script {
    /** Of Gludio, Dion, Giran, Oren, Aden, Innadril, Goddard, Rune and Schuttgart. */
    private static final int[] WARDENS = {36403, 36404, 36405, 36406, 36407, 36408, 36409, 36410, 36411};

    private static final int FRAGMENT_OF_THE_DUNGEON_LEADER_MARK = 9798;
    private static final int KNIGHTS_EPAULETTE = 9912;

    /** Beautiful Atrielle, Nagen the Tomboy and Jax the Destroyer. */
    private static final List<Leader> LEADERS = List.of(
            Leader.builder().npcId(25563).marksAlone(175).marksOfAParty(1443).build(),
            Leader.builder().npcId(25566).marksAlone(176).marksOfAParty(1447).build(),
            Leader.builder().npcId(25569).marksAlone(177).marksOfAParty(1450).build());

    private static final int HUNT = 1;

    // Misc
    private static final int MIN_LEVEL = 70;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    /**
     * The leader of a gang.
     *
     * @param marksOfAParty for all of them together
     */
    @Builder(toBuilder = true)
    private record Leader(int npcId, int marksAlone, int marksOfAParty) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 512).items(FRAGMENT_OF_THE_DUNGEON_LEADER_MARK);

        for (int warden : WARDENS) {
            quest.start(warden)
                    .requires(player -> player.getLevel() >= MIN_LEVEL, "36403-08.htm")
                    .unless(
                            (player, npc) -> isOfTheClanOfTheCastle(player, npc) ? null : Refusal.of("36403-03.htm"),
                            "36403-03.htm")
                    .offer("36403-01.htm")
                    .accept("36403-02.htm");
            quest.talk(warden).atStep(HUNT).run(this::talk);
            quest.link(warden, "36403-04.html", "36403-05.html", "36403-06.html", "36403-07.html", "36403-10.html")
                    .atStep(HUNT)
                    .open();
            quest.link(warden, "36403-11.html").atStep(HUNT).run(click -> {
                click.progress().finishRepeatable();
                click.open("36403-11.html");
            });
        }

        for (Leader leader : LEADERS) {
            quest.kill(leader.npcId()).atStep(HUNT).byEveryMember().run(kill -> giveMarks(kill, leader));
        }
    }

    private static boolean isOfTheClanOfTheCastle(Player player, Npc warden) {
        final Castle castle = warden.getCastle();
        return (castle != null)
                && (player.getClan() != null)
                && (player.getClan().getCastleId() == castle.getResidenceId());
    }

    private void giveMarks(QuestKill kill, Leader leader) {
        final Party party = kill.player().getParty();
        final int marks = party == null ? leader.marksAlone() : leader.marksOfAParty() / party.getMemberCount();
        items.collect(kill.player(), kill.npc(), FRAGMENT_OF_THE_DUNGEON_LEADER_MARK, marks, NO_LIMIT);
    }

    private void talk(QuestTalk talk) {
        final Player player = talk.player();
        final long marks = items.count(player, FRAGMENT_OF_THE_DUNGEON_LEADER_MARK);
        if (marks == 0) {
            talk.open("36403-12.html");
        } else if (items.exchange(
                        player,
                        Items.item(FRAGMENT_OF_THE_DUNGEON_LEADER_MARK, marks),
                        Items.item(KNIGHTS_EPAULETTE, marks))
                .isDone()) {
            talk.open("36403-09.html");
        }
    }
}
