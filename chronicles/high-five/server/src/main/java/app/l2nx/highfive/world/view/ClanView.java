/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** The clan of a character; every id is {@code null} without one. */
public interface ClanView {
    Integer clanId();

    Integer crestId();

    Integer largeCrestId();

    Integer allianceId();

    Integer allianceCrestId();

    boolean leader();

    int reputation();

    /** Shown above the CP bar; a noblesse or a hero has one without a clan. */
    int pledgeClass();

    int pledgeType();
}
