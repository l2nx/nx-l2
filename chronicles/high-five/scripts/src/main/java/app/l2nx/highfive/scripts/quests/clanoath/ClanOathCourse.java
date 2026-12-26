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
package app.l2nx.highfive.scripts.quests.clanoath;

import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.CompanionProgress;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A member of the Clan Academy earns their armor, and their sponsor pays for it and looks on. */
@Component
@RequiredArgsConstructor
public class ClanOathCourse {
    /** The numbers of the pages the course chooses while it runs; those of an armor are with it. */
    private static final List<String> ANSWERS =
            List.of("04", "05", "07", "08", "09", "10", "12", "14", "15", "16", "17");

    private static final int CRYSTAL_D = 1458;
    private static final int CLAN_OATH_HELM = 7850;

    private static final int MIN_LEVEL = 19;
    private static final int ACADEMY = -1;
    private static final int BOTTLES_OF_BLOOD = 10;
    private static final int LEGS = 8;

    private static final int SLAY_THE_LIZARDMEN = 1;
    private static final int BRING_THE_BLOOD = 2;
    private static final int HELP_WITH_HEAVY_ARMOR = 3;
    private static final int HELP_WITH_LIGHT_ARMOR = 4;
    private static final int HELP_WITH_ROBE = 5;
    private static final int HEAR_THE_MESSAGE = 6;
    private static final int DEFEAT_THE_ARANEID = 7;
    private static final int BRING_THE_LEGS = 8;

    /** One of {@link Armor}, by its place there from 1 on. */
    private static final QuestCounter CHOSEN_ARMOR = QuestCounter.named("chosenArmor");

    private final Quests quests;
    private final Items items;

    private enum Armor {
        HEAVY(
                HELP_WITH_HEAVY_ARMOR,
                922,
                Pages.builder()
                        .chosen("05d")
                        .withoutASponsor("06a")
                        .sponsorIsAway("06")
                        .tooFewCrystals("11")
                        .build(),
                7851,
                7852,
                7853),
        LIGHT(
                HELP_WITH_LIGHT_ARMOR,
                771,
                Pages.builder()
                        .chosen("05e")
                        .withoutASponsor("06b")
                        .sponsorIsAway("06d")
                        .tooFewCrystals("11a")
                        .build(),
                7854,
                7855,
                7856),
        ROBE(
                HELP_WITH_ROBE,
                771,
                Pages.builder()
                        .chosen("05f")
                        .withoutASponsor("06c")
                        .sponsorIsAway("06e")
                        .tooFewCrystals("11a")
                        .build(),
                7857,
                7858,
                7859);

        private final int step;
        private final int crystals;
        private final Pages pages;
        private final int[] parts;

        Armor(int step, int crystals, Pages pages, int... parts) {
            this.step = step;
            this.crystals = crystals;
            this.pages = pages;
            this.parts = parts;
        }

        static Armor madeAt(CompanionProgress progress) {
            return Arrays.stream(values())
                    .filter(armor -> progress.isAtStep(armor.step))
                    .findFirst()
                    .orElse(null);
        }
    }

    /** The numbers of the pages, without the smith. */
    @Builder(toBuilder = true)
    private record Pages(String chosen, String withoutASponsor, String sponsorIsAway, String tooFewCrystals) {
        Stream<String> all() {
            return Stream.of(chosen, withoutASponsor, sponsorIsAway, tooFewCrystals);
        }
    }

    public void register(ScriptRegistration on, ClanOath oath) {
        final QuestRegistration quest = quests.define(on, oath.questId()).items(oath.leg(), oath.blood());
        final int smith = oath.smith();
        final Class<?> self = on.script().getClass();
        Stream.concat(ANSWERS.stream(), Arrays.stream(Armor.values()).flatMap(armor -> armor.pages.all()))
                .forEach(number -> on.requirePage(page(oath, number)));

        quest.start(smith)
                .requires(player -> !quests.of(player, oath.otherQuest()).isStarted(), oath.otherUnderWayPage())
                .requires(player -> !quests.of(player, oath.otherQuest()).isCompleted(), oath.otherDonePage())
                .requires(ClanOathCourse::isAnApprentice, smith + "-02.htm")
                .offer(smith + "-01.htm")
                .accept(smith + "-03.htm");

        oath.lizardmen()
                .forEach(lizardman -> quest.kill(lizardman)
                        .atStep(SLAY_THE_LIZARDMEN, BRING_THE_BLOOD)
                        .byKiller()
                        .run(kill -> drawBlood(kill, oath)));
        quest.talk(smith)
                .atStep(SLAY_THE_LIZARDMEN, BRING_THE_BLOOD)
                .run(afterTheApprentice(
                        oath,
                        self,
                        talk -> talk.open(page(
                                oath, items.count(talk.player(), oath.blood()) < BOTTLES_OF_BLOOD ? "04" : "05"))));
        quest.link(smith, page(oath, "05a"), page(oath, "05b"), page(oath, "05c"), page(oath, "05g"))
                .atStep(SLAY_THE_LIZARDMEN, BRING_THE_BLOOD)
                .open();
        for (Armor armor : Armor.values()) {
            quest.link(smith, page(oath, armor.pages.chosen()))
                    .atStep(SLAY_THE_LIZARDMEN, BRING_THE_BLOOD)
                    .run(click -> choose(click, oath, armor));
        }

        quest.talk(smith)
                .atStep(HELP_WITH_HEAVY_ARMOR, HELP_WITH_LIGHT_ARMOR, HELP_WITH_ROBE)
                .run(afterTheApprentice(oath, self, talk -> askForTheSponsor(talk, oath)));
        quest.talkToHelper(
                smith,
                player -> apprenticeInNeed(player, self) != null,
                talk -> talk.open(page(
                        oath, answerTheSponsor(apprenticeInNeed(talk.player(), self), talk.player(), talk.npc()))));
        on.npc(smith).link(page(oath, "10"), click -> handOverTheCrystals(click, oath, self));

        quest.talk(smith).atStep(HEAR_THE_MESSAGE).run(afterTheApprentice(oath, self, talk -> {
            talk.progress().advanceTo(DEFEAT_THE_ARANEID);
            talk.open(page(oath, "15"));
        }));
        quest.kill(oath.araneid())
                .atStep(DEFEAT_THE_ARANEID, BRING_THE_LEGS)
                .byKiller()
                .run(kill -> takeALeg(kill, oath));
        quest.talk(smith)
                .atStep(DEFEAT_THE_ARANEID, BRING_THE_LEGS)
                .run(afterTheApprentice(oath, self, talk -> reward(talk, oath)));
    }

