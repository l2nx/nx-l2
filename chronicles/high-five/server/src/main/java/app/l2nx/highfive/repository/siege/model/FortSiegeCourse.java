/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** A siege under way. */
@Table("fort_sieges")
@Builder(toBuilder = true)
public record FortSiegeCourse(@Id int fortId, Instant beganAt) {}
