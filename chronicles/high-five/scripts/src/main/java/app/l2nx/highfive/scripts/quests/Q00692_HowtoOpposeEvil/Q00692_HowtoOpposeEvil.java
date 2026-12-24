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
package app.l2nx.highfive.scripts.quests.Q00692_HowtoOpposeEvil;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * How to Oppose Evil (692)
 * @author Gigiikun
 */
@RequiredArgsConstructor
public final class Q00692_HowtoOpposeEvil implements Script {
    // NPCs
    private static final int DILIOS = 32549;
    private static final int KIRKLAN = 32550;

    // Items
    private static final int LEKONS_CERTIFICATE = 13857;
    private static final int FREED_SOUL_FRAGMENT = 13863;
    private static final int SEAL_OF_TIAT = 13864;
    private static final int DRAGONKIN_CHARM_FRAGMENT = 13865;
    private static final int RESTLESS_SOUL = 13866;
    private static final int TIAT_CHARM = 13867;
    private static final int CONCENTRATED_SPIRIT_ENERGY = 15535;
    private static final int SPIRIT_STONE_DUST = 15536;

    // Rewards
    private static final int ADENA = 57;
    private static final int FREED_SOUL = 13796;
    private static final int PORTION_OF_A_SOUL = 13798;
    private static final int DRAGONKIN_CHARM = 13841;
    private static final int SPIRIT_STONE_FRAGMENT = 15486;

    // Monsters
    private static final int[] SEED_OF_INFINITY = {22509, 22510, 22511, 22512, 22513, 22514, 22515};
    private static final int[] SEED_OF_DESTRUCTION = {
        22537, 22538, 22539, 22540, 22541, 22542, 22543, 22544, 22546, 22547, 22548, 22549, 22550, 22551, 22552, 22593,
        22596, 22597
    };
    private static final int[] SEED_OF_ANNIHILATION = {
        22746, 22747, 22748, 22749, 22750, 22751, 22752, 22753, 22754, 22755, 22756, 22757, 22758, 22759, 22760, 22761,
        22762, 22763, 22764, 22765
    };

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int NO_LIMIT = 0;

    private static final int PROOF_OF_POWER = 1;
    private static final int MEET_KIRKLAN = 2;
    private static final int OPPOSE_THE_EVIL = 3;

    private static final List<Exchange> EXCHANGES = List.of(
            Exchange.builder()
                    .item(FREED_SOUL_FRAGMENT)
                    .lot(5)
                    .reward(FREED_SOUL)
                    .perLot(1)
                    .paidPage("32550-07.htm")
                    .shortPage("32550-08.htm")
                    .build(),
            Exchange.builder()
                    .item(PORTION_OF_A_SOUL)
                    .lot(1)
                    .reward(ADENA)
                    .perLot(5000)
                    .paidPage("32550-09.htm")
                    .shortPage("32550-10.htm")
                    .build(),
            Exchange.builder()
                    .item(DRAGONKIN_CHARM_FRAGMENT)
                    .lot(5)
                    .reward(DRAGONKIN_CHARM)
                    .perLot(1)
                    .paidPage("32550-12.htm")
                    .shortPage("32550-13.htm")
                    .build(),
            Exchange.builder()
                    .item(TIAT_CHARM)
                    .lot(1)
                    .reward(ADENA)
                    .perLot(5000)
                    .paidPage("32550-14.htm")
                    .shortPage("32550-15.htm")
                    .build(),
            Exchange.builder()
                    .item(SPIRIT_STONE_DUST)
                    .lot(5)
                    .reward(SPIRIT_STONE_FRAGMENT)
                    .perLot(1)
                    .paidPage("32550-17.htm")
                    .shortPage("32550-18.htm")
                    .build(),
            Exchange.builder()
                    .item(CONCENTRATED_SPIRIT_ENERGY)
                    .lot(1)
                    .reward(ADENA)
                    .perLot(5000)
                    .paidPage("32550-19.htm")
                    .shortPage("32550-20.htm")
                    .build());

