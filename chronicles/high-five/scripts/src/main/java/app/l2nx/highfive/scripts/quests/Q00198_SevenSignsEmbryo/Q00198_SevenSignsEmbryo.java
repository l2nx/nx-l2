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
package app.l2nx.highfive.scripts.quests.Q00198_SevenSignsEmbryo;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.holders.player.Movie;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00197_SevenSignsTheSacredBookOfSeal.Q00197_SevenSignsTheSacredBookOfSeal;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughts;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Embryo (198)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00198_SevenSignsEmbryo implements Script {
    // NPCs
    private static final int WOOD = 32593;
    private static final int FRANZ = 32597;

    // Items
    private static final int SCULPTURE_OF_DOUBT = 14355;
    private static final int DAWNS_BRACELET = 15312;

    // Misc
    private static final int MIN_LEVEL = 79;

    private static final int MEET_FRANZ = 1;
    private static final int TALK_ABOUT_THE_ATTACK = 2;
    private static final int RETURN_TO_WOOD = 3;

    private static final EvilThoughts EVIL_THOUGHTS = EvilThoughts.builder()
            .npcId(27346)
            .place(new Location(-23734, -9184, -5384))
            .step(MEET_FRANZ)
            .sculpture(SCULPTURE_OF_DOUBT)
            .helperHeals(true)
            .build();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Scenes scenes;
    private final Speech speech;
    private final EvilThoughtsFight fight;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 198).items(SCULPTURE_OF_DOUBT);

        quest.start(WOOD)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00197_SevenSignsTheSacredBookOfSeal.class)
                                        .isCompleted(),
                        "32593-03.html")
                .offer("32593-01.htm")
                .accept("32593-02.html");
        quest.talk(WOOD).atStep(MEET_FRANZ, TALK_ABOUT_THE_ATTACK).open("32593-04.html");
        quest.talk(WOOD).atStep(RETURN_TO_WOOD).run(this::reward);

        quest.talk(FRANZ)
                .atStep(MEET_FRANZ)
                .run(talk -> talk.open(fight.isOnAt(talk.npc()) ? "32597-06.html" : "32597-01.html"));
        quest.link(FRANZ, "32597-02.html", "32597-03.html", "32597-04.html")
                .atStep(MEET_FRANZ)
                .open();
        quest.link(FRANZ, "fight").atStep(MEET_FRANZ).run(this::lookAround);
        fight.whenWon(quest, EVIL_THOUGHTS, this::leaveTheSculpture);

        // Nobody comes here without having got the sculpture: who has destroyed it since is not held up for it.
        quest.talk(FRANZ).atStep(TALK_ABOUT_THE_ATTACK).open("32597-07.html");
        quest.link(FRANZ, "32597-08.html", "32597-09.html", "32597-10.html")
                .atStep(TALK_ABOUT_THE_ATTACK)
                .open();
        quest.link(FRANZ, "32597-11.html").atStep(TALK_ABOUT_THE_ATTACK).run(click -> {
            items.takeAll(click.player(), SCULPTURE_OF_DOUBT);
            click.progress().advanceTo(RETURN_TO_WOOD);
            speech.say(click.npc(), NpcStringId.WE_WILL_BE_WITH_YOU_ALWAYS);
            click.open("32597-11.html");
        });
        quest.talk(FRANZ).atStep(RETURN_TO_WOOD).open("32597-12.html");
    }

    private void lookAround(QuestClick click) {
        if (fight.isOnAt(click.npc())) {
            click.open("32597-06.html");
        } else {
            fight.begin(click, EVIL_THOUGHTS);
            click.open("32597-05.html");
        }
    }

    private void leaveTheSculpture(QuestKill kill) {
        kill.progress().advanceTo(TALK_ABOUT_THE_ATTACK);
        fight.sayGoodbye(kill);
        spawns.despawn(kill.npc());
        scenes.movie(kill.player(), Movie.SSQ_EMBRYO);
    }

    private void reward(QuestTalk talk) {
        if (talk.player().getLevel() < MIN_LEVEL) {
            talk.open("level_check.html");
            return;
        }

        quests.rewardExperience(talk.player(), 315_108_090, 34_906_059);
        items.give(talk.player(), DAWNS_BRACELET, 1);
        items.give(talk.player(), Inventory.ANCIENT_ADENA_ID, 1_500_000);
        talk.progress().finish();
        talk.open("32593-05.html");
    }
}
