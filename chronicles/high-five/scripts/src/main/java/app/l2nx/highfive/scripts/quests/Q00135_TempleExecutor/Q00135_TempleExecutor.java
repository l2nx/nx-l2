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
package app.l2nx.highfive.scripts.quests.Q00135_TempleExecutor;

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
import java.util.Map;
import java.util.OptionalInt;
import lombok.RequiredArgsConstructor;

/**
 * Temple Executor (135)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00135_TempleExecutor implements Script {
    // NPCs
    private static final int SHEGFIELD = 30068;
    private static final int PANO = 30078;
    private static final int ALEX = 30291;
    private static final int SONIN = 31773;

    // Items
    private static final int STOLEN_CARGO = 10328;
    private static final int HATE_CRYSTAL = 10329;
    private static final int OLD_TREASURE_MAP = 10330;
    private static final int SONINS_CREDENTIALS = 10331;
    private static final int PANOS_CREDENTIALS = 10332;
    private static final int ALEXS_CREDENTIALS = 10333;
    private static final int BADGE_TEMPLE_EXECUTOR = 10334;
    private static final int NEEDED = 10;

    /** The chance of a trophy. */
    private static final Map<Integer, Double> MONSTERS = Map.of(
            20781, 0.439, // Delu Lizardman Shaman
            21104, 0.439, // Delu Lizardman Supplier
            21105, 0.504, // Delu Lizardman Special Agent
            21106, 0.423, // Cursed Seer
            21107, 0.902); // Delu Lizardman Commander

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int MAX_REWARD_LEVEL = 40;

    private static final int PROOF_OF_LOYALTY = 1;
    private static final int HELPING_THE_UNFORTUNATE = 2;
    private static final int UNFORTUNATE_RECOMMENDATION = 3;
    private static final int GET_THE_RECOMMENDATION = 4;
    private static final int EVIDENCE_OF_ASSISTANCE = 5;

    private static final QuestCounter ALEX_HAS_EXPLAINED = QuestCounter.named("alexHasExplained");
    private static final QuestCounter SONIN_HELPED = QuestCounter.named("soninHelped");
    private static final QuestCounter PANO_HELPED = QuestCounter.named("panoHelped");
    private static final QuestCounter CREDENTIALS_HANDED_IN = QuestCounter.named("credentialsHandedIn");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 135)
                .items(
                        STOLEN_CARGO,
                        HATE_CRYSTAL,
                        OLD_TREASURE_MAP,
                        SONINS_CREDENTIALS,
                        PANOS_CREDENTIALS,
                        ALEXS_CREDENTIALS);

        registerShegfield(quest);
        registerAlex(quest);
        registerPano(quest);
        registerSonin(quest);

        // Also at the next step, for who has lost a piece on the way.
        MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atStep(UNFORTUNATE_RECOMMENDATION, GET_THE_RECOMMENDATION)
                .byRandomMember(player -> nextTrophyFor(player).isPresent())
                .run(kill -> collectATrophy(kill, chance)));
    }

    private void registerShegfield(QuestRegistration quest) {
        quest.start(SHEGFIELD)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30068-02.htm")
                .offer("30068-01.htm")
                .accept("30068-03.htm");
        quest.talk(SHEGFIELD).atStep(PROOF_OF_LOYALTY).run(talk -> {
            talk.progress().advanceTo(HELPING_THE_UNFORTUNATE);
            talk.open("30068-04.html");
        });
        quest.link(SHEGFIELD, "30068-04.html").atStep(PROOF_OF_LOYALTY).run(click -> {
            click.progress().advanceTo(HELPING_THE_UNFORTUNATE);
            click.open("30068-04.html");
        });
        quest.talk(SHEGFIELD)
                .atStep(HELPING_THE_UNFORTUNATE, UNFORTUNATE_RECOMMENDATION)
                .open("30068-05.html");
        quest.talk(SHEGFIELD).atStep(GET_THE_RECOMMENDATION).open("30068-06.html");

        quest.talk(SHEGFIELD).atStep(EVIDENCE_OF_ASSISTANCE).run(this::handInTheCredentials);
        quest.link(SHEGFIELD, "30068-08.html", "30068-09.html", "30068-10.html")
                .atStep(EVIDENCE_OF_ASSISTANCE)
                .open();
        quest.link(SHEGFIELD, "30068-11.html").atStep(EVIDENCE_OF_ASSISTANCE).run(this::reward);
    }

    private void registerAlex(QuestRegistration quest) {
        quest.talk(ALEX).atStep(PROOF_OF_LOYALTY).open("30291-01.html");
        quest.talk(ALEX).atStep(HELPING_THE_UNFORTUNATE).run(this::meetAlex);
        quest.link(ALEX, "30291-02a.html", "30291-04.html", "30291-05.html", "30291-06.html")
                .atStep(HELPING_THE_UNFORTUNATE)
                .open();
        quest.link(ALEX, "30291-07.html").atStep(HELPING_THE_UNFORTUNATE).run(click -> {
            click.progress().advanceTo(UNFORTUNATE_RECOMMENDATION);
            click.open("30291-07.html");
        });
        quest.talk(ALEX).atStep(UNFORTUNATE_RECOMMENDATION).open("30291-08.html");
        quest.talk(ALEX).atStep(GET_THE_RECOMMENDATION).run(this::bringAlexTheMaps);
        quest.talk(ALEX).atStep(EVIDENCE_OF_ASSISTANCE).open("30291-11.html");
        quest.giveAgain(
                items,
                ALEX,
                ALEXS_CREDENTIALS,
                progress -> progress.get(CREDENTIALS_HANDED_IN) == 0,
                EVIDENCE_OF_ASSISTANCE);
    }

    private void registerPano(QuestRegistration quest) {
        quest.talk(PANO).atStep(PROOF_OF_LOYALTY).open("30078-01.html");
        quest.talk(PANO).atStep(HELPING_THE_UNFORTUNATE).open("30078-02.html");
        quest.talk(PANO).atStep(UNFORTUNATE_RECOMMENDATION).open("30078-03.html");
        quest.talk(PANO).atStep(GET_THE_RECOMMENDATION).run(this::bringPanoTheCrystals);
        quest.talk(PANO).atStep(EVIDENCE_OF_ASSISTANCE).open("30078-05.html");
        quest.giveAgain(
                items,
                PANO,
                PANOS_CREDENTIALS,
                progress -> hasHelped(progress, PANO_HELPED) && (progress.get(CREDENTIALS_HANDED_IN) == 0),
                GET_THE_RECOMMENDATION,
                EVIDENCE_OF_ASSISTANCE);
    }

    private void registerSonin(QuestRegistration quest) {
        quest.talk(SONIN).atStep(PROOF_OF_LOYALTY).open("31773-01.html");
        quest.talk(SONIN).atStep(HELPING_THE_UNFORTUNATE).open("31773-02.html");
        quest.talk(SONIN).atStep(UNFORTUNATE_RECOMMENDATION).open("31773-03.html");
        quest.talk(SONIN).atStep(GET_THE_RECOMMENDATION).run(this::bringSoninTheCargo);
        quest.talk(SONIN).atStep(EVIDENCE_OF_ASSISTANCE).open("31773-05.html");
        quest.giveAgain(
                items,
                SONIN,
                SONINS_CREDENTIALS,
                progress -> hasHelped(progress, SONIN_HELPED) && (progress.get(CREDENTIALS_HANDED_IN) == 0),
                GET_THE_RECOMMENDATION,
                EVIDENCE_OF_ASSISTANCE);
    }

    /** Nobody reaches the last step without it, also where the old quest has not written it down. */
    private static boolean hasHelped(QuestProgress progress, QuestCounter helped) {
        return progress.isAtStep(EVIDENCE_OF_ASSISTANCE) || (progress.get(helped) == 1);
    }

    private OptionalInt nextTrophyFor(Player player) {
        if (isStillWanted(player, SONIN_HELPED, STOLEN_CARGO)) {
            return OptionalInt.of(STOLEN_CARGO);
        }
        if (isStillWanted(player, PANO_HELPED, HATE_CRYSTAL)) {
            return OptionalInt.of(HATE_CRYSTAL);
        }
        return items.count(player, OLD_TREASURE_MAP) < NEEDED ? OptionalInt.of(OLD_TREASURE_MAP) : OptionalInt.empty();
    }

    private boolean isStillWanted(Player player, QuestCounter helped, int trophy) {
        return (quests.of(player, getClass()).get(helped) == 0) && (items.count(player, trophy) < NEEDED);
    }

    private void collectATrophy(QuestKill kill, double chance) {
        final Player player = kill.player();
        nextTrophyFor(player).ifPresent(trophy -> {
            items.collect(player, kill.npc(), trophy, 1, 1, NEEDED, chance, false);
            if (nextTrophyFor(player).isEmpty()) {
                kill.progress().advanceTo(GET_THE_RECOMMENDATION);
            }
        });
    }

    private void meetAlex(QuestTalk talk) {
        if (talk.progress().get(ALEX_HAS_EXPLAINED) == 1) {
            talk.open("30291-03.html");
        } else {
            talk.progress().set(ALEX_HAS_EXPLAINED, 1);
            talk.open("30291-02.html");
        }
    }

    private void bringSoninTheCargo(QuestTalk talk) {
        if (talk.progress().get(SONIN_HELPED) == 1) {
            talk.open("31773-05.html");
        } else if (items.count(talk.player(), STOLEN_CARGO) >= NEEDED) {
            items.takeAll(talk.player(), STOLEN_CARGO);
            items.give(talk.player(), SONINS_CREDENTIALS, 1);
            talk.progress().set(SONIN_HELPED, 1);
            talk.open("31773-04.html");
        } else {
            talk.open("31773-03.html");
        }
    }

    private void bringPanoTheCrystals(QuestTalk talk) {
        if (talk.progress().get(PANO_HELPED) == 1) {
            talk.open("30078-05.html");
        } else if (items.count(talk.player(), HATE_CRYSTAL) >= NEEDED) {
            items.takeAll(talk.player(), HATE_CRYSTAL);
            items.give(talk.player(), PANOS_CREDENTIALS, 1);
            talk.progress().set(PANO_HELPED, 1);
            talk.open("30078-04.html");
        } else {
            talk.open("30078-03.html");
        }
    }

    private void bringAlexTheMaps(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, OLD_TREASURE_MAP) < NEEDED) {
            talk.open("30291-08.html");
        } else if (items.hasAll(player, PANOS_CREDENTIALS, SONINS_CREDENTIALS)) {
            talk.progress().advanceTo(EVIDENCE_OF_ASSISTANCE);
            items.takeAll(player, OLD_TREASURE_MAP);
            items.give(player, ALEXS_CREDENTIALS, 1);
            talk.open("30291-10.html");
        } else {
            talk.open("30291-09.html");
        }
    }

    private void handInTheCredentials(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().get(CREDENTIALS_HANDED_IN) == 1) {
            talk.open("30068-08.html");
        } else if (items.hasAll(player, PANOS_CREDENTIALS, SONINS_CREDENTIALS, ALEXS_CREDENTIALS)) {
            items.takeAll(player, SONINS_CREDENTIALS, PANOS_CREDENTIALS, ALEXS_CREDENTIALS);
            talk.progress().set(CREDENTIALS_HANDED_IN, 1);
            talk.open("30068-07.html");
        } else {
            talk.open("30068-06.html");
        }
    }

    private void reward(QuestClick click) {
        if (click.progress().get(CREDENTIALS_HANDED_IN) == 0) {
            click.openNothingHere();
            return;
        }

        final Player player = click.player();
        items.give(player, BADGE_TEMPLE_EXECUTOR, 1);
        items.rewardAdena(player, 16_924);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 30_000, 2_000);
        }
        click.progress().finish();
        click.open("30068-11.html");
    }
}
