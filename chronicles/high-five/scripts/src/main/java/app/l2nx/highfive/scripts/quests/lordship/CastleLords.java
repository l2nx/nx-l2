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
package app.l2nx.highfive.scripts.quests.lordship;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestStart;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.siege.FortContracts;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What the quests of the castle lords have in common: whose castle it is, asked anew at every step, and the members of the
 * clan who help. Who has lost the castle keeps their progress and goes on when they have it back.
 */
@Component
@RequiredArgsConstructor
public class CastleLords {
    /** Members who helped a lord used to have the quest themselves, without a step. */
    private static final int NO_STEP = 0;

    private final CastleManager castles;
    private final FortContracts contracts;
    private final Quests quests;
    private final Speech speech;

    /** @return {@code null} when nobody owns the castle or its lord is not in the game */
    public Player lordOf(int castleId) {
        final Clan owner = castles.getCastleById(castleId).getOwner();
        final Player lord = owner == null ? null : owner.getLeaderPlayer();
        return (lord != null) && lord.isOnline() ? lord : null;
    }

    public boolean isLord(Player player, int castleId) {
        return player == lordOf(castleId);
    }

    /** The chamberlain offers the quest to the lord, while no fortress is bound to the castle. */
    public QuestStart.Offer offer(QuestRegistration quest, int castleId, int chamberlain) {
        quest.talk(chamberlain).atStep(NO_STEP).run(talk -> {
            talk.progress().drop();
            talk.openNothingHere();
        });
        return quest.start(chamberlain)
                .onlyFor(_ -> hasOwner(castleId))
                .requires(player -> isLord(player, castleId), chamberlain + "-00a.html")
                .requires(_ -> !contracts.hasAny(castleId), chamberlain + "-00.html")
                .offer(chamberlain + "-01.html");
    }

    /** For a talk of the lord with their chamberlain, who sends everybody else away. */
    public Consumer<QuestTalk> atCourt(int castleId, Consumer<QuestTalk> handler) {
        return talk -> {
            if (isLord(talk.player(), castleId)) {
                handler.accept(talk);
            } else if (hasOwner(castleId)) {
                talk.open(talk.npc().getId() + "-00a.html");
            } else {
                talk.openNothingHere();
            }
        };
    }

    public Consumer<QuestTalk> atCourt(int castleId, String page) {
        return atCourt(castleId, talk -> talk.open(page));
    }

    /** For a talk of the lord with anybody else. */
    public Consumer<QuestTalk> toLord(int castleId, Consumer<QuestTalk> handler) {
        return talk -> {
            if (isLord(talk.player(), castleId)) {
                handler.accept(talk);
            } else {
                talk.openNothingHere();
            }
        };
    }

    public Consumer<QuestTalk> toLord(int castleId, String page) {
        return toLord(castleId, talk -> talk.open(page));
    }

    public Consumer<QuestClick> byLord(int castleId, Consumer<QuestClick> handler) {
        return click -> {
            if (isLord(click.player(), castleId)) {
                handler.accept(click);
            } else {
                click.openNothingHere();
            }
        };
    }

    /** The end of the quest: the chamberlain tells the town. */
    public Consumer<QuestClick> crowning(int castleId, NpcStringId line, String page) {
        return byLord(castleId, click -> {
            proclaim(click.npc(), click.player(), line);
            click.progress().finishRepeatable();
            click.open(page);
        });
    }

    /** @param line has a place for the name of the new lord */
    public void proclaim(Npc chamberlain, Player lord, NpcStringId line) {
        speech.shout(chamberlain, line, lord.getName());
    }

    /**
     * The quest a member of the clan helps their lord with.
     *
     * @return {@code null} for the lord and for a stranger, and when the lord is not in the game or not on the quest
     */
    public QuestProgress questOfLord(Player member, int castleId, Class<?> quest) {
        final Player lord = lordOf(castleId);
        if ((lord == null) || (lord == member) || (member.getClan() != lord.getClan())) {
            return null;
        }

        final QuestProgress progress = quests.of(lord, quest);
        return progress.isStarted() ? progress : null;
    }

    /**
     * An NPC a member speaks with for their lord.
     *
     * @param page {@code null} for a player the NPC has nothing for
     */
    public void toMember(QuestRegistration quest, int npcId, Function<Player, String> page) {
        quest.talkToHelper(npcId, player -> page.apply(player) != null, talk -> talk.open(page.apply(talk.player())));
        quest.talk(npcId).atStep(NO_STEP).run(talk -> {
            final String shown = page.apply(talk.player());
            if (shown == null) {
                talk.openNothingHere();
            } else {
                talk.open(shown);
            }
        });
    }

    private boolean hasOwner(int castleId) {
        return castles.getCastleById(castleId).getOwner() != null;
    }
}
