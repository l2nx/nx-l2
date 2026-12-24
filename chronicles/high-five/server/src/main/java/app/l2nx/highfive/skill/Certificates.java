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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.skill.model.TakenCertificates;
import app.l2nx.highfive.skill.repository.CertificateTable;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * A certified subclass gives a book once for each {@link Certificate}, and the main class learns one skill for each book.
 * Only the paid cancellation makes them free to take again, all at once.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Certificates implements PlayerLifecycle {
    /** The books of every kind, by item id. */
    // @formatter:off
    public static final List<Integer> BOOKS = List.of(
            10280, 10281, 10282, 10283, 10284, 10285, 10286, 10287, 10288, 10289, 10290, 10291, 10292, 10293, 10294,
            10612);
    // @formatter:on

    private final CertificateTable table;

    /** @return those taken and not cancelled, the lowest level first; a snapshot */
    public static SortedMap<Certificate, CertificateProof> of(Player player) {
        return TakenCertificates.KEY.require(player).proofs();
    }

    public static void take(Player player, Certificate certificate, Item book) {
        put(player, certificate, new CertificateProof.Book(book.getPersistentId()));
    }

    public static void giveFor(Player player, Certificate certificate, int skillId) {
        put(player, certificate, new CertificateProof.Taught(skillId));
    }

    /**
     * Takes back what the certificates have given, skills and books. The player reads nothing of the books that go; the
     * price is up to the caller.
     *
     * @param npc the one it is cancelled at, for the item log
     */
    public static void cancel(Player player, Npc npc) {
        for (CertificateProof proof : of(player).values()) {
            switch (proof) {
                case CertificateProof.Taught(int skillId) -> LearnedSkills.forget(player, skillId);
                case CertificateProof.Book book -> takeBack(player, book, npc);
            }
        }
        cancelAll(player);
        takeUnrecordedBooks(player, npc);
        SkillList.showSoon(player);
    }

    private static void takeBack(Player player, CertificateProof.Book book, Npc npc) {
        final Item carried = find(player.getInventory(), book);
        if (carried != null) {
            ItemTransfers.take(ItemProcessType.DESTROY, player, carried, 1, npc);
            return;
        }
        final Item stored = find(player.getWarehouse(), book);
        if (stored != null) {
            log.warn("Somehow {} put a certification book into warehouse!", player.getName());
            ItemTransfers.take(ItemProcessType.DESTROY, player.getWarehouse(), stored, 1, player, npc);
        } else {
            log.warn("Somehow {} deleted a certification book!", player.getName());
        }
    }

    private static void takeUnrecordedBooks(Player player, Npc npc) {
        for (int bookId : BOOKS) {
            final Item book = player.getInventory().getItemByItemId(bookId);
            if (book != null) {
                log.warn("{} had 'extra' certification skill books while cancelling sub-class certifications!", player);
                ItemTransfers.take(ItemProcessType.DESTROY, player, book, book.getCount(), npc);
            }
        }
    }

    /** Only the record: the caller takes the books and the skills. */
    public static void cancelAll(Player player) {
        TakenCertificates.KEY.attach(player, TakenCertificates.NONE);
    }

    public static @Nullable Item find(ItemContainer items, CertificateProof.Book book) {
        return items.getItemByObjectId(
                IdManager.getInstance().findHandle(book.itemId()).orElse(0));
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        final SortedMap<Certificate, CertificateProof> proofs = new TreeMap<>();
        saved.of(table).forEach(row -> proofs.put(row.certificate(), row.proof()));
        TakenCertificates.KEY.attach(player, new TakenCertificates(proofs));
    }

    private static void put(Player player, Certificate certificate, CertificateProof proof) {
        TakenCertificates.KEY.attach(
                player, TakenCertificates.KEY.require(player).with(certificate, proof));
    }
}
