/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pvp;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.KarmaLossData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** What a murder brings, and how a murderer gets rid of it. The number itself every creature has. */
public final class Karma {
    /** Less than this goes with one death. */
    private static final int LITTLE = 200;

    private Karma() {}

    public static void addForAMurder(Player murderer, boolean ofASummon) {
        murderer.setKarma(murderer.getKarma() + ofAMurder(Kills.murders(murderer), ofASummon));
    }

    /** @param before the murders before this one */
    static int ofAMurder(int before, boolean ofASummon) {
        if (ofASummon) {
            final int karma = (int) ((((before * 0.375) + 1) * 60) * 4) - 150;
            if (karma > 10_800) {
                return 10_800;
            }
        }
        if (before < 99) {
            return (int) ((((before * 0.5) + 1) * 60) * 12);
        }
        return before < 180 ? (int) ((((before * 0.125) + 37.75) * 60) * 12) : 43_200;
    }

    public static void workOff(Player player, long exp) {
        if (player.isCursedWeaponEquipped() || (player.getKarma() <= 0) || player.isInsideZone(ZoneId.PVP)) {
            return;
        }
        final double worth = exp > 0 ? exp / RatesConfig.RATE_KARMA_LOST : -exp;
        final int lost = (int) (worth / KarmaLossData.getInstance().getModifier(player.getLevel()) / 30);
        if (lost > 0) {
            player.setKarma(player.getKarma() - lost);
            player.tell(MessageShown.builder(MessageKey.YOUR_KARMA_HAS_BEEN_CHANGED_TO_S1)
                    .number(player.getKarma())
                    .build());
        }
    }

    // TODO: replace this temporary karma reduction when the retail formula is implemented
    public static void takeForADeath(Player dead) {
        final int karma = dead.getKarma();
        if (karma > 0) {
            dead.setKarma(karma < LITTLE ? 0 : karma - (karma / 4));
        }
    }
}
