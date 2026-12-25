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
package app.l2nx.highfive.scripts.quests.Q00345_MethodToRaiseTheDead;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Method to Raise the Dead (345)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00345_MethodToRaiseTheDead implements Script {
    // NPCs
    private static final int ROMAN = 30897;
    private static final int XENOVIA = 30912;
    private static final int DOROTHY = 30970;
    private static final int ORPHEUS = 30971;
    private static final int MEDIUM_JAR = 30973;

    // Items
    private static final int IMPERIAL_DIAMOND = 3456;
    private static final int VICTIMS_ARM_BONE = 4274;
    private static final int VICTIMS_THIGH_BONE = 4275;
    private static final int VICTIMS_SKULL = 4276;
    private static final int VICTIMS_RIB_BONE = 4277;
    private static final int VICTIMS_SPINE = 4278;
    private static final int USELESS_BONE_PIECES = 4280;
    private static final int POWDER_TO_SUMMON_DEAD_SOULS = 4281;
    private static final int BILL_OF_IASON_HEINE = 4407;

    private static final int[] BONES = {
        VICTIMS_ARM_BONE, VICTIMS_THIGH_BONE, VICTIMS_SKULL, VICTIMS_RIB_BONE, VICTIMS_SPINE
    };

    // Monsters
    private static final int CROKIAN = 20789;
    private static final int CROKIAN_WARRIOR = 20791;
    /** Percent, for each of the bones; what the player has already comes as useless pieces. */
    private static final int CHANCE_OF_A_BONE = 6;
    /** Percent, beside those of the bones. */
    private static final int CHANCE_OF_PIECES = 31;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int NO_LIMIT = 0;
    private static final int PRICE_OF_THE_POWDER = 1_000;
    private static final int PRICE_OF_A_PIECE = 104;
    private static final int SHARE_FOR_A_PIECE = 70;

    private static final int COLLECT_THE_BONES = 1;
    private static final int FIND_THE_DARK_ELF = 2;
    private static final int USE_THE_JAR = 3;
    private static final int WHAT_DOROTHY_WANTED = 6;
    private static final int WHO_IS_THIS = 7;

    private static final QuestCounter HEARD_OF_THE_PARTNERS = QuestCounter.named("heardOfThePartners");

    /** Who answers from the jar. */
    private static final QuestCounter SPIRIT = QuestCounter.named("spirit");

    private static final int NOBODY_CALLED = 0;
    private static final int OLIVER = 1;
    private static final int CLARINE = 2;
    private static final int STRANGER = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 345)
                .items(
                        VICTIMS_ARM_BONE,
                        VICTIMS_THIGH_BONE,
                        VICTIMS_SKULL,
                        VICTIMS_RIB_BONE,
                        VICTIMS_SPINE,
                        USELESS_BONE_PIECES,
                        POWDER_TO_SUMMON_DEAD_SOULS);

        registerDorothy(quest);
        registerXenovia(quest);
        registerTheJar(quest);
        registerTheBuyers(quest);

        // Also at the next steps, for who has lost a bone on the way.
        quest.kill(CROKIAN, CROKIAN_WARRIOR)
                .atStep(COLLECT_THE_BONES, FIND_THE_DARK_ELF, USE_THE_JAR)
                .byRandomMember(this::isHunting)
                .run(this::searchTheCrokian);
    }

    private void registerDorothy(QuestRegistration quest) {
        quest.start(DOROTHY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30970-04.htm")
                .offer("30970-01.htm")
                .accept("30970-02.htm");
        quest.talk(DOROTHY).atStep(COLLECT_THE_BONES).run(this::showDorothyTheBones);
        quest.link(DOROTHY, "30970-03.html").atStep(COLLECT_THE_BONES).run(click -> {
            click.progress().set(HEARD_OF_THE_PARTNERS, 1);
            click.open("30970-03.html");
        });
        quest.link(DOROTHY, "30970-07.html").atStep(COLLECT_THE_BONES).run(click -> {
            if (items.hasAll(click.player(), BONES)) {
                click.progress().advanceTo(FIND_THE_DARK_ELF);
                click.open("30970-07.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.talk(DOROTHY)
                .atStep(FIND_THE_DARK_ELF)
                .run(talk -> talk.open(items.hasAll(talk.player(), BONES) ? "30970-08.html" : "30970-05.html"));
        quest.talk(DOROTHY).atStep(USE_THE_JAR).run(talk -> {
            if (spiritOf(talk.progress()) != NOBODY_CALLED) {
                talk.open("30970-10.html");
            } else {
                talk.open(items.hasAll(talk.player(), BONES) ? "30970-09.html" : "30970-05.html");
            }
        });
        quest.talk(DOROTHY).atStep(WHAT_DOROTHY_WANTED).run(talk -> {
            items.give(talk.player(), BILL_OF_IASON_HEINE, 3);
            finish(talk, 5_390);
            talk.open("30970-11.html");
        });
        quest.talk(DOROTHY).atStep(WHO_IS_THIS).run(talk -> {
            if (ClockBridge.random().nextInt(100) <= 92) {
                items.give(talk.player(), BILL_OF_IASON_HEINE, 5);
            } else {
                items.give(talk.player(), IMPERIAL_DIAMOND, 1);
            }
            finish(talk, 3_040);
            talk.open("30970-12.html");
        });
    }

    private void registerXenovia(QuestRegistration quest) {
        quest.talk(XENOVIA).atStep(FIND_THE_DARK_ELF).open("30912-01.html");
        quest.link(XENOVIA, "30912-02.html", "30912-05.html")
                .atStep(FIND_THE_DARK_ELF)
                .open();
        quest.link(XENOVIA, "30912-03.html").atStep(FIND_THE_DARK_ELF).run(this::buyThePowder);
        quest.talk(XENOVIA)
                .atStep(USE_THE_JAR, WHAT_DOROTHY_WANTED, WHO_IS_THIS)
                .open("30912-06.html");
        quest.giveAgain(
                items,
                XENOVIA,
                POWDER_TO_SUMMON_DEAD_SOULS,
                progress -> spiritOf(progress) == NOBODY_CALLED,
                USE_THE_JAR);
    }

    private void registerTheJar(QuestRegistration quest) {
        quest.talk(MEDIUM_JAR).atStep(USE_THE_JAR).run(this::openTheJar);
        quest.link(MEDIUM_JAR, "30973-02.html").atStep(USE_THE_JAR).run(click -> {
            switch (spiritOf(click.progress())) {
                case OLIVER -> click.open("30973-02.html");
                case CLARINE -> click.open("30973-04.html");
                case STRANGER -> click.open("30973-06.html");
                default -> click.openNothingHere();
            }
        });
        quest.link(MEDIUM_JAR, "30973-03.html").atStep(USE_THE_JAR).run(click -> explainTo(OLIVER, click));
        quest.link(MEDIUM_JAR, "30973-05.html").atStep(USE_THE_JAR).run(click -> explainTo(CLARINE, click));
        quest.link(MEDIUM_JAR, "30973-07.html").atStep(USE_THE_JAR).run(click -> explainTo(STRANGER, click));
        quest.talk(MEDIUM_JAR).atStep(WHAT_DOROTHY_WANTED, WHO_IS_THIS).open("30973-11.html");
    }

    private void registerTheBuyers(QuestRegistration quest) {
        quest.talk(ORPHEUS).atAnyStep().run(talk -> {
            if (items.has(talk.player(), USELESS_BONE_PIECES)) {
                talk.open("30971-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(ORPHEUS, "30971-02.html").atAnyStep().open();
        quest.link(ORPHEUS, "30971-03.html").atAnyStep().run(this::sellThePieces);
        quest.talk(ROMAN)
                .atAnyStep()
                .run(talk ->
                        talk.open(items.has(talk.player(), BILL_OF_IASON_HEINE) ? "30897-01.html" : "30897-02.html"));
    }

    private static int spiritOf(QuestProgress progress) {
        return progress.get(SPIRIT);
    }

    /** After the first step only for the bones that are missing. */
    private boolean isHunting(Player player) {
        final QuestProgress progress = quests.of(player, getClass());
        return progress.isAtStep(COLLECT_THE_BONES)
                || ((spiritOf(progress) == NOBODY_CALLED) && !items.hasAll(player, BONES));
    }

    private void searchTheCrokian(QuestKill kill) {
        final Player player = kill.player();
        final int roll = ClockBridge.random().nextInt(100);
        final int whole = BONES.length * CHANCE_OF_A_BONE;
        if (roll >= (whole + CHANCE_OF_PIECES)) {
            return;
        }

        final boolean isWhole = roll < whole;
        if (isWhole && !items.has(player, BONES[roll / CHANCE_OF_A_BONE])) {
            items.giveQuestItem(player, BONES[roll / CHANCE_OF_A_BONE], 1);
        } else {
            items.collect(player, kill.npc(), USELESS_BONE_PIECES, 1, 1, NO_LIMIT, 1, isWhole);
        }
    }

    private void showDorothyTheBones(QuestTalk talk) {
        if (talk.progress().get(HEARD_OF_THE_PARTNERS) == 0) {
            talk.progress().set(HEARD_OF_THE_PARTNERS, 1);
            talk.open("30970-03.html");
        } else {
            talk.open(items.hasAll(talk.player(), BONES) ? "30970-06.html" : "30970-05.html");
        }
    }

    private void buyThePowder(QuestClick click) {
        switch (items.exchange(
                click.player(), Items.adena(PRICE_OF_THE_POWDER), Items.item(POWDER_TO_SUMMON_DEAD_SOULS, 1))) {
            case DONE -> {
                click.progress().advanceTo(USE_THE_JAR);
                click.open("30912-03.html");
            }
            case NOT_ENOUGH -> click.open("30912-04.html");
            case REFUSED -> {}
        }
    }

    private void openTheJar(QuestTalk talk) {
        switch (spiritOf(talk.progress())) {
            case OLIVER -> talk.open("30973-08.html");
            case CLARINE -> talk.open("30973-09.html");
            case STRANGER -> talk.open("30973-10.html");
            default -> callASpirit(talk);
        }
    }

    private void callASpirit(QuestTalk talk) {
        final boolean isPaid = items.take(
                talk.player(),
                List.of(
                        Items.item(POWDER_TO_SUMMON_DEAD_SOULS, 1),
                        Items.item(VICTIMS_ARM_BONE, 1),
                        Items.item(VICTIMS_THIGH_BONE, 1),
                        Items.item(VICTIMS_SKULL, 1),
                        Items.item(VICTIMS_RIB_BONE, 1),
                        Items.item(VICTIMS_SPINE, 1)));
        if (!isPaid) {
            talk.open("30973-11.html");
            return;
        }

        final int roll = ClockBridge.random().nextInt(100);
        if (roll <= 39) {
            talk.progress().set(SPIRIT, OLIVER);
        } else {
            talk.progress().set(SPIRIT, roll <= 79 ? CLARINE : STRANGER);
        }
        talk.open("30973-01.html");
    }

    private static void explainTo(int spirit, QuestClick click) {
        if (spiritOf(click.progress()) != spirit) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(spirit == STRANGER ? WHO_IS_THIS : WHAT_DOROTHY_WANTED);
        click.open(
                switch (spirit) {
                    case OLIVER -> "30973-03.html";
                    case CLARINE -> "30973-05.html";
                    default -> "30973-07.html";
                });
    }

    private void sellThePieces(QuestClick click) {
        final Player player = click.player();
        final long pieces = items.count(player, USELESS_BONE_PIECES);
        if (pieces == 0) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, USELESS_BONE_PIECES);
        items.rewardAdena(player, pieces * PRICE_OF_A_PIECE);
        click.open("30971-03.html");
    }

    private void finish(QuestTalk talk, long adena) {
        final Player player = talk.player();
        items.rewardAdena(player, adena + (SHARE_FOR_A_PIECE * items.count(player, USELESS_BONE_PIECES)));
        talk.progress().finishRepeatable();
    }
}
