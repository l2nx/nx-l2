/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Instances, the runs of a dungeon that a group has for itself.
 *
 * @param keptAfterLogout whether who leaves the game inside, or loses the connection, comes back into the same run
 * @param summoningIn whether players can be summoned into a run whose data allow it
 * @param deadStayFor so long who dies in one may wait for help before it is sent out, unless its data say another time; 0 for
 *     ever
 * @param closesAfter so long a run stays open once it is finished, unless its script says another time
 */
@Validated
@ConfigurationProperties("l2nx.reflection")
public record ReflectionSettings(
        @DefaultValue("true") boolean keptAfterLogout,
        @DefaultValue("false") boolean summoningIn,
        @DefaultValue("1m") @NotNull @DurationMin Duration deadStayFor,
        @DefaultValue("5m") @NotNull @DurationMin Duration closesAfter) {}