    private static String page(ClanOath oath, String number) {
        return oath.smith() + "-" + number + ".html";
    }

    private static boolean isAnApprentice(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && (ClanMemberships.subunitOf(player) == ACADEMY)
                && (ClanMemberships.sponsorIdOf(player) > 0);
    }

    private void drawBlood(QuestKill kill, ClanOath oath) {
        if (items.collect(kill.player(), kill.npc(), oath.blood(), 1, BOTTLES_OF_BLOOD)) {
            kill.progress().advanceQuietlyTo(BRING_THE_BLOOD);
        }
    }

    private void choose(QuestClick click, ClanOath oath, Armor armor) {
        if (!items.take(click.player(), oath.blood(), BOTTLES_OF_BLOOD)) {
            click.openNothingHere();
            return;
        }

        click.progress().set(CHOSEN_ARMOR, armor.ordinal() + 1);
        click.progress().advanceTo(armor.step);
        click.open(page(oath, armor.pages.chosen()));
    }

    private Consumer<QuestTalk> afterTheApprentice(ClanOath oath, Class<?> quest, Consumer<QuestTalk> ownStep) {
        return talk -> {
            final Player sponsor = talk.player();
            final CompanionProgress apprentice = apprenticeInNeed(sponsor, quest);
            if ((apprentice != null) && quests.isNear(apprenticeOf(sponsor), talk.npc())) {
                talk.open(page(oath, answerTheSponsor(apprentice, sponsor, talk.npc())));
            } else {
                ownStep.accept(talk);
            }
        };
    }

    private void askForTheSponsor(QuestTalk talk, ClanOath oath) {
        final Pages pages = chosenArmor(talk).pages;
        final int sponsorId = ClanMemberships.sponsorIdOf(talk.player());
        if (sponsorId == 0) {
            talk.open(page(oath, pages.withoutASponsor()));
        } else if (quests.isNear(World.getPlayer(sponsorId), talk.npc())) {
            talk.open(page(oath, "07"));
        } else {
            talk.open(page(oath, pages.sponsorIsAway()));
        }
    }

    /** @return {@code null} for who has no apprentice in the game that waits for them; a member of a clan has one at most */
    private CompanionProgress apprenticeInNeed(Player sponsor, Class<?> quest) {
        final CompanionProgress progress = quests.ofCompanion(sponsor, apprenticeOf(sponsor), quest);
        final boolean needsTheSponsor = (progress != null)
                && progress.isAtStep(HELP_WITH_HEAVY_ARMOR, HELP_WITH_LIGHT_ARMOR, HELP_WITH_ROBE, HEAR_THE_MESSAGE);
        return needsTheSponsor ? progress : null;
    }

    private static Player apprenticeOf(Player sponsor) {
        return World.getPlayer(ClanMemberships.apprenticeIdOf(sponsor));
    }

    private String answerTheSponsor(CompanionProgress apprentice, Player sponsor, Npc smith) {
        if (!quests.isNear(apprenticeOf(sponsor), smith)) {
            return "09";
        }
        return apprentice.isAtStep(HEAR_THE_MESSAGE) ? "12" : "08";
    }

    private void handOverTheCrystals(Click click, ClanOath oath, Class<?> quest) {
        final Player sponsor = click.player();
        final CompanionProgress apprentice = apprenticeInNeed(sponsor, quest);
        if (apprentice == null) {
            click.open(page(oath, "14"));
            return;
        }

        final Armor armor = Armor.madeAt(apprentice);
        if ((armor == null) || !quests.isNear(apprenticeOf(sponsor), click.npc())) {
            click.open(page(oath, answerTheSponsor(apprentice, sponsor, click.npc())));
        } else if (items.take(sponsor, CRYSTAL_D, armor.crystals)) {
            apprentice.advance(armor.step, HEAR_THE_MESSAGE);
            click.open(page(oath, "10"));
        } else {
            click.open(page(oath, armor.pages.tooFewCrystals()));
        }
    }

    private void takeALeg(QuestKill kill, ClanOath oath) {
        final Player sponsor = World.getPlayer(ClanMemberships.sponsorIdOf(kill.player()));
        if (quests.isNear(sponsor, kill.npc()) && items.collect(kill.player(), kill.npc(), oath.leg(), 1, LEGS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_LEGS);
        }
    }

    private void reward(QuestTalk talk, ClanOath oath) {
        final Player player = talk.player();
        if (items.count(player, oath.leg()) < LEGS) {
            talk.open(page(oath, "16"));
            return;
        }

        items.give(player, CLAN_OATH_HELM, 1);
        for (int part : chosenArmor(talk).parts) {
            items.give(player, part, 1);
        }
        talk.progress().finish();
        talk.open(page(oath, "17"));
    }

    private static Armor chosenArmor(QuestTalk talk) {
        return Armor.values()[talk.progress().get(CHOSEN_ARMOR) - 1];
    }
}
