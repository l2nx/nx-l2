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
package app.l2nx.highfive.scripts.ai.others.SubclassCertification;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.Certificates;
import java.util.List;
import java.util.Map;

/**
 * The village masters certify the subclasses of their classes and give the books of the certificates.
 *
 * @author xban1x, jurchiks
 */
public final class SubclassCertification implements Script {
    // @formatter:off
    private static final int[] VILLAGE_MASTERS = {
        30026, 30031, 30037, 30066, 30070, 30109, 30115, 30120, 30154, 30174,
        30175, 30176, 30187, 30191, 30195, 30288, 30289, 30290, 30297, 30358,
        30373, 30462, 30474, 30498, 30499, 30500, 30503, 30504, 30505, 30508,
        30511, 30512, 30513, 30520, 30525, 30565, 30594, 30595, 30676, 30677,
        30681, 30685, 30687, 30689, 30694, 30699, 30704, 30845, 30847, 30849,
        30854, 30857, 30862, 30865, 30894, 30897, 30900, 30905, 30910, 30913,
        31269, 31272, 31276, 31279, 31285, 31288, 31314, 31317, 31321, 31324,
        31326, 31328, 31331, 31334, 31336, 31755, 31958, 31961, 31965, 31968,
        31974, 31977, 31996, 32092, 32093, 32094, 32095, 32096, 32097, 32098,
        32145, 32146, 32147, 32150, 32153, 32154, 32157, 32158, 32160, 32171,
        32193, 32199, 32202, 32213, 32214, 32221, 32222, 32229, 32230, 32233,
        32234
    };
    // @formatter:on
    private static final int CERTIFICATE_EMERGENT_ABILITY = 10280;
    private static final int CERTIFICATE_MASTER_ABILITY = 10612;
    private static final int MIN_LEVEL = 65;
    private static final String NOT_SUBCLASS = "NotSubclass.html";

    /** The books of the two lists below are in this order. */
    private static final List<CategoryType> CLASS_GROUPS = List.of(
            CategoryType.SUB_GROUP_WARRIOR,
            CategoryType.SUB_GROUP_ROGUE,
            CategoryType.SUB_GROUP_KNIGHT,
            CategoryType.SUB_GROUP_SUMMONER,
            CategoryType.SUB_GROUP_WIZARD,
            CategoryType.SUB_GROUP_HEALER,
            CategoryType.SUB_GROUP_ENCHANTER);
    /** Certificate - Warrior Ability and so on. */
    private static final List<Integer> ABILITY_CERTIFICATES = List.of(10281, 10283, 10282, 10286, 10284, 10285, 10287);
    /** Transformation Sealbook: Divine Warrior and so on. */
    private static final List<Integer> TRANSFORMATION_SEALBOOKS =
            List.of(10289, 10290, 10288, 10294, 10292, 10291, 10293);

    @Override
    public void register(ScriptRegistration on) {
        on.npc(VILLAGE_MASTERS)
                .talk(talk -> talk.open("Main.html"))
                .pages("Main.html", "Explanation.html", "NotObtain.html")
                .link("GetCertified", SubclassCertification::showList)
                .link("Obtain65", click -> offerEmergent(click, "65", "common skill", "lvl65Emergent"))
                .link("Obtain70", click -> offerEmergent(click, "70", "common skill", "lvl70Emergent"))
                .link("Obtain75", SubclassCertification::offerClassAbility)
                .link("Obtain80", click -> offerEmergent(click, "80", "transformation skill", "lvl80Class"))
                .link("lvl65Emergent", click -> certify(click, CERTIFICATE_EMERGENT_ABILITY, 65))
                .link("lvl70Emergent", click -> certify(click, CERTIFICATE_EMERGENT_ABILITY, 70))
                .link("lvl75Master", click -> certify(click, CERTIFICATE_MASTER_ABILITY, 75))
                .link("lvl75Class", click -> certifyByClass(click, ABILITY_CERTIFICATES, 75))
                .link("lvl80Class", click -> certifyByClass(click, TRANSFORMATION_SEALBOOKS, 80));
    }

    private static void showList(Click click) {
        final Player player = click.player();
        if (!PlayerClasses.of(player).isSubclassInPlay()) {
            click.open(NOT_SUBCLASS);
        } else if (player.getLevel() < MIN_LEVEL) {
            click.open("NotMinLevel.html");
        } else if (((VillageMaster) click.npc()).isMasterOf(player.getPlayerClass())) {
            click.open("CertificationList.html");
        } else {
            click.open("WrongVillageMaster.html");
        }
    }

    private static void offerEmergent(Click click, String level, String skillType, String event) {
        click.open(
                "EmergentAbility.html",
                Map.of(
                        "class", PlayerClasses.nameInPlay(click.player()),
                        "level", level,
                        "skilltype", skillType,
                        "event", event));
    }

    private static void offerClassAbility(Click click) {
        click.open("ClassAbility.html", Map.of("class", PlayerClasses.nameInPlay(click.player())));
    }

    private static void certifyByClass(Click click, List<Integer> books, int level) {
        for (int group = 0; group < CLASS_GROUPS.size(); group++) {
            if (click.player().isInCategory(CLASS_GROUPS.get(group))) {
                certify(click, books.get(group), level);
                return;
            }
        }
    }

    private static void certify(Click click, int book, int level) {
        final Player player = click.player();
        // The page may still be open from before the player went back to the main class.
        if (!PlayerClasses.of(player).isSubclassInPlay()) {
            click.open(NOT_SUBCLASS);
            return;
        }

        final Certificate certificate =
                new Certificate(level, PlayerClasses.of(player).getIndex());
        if (Certificates.of(player).containsKey(certificate)) {
            click.open("AlreadyReceived.html");
        } else if (player.getLevel() < level) {
            click.open("LowLevel.html", Map.of("level", Integer.toString(level)));
        } else {
            final Item item = Items.grant(ItemProcessType.QUEST, player, book, 1, player.getTarget());
            if (item != null) {
                Certificates.take(player, certificate, item);
                click.open("GetAbility.html");
            }
        }
    }
}
