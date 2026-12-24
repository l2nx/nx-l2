/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.view.AbnormalsShown;
import app.l2nx.highfive.skill.view.ParticipantAbnormalsShown;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown.Kind;

/** Who sees the icons of the effects on a creature. Called once in a pass for each whose effects have changed. */
public final class AbnormalIcons {
    private AbnormalIcons() {}

    public static void show(Creature creature) {
        WorldPartition.assertOwner();
        if (creature instanceof Player player) {
            final EffectList effects = player.getEffectList();
            final BuffInfo potion = effects.healingPotion();
            if (potion != null) {
                effects.shortBuffStatusUpdate(potion);
            }
            player.tell(new AbnormalsShown(effects.icons(true)));
        }
        showToOthers(creature);
    }

    /** Without the player itself. */
    public static void showToOthers(Creature creature) {
        WorldPartition.assertOwner();
        if (creature instanceof Player player) {
            if (player.isInParty()) {
                player.getParty().tell(iconsOf(player, Kind.PLAYER, false));
            }
            showToSpectators(player);
        } else if (creature instanceof Summon summon && summon.getOwner() != null) {
            final Player owner = summon.getOwner();
            final Kind kind = summon.isServitor() ? Kind.SERVITOR : Kind.PET;
            if (owner.isInParty()) {
                owner.getParty().broadcastToPartyMembers(owner, iconsOf(summon, kind, false));
            }
            owner.tell(iconsOf(summon, kind, true));
        }
    }

    // A toggle is no business of the party.
    private static PartyMemberAbnormalsShown iconsOf(Creature creature, Kind kind, boolean withToggles) {
        return new PartyMemberAbnormalsShown(
                creature.getObjectId(), kind, creature.getEffectList().icons(withToggles));
    }

    private static void showToSpectators(Player player) {
        if (!OlympiadMatches.isInArena(player) || !OlympiadMatches.hasBegun(player)) {
            return;
        }
        final OlympiadGameTask game = OlympiadGameManager.getInstance().getOlympiadTask(OlympiadMatches.idOf(player));
        if ((game != null) && game.isBattleStarted()) {
            game.getZone()
                    .tellSpectators(new ParticipantAbnormalsShown(
                            player.getObjectId(), player.getEffectList().icons(true)));
        }
    }
}
