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
package app.l2nx.highfive.scripts.quests.altar;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.SavedDates;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests take in which a player breaks a totem at the altar of the enemy tribe and slays the soul in it. */
@Component
@RequiredArgsConstructor
public class SoulAltarCourse {
    private static final int MIN_LEVEL = 75;
    private static final int EXPERIENCE = 10_000;

    private static final int BREAK_THE_TOTEM = 1;
    private static final int SLAY_THE_SOUL = 2;
    private static final int RETURN = 3;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;
    private final SavedDates dates;

    public void register(ScriptRegistration on, SoulAltar altar) {
        final BossCalls calls = new BossCalls(altar.soul(), spawns, speech, timers);
        final QuestRegistration quest = quests.define(on, altar.questId()).items(altar.totem(), altar.heart());

        quest.start(altar.guide())
                .requires(player -> player.getLevel() >= MIN_LEVEL, altar.guidePage("-00b.html"))
                .requires(player -> items.has(player, altar.totem()), altar.guidePage("-00a.html"))
                .offer(altar.guidePage("-01.htm"))
                .accept(altar.guidePage("-02.html"));
        quest.giveAgain(items, altar.guide(), altar.totem(), BREAK_THE_TOTEM);
        quest.talk(altar.guide()).atStep(BREAK_THE_TOTEM).open(altar.guidePage("-03.html"));
        quest.talk(altar.guide()).atStep(SLAY_THE_SOUL).open(altar.guidePage("-05.html"));
        quest.talk(altar.guide())
                .atStep(RETURN)
                .run(talk -> talk.open(altar.guidePage(hasHeart(talk.player(), altar) ? "-04.html" : "-05.html")));
        quest.link(altar.guide(), "give_heart").atStep(RETURN).run(click -> reward(click, altar));

        quest.talk(altar.altar()).atStep(BREAK_THE_TOTEM).open(altar.altarPage("-01.html"));
        quest.link(altar.altar(), "spawn_totem")
                .atStep(BREAK_THE_TOTEM)
                .run(click -> breakTheTotem(click, altar, calls));
        quest.talk(altar.altar()).atStep(SLAY_THE_SOUL, RETURN).run(talk -> lookAgain(talk, altar, calls));

        quest.kill(altar.soul().npcId())
                .atStep(BREAK_THE_TOTEM, SLAY_THE_SOUL, RETURN)
                .byEveryMember()
                .run(kill -> giveTheHeart(kill, altar));
        on.npc(altar.soul().npcId())
                .died(_ -> dates.runAt(altar.soul().comesAt(), BossCalls.drawReturn(), () -> raise(altar)));
        on.whenLoaded(() -> {
            if (!dates.resume(altar.soul().comesAt(), () -> raise(altar))) {
                raise(altar);
            }
        });
    }

    private void raise(SoulAltar altar) {
        spawns.spawn(altar.altar(), altar.altarPlace());
    }

    private void breakTheTotem(QuestClick click, SoulAltar altar, BossCalls calls) {
        click.open(altar.altarPage(
                items.has(click.player(), altar.totem())
                        ? callTheSoul(click.player(), click.npc(), click.progress(), altar, calls)
                        : "-04.html"));
    }

    /** Whose soul has left, or whose heart is lost, calls it again without a totem. */
    private void lookAgain(QuestTalk talk, SoulAltar altar, BossCalls calls) {
        talk.open(altar.altarPage(
                hasHeart(talk.player(), altar)
                        ? "-05.html"
                        : callTheSoul(talk.player(), talk.npc(), talk.progress(), altar, calls)));
    }

    /** @return the ending of the page that tells what has happened */
    private String callTheSoul(Player player, Npc npc, QuestProgress progress, SoulAltar altar, BossCalls calls) {
        if (calls.isTaken()) {
            return "-03.html";
        }

        if (progress.isAtStep(BREAK_THE_TOTEM)) {
            items.take(player, altar.totem(), 1);
            progress.advanceTo(SLAY_THE_SOUL);
        }
        spawns.despawn(npc);
        calls.call(player, () -> raise(altar));
        return "-02.html";
    }

    private void giveTheHeart(QuestKill kill, SoulAltar altar) {
        final Player player = kill.player();
        if (hasHeart(player, altar)) {
            return;
        }
        if (kill.progress().isAtStep(BREAK_THE_TOTEM)) {
            items.take(player, altar.totem(), 1);
        }
        items.give(player, altar.heart(), 1);
        kill.progress().advanceTo(RETURN);
    }

    private void reward(QuestClick click, SoulAltar altar) {
        if (!hasHeart(click.player(), altar)) {
            click.open(altar.guidePage("-07.html"));
            return;
        }

        quests.rewardExperience(click.player(), EXPERIENCE, 0);
        click.progress().finishRepeatable();
        click.open(altar.guidePage("-06.html"));
    }

    private boolean hasHeart(Player player, SoulAltar altar) {
        return items.has(player, altar.heart());
    }
}
