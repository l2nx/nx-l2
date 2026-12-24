/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

/**
 * What a clan with a licence has for its airship.
 *
 * @param stones in the bag of its leader
 * @param paid whether the airship that is out is paid for, or the next one after the server went down with it
 */
public record HeldAirship(long stones, boolean paid) {}
