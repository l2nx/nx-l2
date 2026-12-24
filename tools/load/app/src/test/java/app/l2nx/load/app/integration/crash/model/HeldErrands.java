/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/**
 * What a dwarf on its errands has in the bag.
 *
 * @param proofs what the transfer to the next class is given for
 * @param coupons for shadow weapons
 */
@Builder(toBuilder = true)
public record HeldErrands(long adena, long proofs, long coupons, long weapons) {}
