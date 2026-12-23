/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.UUID;
import lombok.Builder;

/**
 * What a stop leaves behind without knowing it is stored.
 *
 * @param type of the aggregate that holds the rows
 * @param rows each table with the keys of its rows
 * @param failure of the last try, {@code null} when there was none
 */
@Builder(toBuilder = true)
public record Unsaved(String type, UUID id, String rows, Throwable failure) {}
