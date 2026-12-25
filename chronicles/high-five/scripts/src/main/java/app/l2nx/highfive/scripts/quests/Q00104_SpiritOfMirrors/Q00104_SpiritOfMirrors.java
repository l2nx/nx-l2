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
package app.l2nx.highfive.scripts.quests.Q00104_SpiritOfMirrors;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Spirit of Mirrors (104)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00104_SpiritOfMirrors implements Script {
    // NPCs
    private static final int GALLINT = 30017;
    private static final int ARNOLD = 30041;
    private static final int JOHNSTONE = 30043;
    private static final int KENYOS = 30045;

    // Items
    private static final int WAND_OF_ADEPT = 747;
    private static final int GALLINTS_OAK_WAND = 748;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int SPIRITBOUND_WAND1 = 1135;
    private static final int SPIRITBOUND_WAND2 = 1136;
    private static final int SPIRITBOUND_WAND3 = 1137;
    private static final int SOULSHOT_NO_GRADE = 1835;
    private static final int SPIRITSHOT_NO_GRADE = 2509;
    private static final int SPIRITSHOTS_FOR_BEGINNERS = 5790;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Monsters
    private static final Map<Integer, Integer> SPIRITS = Map.of(
            27003, SPIRITBOUND_WAND1,
            27004, SPIRITBOUND_WAND2,
            27005, SPIRITBOUND_WAND3);

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final int OAK_WANDS = 3;
    private static final int GUIDE_ERRAND = 100000;
    private static final Map<Integer, QuestCounter> GUARDS = Map.of(
            ARNOLD, QuestCounter.named("arnoldAsked"),
            JOHNSTONE, QuestCounter.named("johnstoneAsked"),
            KENYOS, QuestCounter.named("kenyosAsked"));

    private static final int ASK_THE_GUARDS = 1;
    private static final int SEAL_THE_SPIRITS = 2;
    private static final int RETURN = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 104)
                .items(GALLINTS_OAK_WAND, SPIRITBOUND_WAND1, SPIRITBOUND_WAND2, SPIRITBOUND_WAND3);

        quest.start(GALLINT)
                .requires(player -> player.getRace() == Race.HUMAN, "30017-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30017-02.htm")
                .offer("30017-03.htm")
                .accept("30017-04.htm", this::begin);
        quest.talk(GALLINT).atStep(ASK_THE_GUARDS, SEAL_THE_SPIRITS, RETURN).run(this::report);

        GUARDS.forEach((guard, asked) -> {
            quest.talk(guard).atStep(ASK_THE_GUARDS).run(talk -> ask(talk, asked));
            quest.talk(guard)
                    .atStep(SEAL_THE_SPIRITS, RETURN)
                    .run(talk -> talk.open(talk.npc().getId() + "-01.html"));
        });

        // Also at the last step: who has lost a sealed wand since then seals the spirit again.
        SPIRITS.forEach((spirit, sealedWand) -> quest.kill(spirit)
                .atStep(ASK_THE_GUARDS, SEAL_THE_SPIRITS, RETURN)
                .byKiller()
                .run(kill -> seal(kill, sealedWand)));
    }

    private void begin(QuestClick click) {
        items.give(click.player(), GALLINTS_OAK_WAND, OAK_WANDS);
        click.open("30017-04.htm");
    }

    private void ask(QuestTalk talk, QuestCounter asked) {
        talk.progress().set(asked, 1);
        if (GUARDS.values().stream().allMatch(guard -> talk.progress().get(guard) > 0)) {
            talk.progress().advanceTo(SEAL_THE_SPIRITS);
        }
        talk.open(talk.npc().getId() + "-01.html");
    }

    private void seal(QuestKill kill, int sealedWand) {
        final Player player = kill.player();
        final Weapon weapon = player.getActiveWeaponItem();
        if ((weapon == null) || (weapon.getId() != GALLINTS_OAK_WAND) || items.has(player, sealedWand)) {
            return;
        }

        items.take(player, GALLINTS_OAK_WAND, 1);
        items.give(player, sealedWand, 1);
        if (hasSealedAll(player)) {
            kill.progress().advanceTo(RETURN);
        } else {
            quests.playFound(player);
        }
    }

    private boolean hasSealedAll(Player player) {
        return items.hasAll(player, SPIRITBOUND_WAND1, SPIRITBOUND_WAND2, SPIRITBOUND_WAND3);
    }

    private void report(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().isAtStep(RETURN) && hasSealedAll(player)) {
            reward(talk);
            return;
        }

        // Without a wand no spirit can be sealed.
        if (!items.owns(player, GALLINTS_OAK_WAND)) {
            items.give(player, GALLINTS_OAK_WAND, 1);
        }
        talk.open("30017-05.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if ((player.getLevel() < ROOKIE_UNDER_LEVEL) && player.isMageClass()) {
            items.give(player, SPIRITSHOTS_FOR_BEGINNERS, 3000);
            player.tell(new SoundPlayed("tutorial_voice_027"));
        }
        if (player.isMageClass()) {
            items.give(player, SPIRITSHOT_NO_GRADE, 500);
        } else {
            items.give(player, SOULSHOT_NO_GRADE, 1000);
        }
        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        items.give(player, WAND_OF_ADEPT, 1);
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        quests.rewardExperience(player, 39750, 3407);
        items.rewardAdena(player, 16866);
        talk.progress().finish();
        talk.open("30017-06.html");
    }
}
