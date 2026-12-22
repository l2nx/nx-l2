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

import app.l2nx.highfive.data.sql.PetNameTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.util.PacketLimit;

/**
 * @version $Revision: 1.3.4.4 $ $Date: 2005/04/06 16:13:48 $
 */
public class RequestChangePetName extends ClientPacket {
    private String name;

    @Override
    protected void readImpl() {
        name = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            return;
        }

        final Summon pet = player.getSummon();
        if (pet == null) {
            return;
        }

        if (!pet.isPet()) {
            player.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_A_PET);
            return;
        }

        if ((pet.getName() != null) && !pet.getName().isEmpty()) {
            player.sendPacket(SystemMessageId.YOU_CANNOT_SET_THE_NAME_OF_THE_PET);
            return;
        }

        // Pet name limit 1–8 characters.
        if (name.isEmpty() || (name.length() > 8)) {
            player.sendPacket(SystemMessageId.YOUR_PET_S_NAME_CAN_BE_UP_TO_8_CHARACTERS_IN_LENGTH);
            return;
        }

        // No spaces.
        if (name.contains(" ")) {
            player.sendPacket(SystemMessageId.THERE_IS_A_SPACE_IN_THE_NAME);
            return;
        }

        if (!PetNameTable.getInstance().isValidPetName(name)) {
            player.sendPacket(SystemMessageId.AN_INVALID_CHARACTER_IS_INCLUDED_IN_THE_PET_S_NAME);
            return;
        }

        final String requested = name;
        PetNameTable.getInstance().checkPetName(requested, pet.getTemplate().getId(), exists -> {
            if (exists) {
                player.sendPacket(SystemMessageId.THIS_IS_ALREADY_IN_USE_BY_ANOTHER_PET);
                return;
            }
            // The pet may have left or been named while the name was checked.
            if ((player.getSummon() != pet)
                    || ((pet.getName() != null) && !pet.getName().isEmpty())) {
                return;
            }

            pet.setName(requested);
            pet.storeMe();
            pet.updateAndBroadcastStatus();
        });
    }
}
