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
package app.l2nx.highfive.scripts.quests.stolentotem;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests take in which a player steals the totem of the enemy tribe without being seen. */
@Component
@RequiredArgsConstructor
public class StolenTotemCourse {
    private static final int MIN_LEVEL = 74;
    private static final int THIEF_KEY = 1661;
    private static final int DIVINE_STONE_OF_WISDOM = 7081;

    private static final int EYE_OF_THE_WATCHER = 31684;
    private static final Duration EYE_STAYS = Duration.ofSeconds(10);
    private static final SkillHolder GAZE_OF_WATCHER = new SkillHolder(4547, 1);
    private static final SkillHolder DISPEL_WATCHER_GAZE = new SkillHolder(4548, 1);

    private static final int MEET_THE_GUIDE = 1;
    private static final int STEAL_THE_TOTEM = 2;
    private static final int RETURN = 3;

    /** 1 while the watchers know the player: until the guide has lifted the curse, the box is empty for them. */
    private static final QuestCounter SPOTTED = QuestCounter.named("spotted");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Casting casting;
    private final Timers timers;

    public void register(ScriptRegistration on, StolenTotem theft) {
        final QuestRegistration quest = quests.define(on, theft.questId()).items(theft.prey());

        quest.start(theft.messenger())
                .requires(player -> player.getLevel() >= MIN_LEVEL, theft.messengerPage("-00b.html"))
                .requires(
                        player -> theft.marks().stream().anyMatch(mark -> items.has(player, mark)),
                        theft.messengerPage("-00a.html"))
                .offer(theft.messengerPage("-01.htm"))
                .accept(theft.messengerPage("-02.html"));
        quest.talk(theft.messenger()).atStep(MEET_THE_GUIDE).open(theft.messengerPage("-03.html"));

        quest.talk(theft.guide()).atStep(MEET_THE_GUIDE).run(talk -> {
            talk.progress().advanceTo(STEAL_THE_TOTEM);
            talk.open(theft.guidePage("-01.html"));
        });
        quest.talk(theft.guide()).atStep(STEAL_THE_TOTEM).run(talk -> remind(talk, theft));
        quest.talk(theft.guide()).atStep(RETURN).run(talk -> reward(talk, theft));

        quest.talk(theft.box()).atStep(STEAL_THE_TOTEM).open(theft.boxPage("-01.html"));
        quest.link(theft.box(), "open_box").atStep(STEAL_THE_TOTEM).run(click -> openTheBox(click, theft));

        final Class<?> self = on.script().getClass();
        final int[] enemies =
                theft.enemies().stream().mapToInt(Integer::intValue).toArray();
        on.npc(enemies).attack(attack -> noticeTheThief(attack, quests.of(attack.player(), self), theft));
    }

    private void remind(QuestTalk talk, StolenTotem theft) {
        if (talk.progress().get(SPOTTED) == 0) {
            talk.open(theft.guidePage("-02.html"));
            return;
        }
        talk.progress().set(SPOTTED, 0);
        casting.cast(talk.npc(), talk.player(), DISPEL_WATCHER_GAZE);
        talk.open(theft.guidePage("-03.html"));
    }

    private void openTheBox(QuestClick click, StolenTotem theft) {
        final Player player = click.player();
        if (!items.take(player, THIEF_KEY, 1)) {
            click.open(theft.boxPage("-02.html"));
        } else if (click.progress().get(SPOTTED) != 0) {
            items.give(player, theft.prey(), 1);
            click.open(theft.boxPage("-04.html"));
        } else {
            items.give(player, theft.prey(), 1);
            click.progress().advanceTo(RETURN);
            click.open(theft.boxPage("-03.html"));
        }
    }

    private void reward(QuestTalk talk, StolenTotem theft) {
        items.give(talk.player(), theft.totem(), 1);
        items.give(talk.player(), DIVINE_STONE_OF_WISDOM, 1);
        talk.progress().finishRepeatable();
        talk.open(theft.guidePage("-04.html"));
    }

    private void noticeTheThief(Attack attack, QuestProgress progress, StolenTotem theft) {
        if (!progress.isAtStep(STEAL_THE_TOTEM) || (progress.get(SPOTTED) != 0)) {
            return;
        }
        progress.set(SPOTTED, 1);
        casting.cast(attack.npc(), attack.player(), GAZE_OF_WATCHER);

        final Npc eye = spawns.spawn(EYE_OF_THE_WATCHER, attack.npc().getLocation());
        speech.say(eye, theft.warning());
        timers.with(eye).after(EYE_STAYS, () -> {
            speech.say(eye, theft.farewell());
            spawns.despawn(eye);
        });
    }
}
