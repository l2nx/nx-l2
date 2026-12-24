/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.skill.model.TakenCertificates;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CertificateTable implements PlayerTable<CharacterCertificate.Key, CharacterCertificate> {
    private final CharacterCertificateRepository certificates;

    @Override
    public String name() {
        return "character_certificates";
    }

    @Override
    public List<CharacterCertificate> read(Collection<UUID> characterIds) {
        return certificates.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterCertificate row) {
        return row.id().characterId();
    }

    @Override
    public CharacterCertificate.Key key(CharacterCertificate row) {
        return row.id();
    }

    @Override
    public List<CharacterCertificate> rows(Player player) {
        return TakenCertificates.KEY.require(player).proofs().entrySet().stream()
                .map(taken -> CharacterCertificate.of(player.getCharacterId(), taken.getKey(), taken.getValue()))
                .toList();
    }

    @Override
    public Object state(Player player) {
        return TakenCertificates.KEY.require(player);
    }
}
