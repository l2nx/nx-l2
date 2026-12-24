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
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.sql.PetNameTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.pet.PetBags;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class NamePetHandler implements ContextCommandHandler<Player, NamePet> {
    private static final int MAX_LENGTH = 8;

    private final PetNameTable names;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, NamePet command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            return;
        }
        final Pet pet = PetBags.petOf(player);
        if (pet == null) {
            return;
        }

        final String name = command.name();
        if (hasName(pet)) {
            player.tell(MessageKey.YOU_CANNOT_SET_THE_NAME_OF_THE_PET);
        } else if (StringUtils.isEmpty(name) || (name.length() > MAX_LENGTH)) {
            player.tell(MessageKey.YOUR_PET_S_NAME_CAN_BE_UP_TO_8_CHARACTERS_IN_LENGTH);
        } else if (name.contains(" ")) {
            player.tell(MessageKey.THERE_IS_A_SPACE_IN_THE_NAME);
        } else if (!names.isValidPetName(name)) {
            player.tell(MessageKey.AN_INVALID_CHARACTER_IS_INCLUDED_IN_THE_PET_S_NAME);
        } else {
            names.checkPetName(name, pet.getTemplate().getId(), taken -> name(player, pet, name, taken));
        }
    }

    private static void name(Player player, Pet pet, String name, boolean taken) {
        if (taken) {
            player.tell(MessageKey.THIS_IS_ALREADY_IN_USE_BY_ANOTHER_PET);
        } else if ((player.getSummon() == pet) && !hasName(pet)) {
            // It may have left or got a name while the name was looked up.
            pet.setName(name);
            pet.storeMe();
            pet.updateAndBroadcastStatus();
        }
    }

    private static boolean hasName(Pet pet) {
        return StringUtils.isNotEmpty(pet.getName());
    }
}
