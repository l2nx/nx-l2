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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.protocol.game.p267.clientpackets.CMagicSkillUse;

public class RequestMagicSkillUse extends ClientPacket {
    private int magicId;
    private boolean ctrlPressed;
    private boolean shiftPressed;

    @Override
    protected void readImpl() {
        final CMagicSkillUse packet = CMagicSkillUse.decode(frame());
        magicId = packet.skillId();
        ctrlPressed = packet.ctrlPressed();
        shiftPressed = packet.shiftPressed();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // Get the level of the used skill.
        Skill skill = player.getKnownSkill(magicId);
        if (skill == null) {
            // Player doesn't know this skill, maybe it's the display Id.
            skill = player.getCustomSkill(magicId);
            if (skill == null) {
                skill = player.getTransformSkill(magicId);
                if (skill == null) {
                    player.sendPacket(ActionFailed.STATIC_PACKET);

                    // if (_magicId > 0)
                    // {
                    // LOGGER.warning("Skill Id " + _magicId + " not found in player: " + player);
                    // }
                    return;
                }
            }
        }

        if (!SkillRequest.isAllowed(player, skill)) {
            return;
        }

        player.onActionRequest();

        // Stop if use self-buff (except if on AirShip or Boat).
        if ((skill.isContinuous() && !skill.isDebuff() && (skill.getTargetType() == TargetType.SELF))
                && (!player.isInAirShip() || !player.isInBoat())) {
            player.getAI().setIntentionMoveTo(player.getLocation());
        }

        player.useMagic(skill, ctrlPressed, shiftPressed);
    }
}
