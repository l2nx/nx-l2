/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.hellbound;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.script.ServerValue;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * How far the players of the server have opened the island: its level, and the trust of the natives that leads to the next one. Trust
 * that reaches the most of its level raises the level at once.
 */
@Slf4j
@Component
public class Hellbound {
    public static final int HIGHEST_LEVEL = 11;

    private static final ServerValue LEVEL = ServerValue.named("HellboundEngine", "level");
    private static final ServerValue TRUST = ServerValue.named("HellboundEngine", "trust");
    // By level. The highest one has no end.
    private static final int[] MOST_TRUST = {
        0, 300_000, 600_000, 1_000_000, 1_010_000, 1_400_000, 1_490_000, 2_000_000, 2_000_001, 2_500_000, 4_000_000, 0
    };
    // Only the death of Derek ends it.
    private static final int LEVEL_OF_DEREK = 4;

    public int level() {
        return (int) LEVEL.get();
    }

    public boolean isLocked() {
        return level() == 0;
    }

    public long trust() {
        return TRUST.get();
    }

    /** What the trust does not fall below at this level. */
    public int leastTrust() {
        return isLocked() ? 0 : MOST_TRUST[level() - 1];
    }

    /** @return 0 for no end */
    public int mostTrust() {
        return MOST_TRUST[level()];
    }

    public void setLevel(int level) {
        if ((level < 0) || (level > HIGHEST_LEVEL)) {
            throw new IllegalArgumentException("Hellbound has no level " + level);
        }
        final int before = level();
        if (level == before) {
            return;
        }

        LEVEL.set(level);
        // Whoever comes down from a higher level begins this one anew.
        TRUST.set(trust() < mostTrust() ? Math.max(trust(), leastTrust()) : leastTrust());
        log.info("Hellbound goes from level {} to {}", before, level);
        DomainEvents.publish(new HellboundLevelChanged(before, level));
    }

    /** By the rates of the server. A locked island trusts nobody. @param points negative for a loss */
    public void addTrust(long points) {
        final RatesSettings.Hellbound hellbound = GameSettings.RATES.get().hellbound();
        final double rate = points > 0 ? hellbound.trustGained() : hellbound.trustLost();
        addTrustUnrated((long) (points * rate));
    }

    /** As {@link #addTrust}, the same on every server. */
    public void addTrustUnrated(long points) {
        if (isLocked()) {
            return;
        }

        final long trust = Math.max(trust() + points, leastTrust());
        final int most = mostTrust();
        if ((most == 0) || (trust < most)) {
            TRUST.set(trust);
        } else if (level() == LEVEL_OF_DEREK) {
            TRUST.set(most);
        } else {
            setLevel(level() + 1);
        }
    }
}