    private final Quests quests;
    private final Items items;

    /** @param paidPage also the name of the link */
    @Builder(toBuilder = true)
    private record Exchange(int item, int lot, int reward, int perLot, String paidPage, String shortPage) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 692);

        quest.start(DILIOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32549-00.htm")
                .offer("32549-01.htm")
                .pages("32549-02.htm")
                .accept("32549-03.htm");

        quest.talk(DILIOS).atStep(PROOF_OF_POWER).run(this::takeCertificate);
        quest.talk(DILIOS).atStep(MEET_KIRKLAN).open("32549-05.htm");
        quest.talk(KIRKLAN).atStep(MEET_KIRKLAN).open("32550-01.htm");
        quest.talk(KIRKLAN)
                .atStep(OPPOSE_THE_EVIL)
                .run(talk -> talk.open(hasAnyFind(talk.player()) ? "32550-05.htm" : "32550-04.htm"));

        quest.link(KIRKLAN, "32550-01.htm", "32550-02.htm", "32550-03.htm")
                .atStep(MEET_KIRKLAN, OPPOSE_THE_EVIL)
                .open();
        quest.link(KIRKLAN, "32550-04.htm")
                .atStep(MEET_KIRKLAN, OPPOSE_THE_EVIL)
                .run(click -> {
                    click.progress().advanceQuietlyTo(OPPOSE_THE_EVIL);
                    click.open("32550-04.htm");
                });
        quest.link(KIRKLAN, "32550-05.htm", "32550-06.htm", "32550-11.htm", "32550-16.htm", "32550-21.htm")
                .atStep(OPPOSE_THE_EVIL)
                .open();
        EXCHANGES.forEach(deal ->
                quest.link(KIRKLAN, deal.paidPage()).atStep(OPPOSE_THE_EVIL).run(click -> exchange(click, deal)));

        quest.kill(SEED_OF_INFINITY)
                .atStep(OPPOSE_THE_EVIL)
                .byRandomMember()
                .run(kill -> collect(kill, FREED_SOUL_FRAGMENT, 0.5));
        quest.kill(SEED_OF_DESTRUCTION)
                .atStep(OPPOSE_THE_EVIL)
                .byRandomMember()
                .run(kill -> collect(kill, DRAGONKIN_CHARM_FRAGMENT, 0.25));
        quest.kill(SEED_OF_ANNIHILATION)
                .atStep(OPPOSE_THE_EVIL)
                .byRandomMember()
                .run(kill -> collect(kill, SPIRIT_STONE_DUST, 0.125));
    }

    private void collect(QuestKill kill, int item, double chance) {
        items.collect(kill.player(), kill.npc(), item, 1, NO_LIMIT, chance);
    }

    private void takeCertificate(QuestTalk talk) {
        if (!items.has(talk.player(), LEKONS_CERTIFICATE)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(talk.player(), LEKONS_CERTIFICATE);
        talk.progress().advanceQuietlyTo(MEET_KIRKLAN);
        talk.open("32549-04.htm");
    }

    private boolean hasAnyFind(Player player) {
        return IntStream.of(
                        FREED_SOUL_FRAGMENT,
                        SEAL_OF_TIAT,
                        DRAGONKIN_CHARM_FRAGMENT,
                        RESTLESS_SOUL,
                        TIAT_CHARM,
                        CONCENTRATED_SPIRIT_ENERGY,
                        SPIRIT_STONE_DUST)
                .anyMatch(item -> items.has(player, item));
    }

    private void exchange(QuestClick click, Exchange deal) {
        final long lots = items.count(click.player(), deal.item()) / deal.lot();
        if (lots == 0) {
            click.open(deal.shortPage());
            return;
        }

        items.reward(click.player(), deal.reward(), deal.perLot() * lots);
        items.take(click.player(), deal.item(), deal.lot() * lots);
        click.open(deal.paidPage());
    }
}
