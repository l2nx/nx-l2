/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/**
 * What a character has for the subclasses it had certified.
 *
 * @param proofs by the name of the certificate: the template of the book it is, or the skill the book was given for
 */
@Builder(toBuilder = true)
public record HeldCertificates(long adena, Map<String, Integer> proofs) {}
