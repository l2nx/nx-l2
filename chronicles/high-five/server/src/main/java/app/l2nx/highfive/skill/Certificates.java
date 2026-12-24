/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.skill.model.TakenCertificates;
import app.l2nx.highfive.skill.repository.CertificateTable;
import java.util.SortedMap;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * A certified subclass gives a book once for each {@link Certificate}, and the main class learns one skill for each book.
 * Only the paid cancellation makes them free to take again, all at once.
 */
@Component
@RequiredArgsConstructor
public class Certificates implements PlayerLifecycle {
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

    /** The caller takes the books and the skills. */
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
