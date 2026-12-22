/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.Location;
import java.util.List;
import lombok.Builder;
import lombok.Singular;

/**
 * What an instance is made from, read from its file once, at the start of the server.
 *
 * @param ejectMillis how long the dead stay, {@code null} for the time of the config
 * @param activityMinutes {@code null} for an instance that lasts until it is closed
 * @param emptyMillis how long it stays without players, below 0 for ever
 * @param timerText shown with the timer, {@code null} for none
 * @param exit {@code null} for none
 */
@Builder(toBuilder = true)
record InstanceTemplate(
        int id,
        Integer ejectMillis,
        Integer activityMinutes,
        boolean summonAllowed,
        long emptyMillis,
        boolean timerShown,
        boolean timerIncreases,
        String timerText,
        boolean pvP,
        @Singular List<Integer> doorIds,
        @Singular List<InstanceNpc> npcs,
        Location exit,
        @Singular List<Location> entries,
        InstanceReenterType reenterType,
        @Singular List<InstanceReenterTimeHolder> reenterTimes,
        InstanceRemoveBuffType removeBuffType,
        @Singular List<Integer> buffExceptions) {
    /** Of an instance made without one, and what a template leaves out. */
    static final InstanceTemplate NONE = builder()
            .id(-1)
            .summonAllowed(true)
            .emptyMillis(-1)
            .timerIncreases(true)
            .reenterType(InstanceReenterType.NONE)
            .removeBuffType(InstanceRemoveBuffType.NONE)
            .build();

    /**
     * @param group npcs of one name appear together, those of {@code general} with the instance
     * @param killDelayMillis below 0 for the delay of the npc
     */
    @Builder(toBuilder = true)
    record InstanceNpc(
            String group,
            int npcId,
            int x,
            int y,
            int z,
            int heading,
            int respawn,
            int respawnRandom,
            int killDelayMillis,
            boolean randomWalk) {}
}
