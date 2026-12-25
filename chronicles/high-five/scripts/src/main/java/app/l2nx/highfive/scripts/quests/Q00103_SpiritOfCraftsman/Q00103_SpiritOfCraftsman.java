/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00103_SpiritOfCraftsman;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * Spirit of Craftsman (103)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00103_SpiritOfCraftsman implements Script {
    // NPCs
    private static final int BLACKSMITH_KAROYD = 30307;
    private static final int CECON = 30132;
    private static final int HARNE = 30144;

    // Items
    private static final int KAROYDS_LETTER = 968;
    private static final int CECKTINONS_VOUCHER1 = 969;
    private static final int CECKTINONS_VOUCHER2 = 970;
    private static final int SOUL_CATCHER = 971;
    private static final int PRESERVE_OIL = 972;
    private static final int ZOMBIE_HEAD = 973;
    private static final int STEELBENDERS_HEAD = 974;
    private static final int BLOODSABER = 975;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int BONE_FRAGMENT = 1107;
    private static final int SOULSHOT_NO_GRADE = 1835;
    private static final int SPIRITSHOT_NO_GRADE = 2509;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Monsters
    private static final int MARSH_ZOMBIE = 20015;
    private static final int DOOM_SOLDIER = 20455;
    private static final int SKELETON_HUNTER = 20517;
    private static final int SKELETON_HUNTER_ARCHER = 20518;

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final int BONES = 10;
    private static final double HEAD_CHANCE = 0.5;
    private static final int GUIDE_ERRAND = 100000;

    private static final int VISIT_CECKTINON = 1;
    private static final int VISIT_HARNE = 2;
    private static final int GATHER_THE_BONES = 3;
    private static final int RETURN_WITH_THE_BONES = 4;
    private static final int BRING_THE_SOUL_CATCHER = 5;
    private static final int HUNT_THE_ZOMBIE = 6;
    private static final int RETURN_WITH_THE_ZOMBIE_HEAD = 7;
    private static final int BRING_STEELBENDERS_HEAD = 8;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 103)
                .items(
                        KAROYDS_LETTER,
                        CECKTINONS_VOUCHER1,
                        CECKTINONS_VOUCHER2,
                        SOUL_CATCHER,
                        PRESERVE_OIL,
                        ZOMBIE_HEAD,
                        STEELBENDERS_HEAD,
                        BONE_FRAGMENT);

        quest.start(BLACKSMITH_KAROYD)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30307-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30307-02.htm")
                .offer("30307-03.htm")
                .pages("30307-04.htm")
                .accept("30307-05.htm", this::begin);
        quest.talk(BLACKSMITH_KAROYD)
                .atStep(VISIT_CECKTINON, VISIT_HARNE, GATHER_THE_BONES, RETURN_WITH_THE_BONES)
                .open("30307-06.html");
        quest.talk(BLACKSMITH_KAROYD).atStep(BRING_STEELBENDERS_HEAD).run(this::reward);

        quest.talk(CECON).atStep(VISIT_CECKTINON).run(this::takeTheLetter);
        quest.talk(CECON)
                .atStep(VISIT_HARNE, GATHER_THE_BONES, RETURN_WITH_THE_BONES)
                .open("30132-02.html");
        quest.talk(CECON).atStep(BRING_THE_SOUL_CATCHER).run(this::takeTheSoulCatcher);
        quest.talk(CECON).atStep(HUNT_THE_ZOMBIE).open("30132-04.html");
        quest.talk(CECON).atStep(RETURN_WITH_THE_ZOMBIE_HEAD).run(this::takeTheZombieHead);
        quest.talk(CECON).atStep(BRING_STEELBENDERS_HEAD).open("30132-06.html");

        quest.talk(HARNE).atStep(VISIT_HARNE).run(this::takeTheVoucher);
        quest.talk(HARNE).atStep(GATHER_THE_BONES, RETURN_WITH_THE_BONES).run(this::takeTheBones);
        quest.talk(HARNE).atStep(BRING_THE_SOUL_CATCHER).open("30144-04.html");

        quest.giveAgain(items, BLACKSMITH_KAROYD, KAROYDS_LETTER, VISIT_CECKTINON);
        quest.giveAgain(items, CECON, CECKTINONS_VOUCHER1, VISIT_HARNE);
        quest.giveAgain(items, HARNE, CECKTINONS_VOUCHER2, GATHER_THE_BONES, RETURN_WITH_THE_BONES);
        quest.giveAgain(items, HARNE, SOUL_CATCHER, BRING_THE_SOUL_CATCHER);
        quest.giveAgain(items, CECON, PRESERVE_OIL, HUNT_THE_ZOMBIE);
        quest.giveAgain(items, CECON, STEELBENDERS_HEAD, BRING_STEELBENDERS_HEAD);

        // Also at the next step: who has lost bones or the head since then hunts them again.
        quest.kill(DOOM_SOLDIER, SKELETON_HUNTER, SKELETON_HUNTER_ARCHER)
                .atStep(GATHER_THE_BONES, RETURN_WITH_THE_BONES)
                .byRandomMember(player -> items.count(player, BONE_FRAGMENT) < BONES)
                .run(this::collectBones);
        quest.kill(MARSH_ZOMBIE)
                .atStep(HUNT_THE_ZOMBIE, RETURN_WITH_THE_ZOMBIE_HEAD)
                .byRandomMember(this::needsTheHead)
                .run(this::cutTheHead);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), KAROYDS_LETTER, 1);
        click.open("30307-05.htm");
    }

    private void takeTheLetter(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, KAROYDS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(VISIT_HARNE);
        items.give(player, CECKTINONS_VOUCHER1, 1);
        talk.open("30132-01.html");
    }

    private void takeTheVoucher(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, CECKTINONS_VOUCHER1, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(GATHER_THE_BONES);
        items.give(player, CECKTINONS_VOUCHER2, 1);
        talk.open("30144-01.html");
    }

    private void collectBones(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), BONE_FRAGMENT, 1, BONES)) {
            kill.progress().advanceQuietlyTo(RETURN_WITH_THE_BONES);
        }
    }

    private void takeTheBones(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, BONE_FRAGMENT) < BONES) {
            talk.open("30144-02.html");
            return;
        }

        talk.progress().advanceTo(BRING_THE_SOUL_CATCHER);
        items.take(player, CECKTINONS_VOUCHER2, 1);
        items.take(player, BONE_FRAGMENT, BONES);
        items.give(player, SOUL_CATCHER, 1);
        talk.open("30144-03.html");
    }

    private void takeTheSoulCatcher(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, SOUL_CATCHER, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(HUNT_THE_ZOMBIE);
        items.give(player, PRESERVE_OIL, 1);
        talk.open("30132-03.html");
    }

    private boolean needsTheHead(Player player) {
        // The oil is used up with the first head: a second one is cut without it.
        return !items.has(player, ZOMBIE_HEAD)
                && (items.has(player, PRESERVE_OIL)
                        || quests.of(player, getClass()).isAtStep(RETURN_WITH_THE_ZOMBIE_HEAD));
    }

    private void cutTheHead(QuestKill kill) {
        final Player player = kill.player();
        if (items.collect(player, kill.npc(), ZOMBIE_HEAD, 1, 1, 1, HEAD_CHANCE, false)) {
            items.takeAll(player, PRESERVE_OIL);
            kill.progress().advanceTo(RETURN_WITH_THE_ZOMBIE_HEAD);
        }
    }

    private void takeTheZombieHead(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, ZOMBIE_HEAD, 1)) {
            talk.open("30132-04.html");
            return;
        }

        talk.progress().advanceTo(BRING_STEELBENDERS_HEAD);
        items.give(player, STEELBENDERS_HEAD, 1);
        talk.open("30132-05.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, STEELBENDERS_HEAD)) {
            talk.openNothingHere();
            return;
        }

        if ((player.getLevel() < ROOKIE_UNDER_LEVEL) && !player.isMageClass()) {
            items.give(player, SOULSHOTS_FOR_BEGINNERS, 7000);
            player.tell(new SoundPlayed("tutorial_voice_026"));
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
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        quests.rewardExperience(player, 46663, 3999);
        items.rewardAdena(player, 19799);
        items.reward(player, BLOODSABER, 1);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30307-07.html");
    }
}
