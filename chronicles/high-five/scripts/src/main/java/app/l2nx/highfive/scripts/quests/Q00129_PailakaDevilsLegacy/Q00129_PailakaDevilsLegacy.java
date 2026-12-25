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
package app.l2nx.highfive.scripts.quests.Q00129_PailakaDevilsLegacy;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.pailaka.PailakaSmith;
import app.l2nx.highfive.scripts.quests.pailaka.PailakaWeapon;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;

/**
 * Pailaka - Devil's Legacy (129)
 * @author Gnacik, St3eT
 */
public final class Q00129_PailakaDevilsLegacy implements Script {
    // NPCs
    private static final int SURVIVOR = 32498;
    private static final int SUPPORTER = 32501;
    private static final int ADVENTURER_WHO_ENHANCES = 32508;
    private static final int ADVENTURER_WITH_THE_REWARD = 32511;

    // Monsters
    private static final int KAMS = 18629;
    private static final int ALKASO = 18631;
    private static final int LEMATAN = 18633;

    // Items
    private static final int SWORD = 13042;
    private static final int ENHANCED_SWORD = 13043;
    private static final int COMPLETE_SWORD = 13044;
    private static final int FIRST_SCROLL = 13046;
    private static final int SECOND_SCROLL = 13047;
    private static final int INSTANT_SHIELD = 13032;
    private static final int HEALING_POTION = 13033;
    private static final int ANTIDOTE = 13048;
    private static final int DIVINE_SOUL = 13049;
    private static final int DEFENCE_POTION = 13059;
    private static final int PAILAKA_KEY = 13150;
    private static final int PAILAKA_BRACELET = 13295;
    private static final int SCROLL_OF_ESCAPE = 736;

    private static final PailakaWeapon LEGACY = PailakaWeapon.builder()
            .plain(SWORD)
            .firstScroll(FIRST_SCROLL)
            .enhanced(ENHANCED_SWORD)
            .secondScroll(SECOND_SCROLL)
            .complete(COMPLETE_SWORD)
            .build();

    private static final SkillHolder VITALITY = new SkillHolder(5774, 2);

    // Steps
    private static final int ENTER_PAILAKA = 1;
    /** Set by the instance script, which the link into Pailaka belongs to. */
    private static final int FIND_A_GUIDE = 2;

    private static final int PURGE_THE_ISLE = 3;
    private static final int RETURN_THE_SWORD = 4;

    // Misc
    private static final int QUEST_ID = 129;
    private static final int TEMPLATE_ID = 44;
    private static final int MIN_LEVEL = 61;
    private static final int MAX_LEVEL = 67;
    private static final Duration FAREWELL = Duration.ofMinutes(5);

    private final Quests quests;
    private final Items items;
    private final PailakaSmith smith;
    private final Casting casting;

    private final ReflectionScope<Object> isle;

    Q00129_PailakaDevilsLegacy(
            Reflections reflections, Quests quests, Items items, PailakaSmith smith, Casting casting) {
        // Nothing is remembered of a visit.
        isle = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.quests = quests;
        this.items = items;
        this.smith = smith;
        this.casting = casting;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID)
                .items(
                        SWORD,
                        ENHANCED_SWORD,
                        COMPLETE_SWORD,
                        FIRST_SCROLL,
                        SECOND_SCROLL,
                        INSTANT_SHIELD,
                        HEALING_POTION,
                        ANTIDOTE,
                        DIVINE_SOUL,
                        DEFENCE_POTION,
                        PAILAKA_KEY);

        on.npc(SURVIVOR).firstTalk("32498.htm");
        on.npc(SUPPORTER).firstTalk("32501.htm");
        on.npc(ADVENTURER_WHO_ENHANCES).firstTalk("32508.htm");
        on.npc(ADVENTURER_WITH_THE_REWARD).firstTalk(this::greet);

