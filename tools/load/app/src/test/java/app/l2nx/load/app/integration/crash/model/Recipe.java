/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/**
 * What one craft in a workshop or one exchange with an NPC changes, always the same.
 *
 * @param counter a material nothing else uses up or hands on: what is missing of it tells the number of crafts
 * @param changes pieces the customer gets, below zero for materials, by template
 * @param price a crafter gets for one craft
 */
@Builder(toBuilder = true)
public record Recipe(int id, int counter, Map<Integer, Long> changes, long price) {}
