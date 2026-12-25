/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.world.model;

import app.l2nx.highfive.mechanics.announce.AnnouncementType;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The schedule applies to the {@code AUTO_*} types only and is {@code null} for the others.
 *
 * @param repeatCount broadcasts left, {@code null} for forever
 */
@Table("announcements")
@Builder(toBuilder = true)
public record AnnouncementRow(
        @Id int id,
        AnnouncementType announcementType,
        Long initialDelayMs,
        Long intervalMs,
        Integer repeatCount,
        String author,
        String content) {}