        quest.start(SURVIVOR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32498-11.htm")
                .requires(player -> player.getLevel() <= MAX_LEVEL, "32498-12.htm")
                .offer("32498-01.htm")
                .pages("32498-02.htm", "32498-03.htm", "32498-04.htm")
                .accept("32498-05.htm");
        quest.talk(SURVIVOR).atStep(ENTER_PAILAKA).open("32498-06.htm");
        quest.talk(SURVIVOR)
                .atStep(FIND_A_GUIDE, PURGE_THE_ISLE, RETURN_THE_SWORD)
                .open("32498-08.htm");
        quest.talkAfterwards(SURVIVOR).open("32498-10.htm");

        quest.talk(SUPPORTER).atStep(FIND_A_GUIDE).open("32501-01.htm");
        quest.link(SUPPORTER, "32501-02.htm").atStep(FIND_A_GUIDE).open();
        quest.link(SUPPORTER, "32501-03.htm").atStep(FIND_A_GUIDE).run(click -> {
            items.give(click.player(), SWORD, 1);
            click.progress().advanceTo(PURGE_THE_ISLE);
            click.open("32501-03.htm");
        });
        quest.talk(SUPPORTER).atStep(PURGE_THE_ISLE, RETURN_THE_SWORD).run(talk -> {
            smith.replacePlain(talk.player(), talk.progress(), LEGACY);
            talk.open("32501-04.htm");
        });
        quest.link(SUPPORTER, "32501-04.htm")
                .atStep(PURGE_THE_ISLE, RETURN_THE_SWORD)
                .open();

        quest.talk(ADVENTURER_WHO_ENHANCES).atAnyStep().run(this::enhance);

        quest.kill(KAMS)
                .atStep(PURGE_THE_ISLE, RETURN_THE_SWORD)
                .byKiller()
                .run(kill -> dropScroll(kill, FIRST_SCROLL, PailakaSmith.NOT_ENHANCED));
        quest.kill(ALKASO)
                .atStep(PURGE_THE_ISLE, RETURN_THE_SWORD)
                .byKiller()
                .run(kill -> dropScroll(kill, SECOND_SCROLL, PailakaSmith.ENHANCED_ONCE));
        quest.kill(LEMATAN)
                .atStep(PURGE_THE_ISLE)
                .byKiller()
                .run(kill -> kill.progress().advanceTo(RETURN_THE_SWORD));

        // He comes when Lematan is dead, so whoever finds him has done the task, with the sword or without.
        quest.talk(ADVENTURER_WITH_THE_REWARD).atAnyStep().run(this::sayFarewell);
        quest.talkAfterwards(ADVENTURER_WITH_THE_REWARD).open("32511-03.htm");
    }

    private void greet(Talk talk) {
        talk.open(quests.of(talk.player(), getClass()).isCompleted() ? "32511-03.htm" : "32511.htm");
    }

    private void enhance(QuestTalk talk) {
        // The Tigress of the old sword would stay beside its owner.
        if (talk.player().hasSummon()) {
            talk.open("32508-07.htm");
            return;
        }

        talk.open(
                switch (smith.visit(talk.player(), talk.progress(), LEGACY)) {
                    case NO_WEAPON -> "32508-00.htm";
                    case FIRST_SCROLL_MISSING -> "32508-02.htm";
                    case ENHANCED -> "32508-03.htm";
                    case SECOND_SCROLL_MISSING -> "32508-04.htm";
                    case COMPLETED -> "32508-05.htm";
                    case NOTHING_LEFT_TO_DO -> "32508-06.htm";
                });
    }

    /** @param stage of the sword that needs this scroll */
    private void dropScroll(QuestKill kill, int scroll, int stage) {
        final Player player = kill.player();
        if ((smith.stageOf(player, kill.progress(), LEGACY) == stage) && !items.has(player, scroll)) {
            items.giveQuestItem(player, scroll, 1);
        }
    }

    private void sayFarewell(QuestTalk talk) {
        final Player player = talk.player();
        final Npc adventurer = talk.npc();
        if (player.hasSummon()) {
            talk.open("32511-02.htm");
            return;
        }
        if (!isle.isInside(adventurer)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().finish();
        isle.endIn(adventurer, FAREWELL);
        casting.cast(adventurer, player, VITALITY);
        quests.rewardExperience(player, 10_800_000, 950_000);
        items.reward(player, PAILAKA_BRACELET, 1);
        items.give(player, SCROLL_OF_ESCAPE, 1);
        talk.open("32511-01.htm");
    }
}
