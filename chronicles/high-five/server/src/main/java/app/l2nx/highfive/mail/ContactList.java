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
package app.l2nx.highfive.mail;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.social.model.CharacterContact;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The contacts of a loaded character, kept in memory; the character's write-behind saves them.
 * <p>
 * TODO: System messages:<br>
 * ADD: 3223: The previous name is being registered. Please try again later.<br>
 * DEL 3219: $s1 was successfully deleted from your Contact List.<br>
 * DEL 3217: The name is not currently registered.
 * @author UnAfraid, mrTJO
 */
@SingleWriter
public class ContactList {
    private static final int MAX_CONTACTS = 100;
    private static final ComponentKey<Kept> KEPT = ComponentKey.of(Kept.class);

    private final Player player;
    // Insertion order is the order of the client's contact list.
    private final Map<UUID, String> contacts = new LinkedHashMap<>();

    public ContactList(Player player) {
        this.player = player;
    }

    private record Kept(ContactList contacts) {}

    public static ContactList of(Player player) {
        WorldPartition.assertOwner();
        final Kept kept = KEPT.get(player);
        if (kept != null) {
            return kept.contacts();
        }
        final ContactList empty = new ContactList(player);
        KEPT.attach(player, new Kept(empty));
        return empty;
    }

    public List<String> getAllContacts() {
        WorldPartition.assertOwner();
        return List.copyOf(contacts.values());
    }

    /** @param stored the names of the contacts by character id */
    public void restore(Map<UUID, String> stored) {
        WorldPartition.assertOwner();
        contacts.clear();
        final String ownName = player.getName();
        stored.forEach((contactId, name) -> {
            if (!name.equals(ownName)) {
                contacts.put(contactId, name);
            }
        });
    }

    public List<CharacterContact> rows(UUID characterId) {
        WorldPartition.assertOwner();
        return contacts.keySet().stream()
                .map(contactId -> new CharacterContact(CharacterContact.Key.builder()
                        .characterId(characterId)
                        .contactCharacterId(contactId)
                        .build()))
                .toList();
    }

    /** Without a message: the character was deleted. */
    public void forget(UUID characterId) {
        WorldPartition.assertOwner();
        contacts.remove(characterId);
    }

    public boolean add(String name) {
        WorldPartition.assertOwner();
        if (contacts.containsValue(name)) {
            player.tell(MessageKey.THE_NAME_ALREADY_EXISTS_ON_THE_ADDED_LIST);
            return false;
        }

        if (player.getName().equals(name)) {
            player.tell(MessageKey.YOU_CANNOT_ADD_YOUR_OWN_NAME);
            return false;
        }

        if (contacts.size() >= MAX_CONTACTS) {
            player.tell(MessageKey.THE_MAXIMUM_NUMBER_OF_NAMES_100_HAS_BEEN_REACHED_YOU_CANNOT_REGISTER_ANY_MORE);
            return false;
        }

        final int contactHandle = CharInfoTable.getInstance().getIdByName(name);
        final UUID contactId = contactHandle < 1
                ? null
                : IdManager.getInstance().findId(contactHandle).orElse(null);
        if (contactId == null) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.THE_NAME_S1_DOESN_T_EXIST_PLEASE_TRY_ANOTHER_NAME);
            sm.text(name);
            player.tell(sm.build());
            return false;
        }

        for (String contactName : contacts.values()) {
            if (contactName.equalsIgnoreCase(name)) {
                player.tell(MessageKey.THE_NAME_ALREADY_EXISTS_ON_THE_ADDED_LIST);
                return false;
            }
        }

        contacts.put(contactId, name);
        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_WAS_SUCCESSFULLY_ADDED_TO_YOUR_CONTACT_LIST);
        sm.text(name);
        player.tell(sm.build());
        return true;
    }

    public void remove(String name) {
        WorldPartition.assertOwner();
        if (!contacts.values().remove(name)) {
            player.tell(MessageKey.THE_NAME_IS_NOT_CURRENTLY_REGISTERED);
            return;
        }

        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.S1_WAS_SUCCESSFULLY_DELETED_FROM_YOUR_CONTACT_LIST);
        sm.text(name);
        player.tell(sm.build());
    }
}
