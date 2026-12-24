/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

/** The certificates a player has taken and not cancelled, the lowest level first. */
public record TakenCertificates(SortedMap<Certificate, CertificateProof> proofs) {
    public static final ComponentKey<TakenCertificates> KEY = ComponentKey.of(TakenCertificates.class);
    public static final TakenCertificates NONE = new TakenCertificates(new TreeMap<>());

    public TakenCertificates {
        proofs = Collections.unmodifiableSortedMap(new TreeMap<>(proofs));
    }

    public TakenCertificates with(Certificate certificate, CertificateProof proof) {
        final SortedMap<Certificate, CertificateProof> changed = new TreeMap<>(proofs);
        changed.put(certificate, proof);
        return new TakenCertificates(changed);
    }
}
