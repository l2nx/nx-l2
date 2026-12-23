/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * What is so around the player, apart from what the player is and has.
 *
 * @param clanLevel {@code null} for a clan of the usual level, which only a leader and the holder of a residence have
 * @param residence what the clan of the player holds, the nearest one of the NPC; {@code null} for none
 * @param seedStage the stage of the Seed of Infinity, {@code null} for the one of the world
 */
@Builder(toBuilder = true)
record Circumstances(Integer clanLevel, Residence residence, Integer seedStage) {
    static final Circumstances USUAL = builder().build();

    private static final String SEED_STAGE = "SoI_stage";
    private static final int INDEPENDENT = 1;
    private static final int CONTRACTED = 2;

    enum Residence {
        FORT,
        CASTLE
    }

    /** Puts the world back as it was. */
    @FunctionalInterface
    interface Undo extends AutoCloseable {
        @Override
        void close();
    }

    boolean needClan() {
        return (clanLevel != null) || (residence != null);
    }

    /** @param players each with a clan when the circumstances need one */
    Undo bringAbout(Npc npc, List<Player> players) {
        if (equals(USUAL)) {
            return () -> {};
        }

        // A dungeon also notes there when it may be entered again.
        final Map<String, Object> variables = new HashMap<>(globalVariables());
        if (seedStage != null) {
            GlobalVariablesManager.getInstance().set(SEED_STAGE, seedStage.intValue());
        }
        final Fort fort = residence == null ? null : giveResidence(npc, players);
        final int state = fort == null ? 0 : fort.getFortState();
        final int castleId = fort == null ? 0 : fort.getContractedCastleId();
        if (residence == Residence.FORT) {
            fort.setFortState(INDEPENDENT, 0);
        } else if (residence == Residence.CASTLE) {
            fort.setFortState(CONTRACTED, npc.getCastle().getResidenceId());
        }
        return () -> {
            if (fort != null) {
                fort.setFortState(state, castleId);
            }
            restore(variables);
        };
    }

    /** @return the fort that decides whether the residence may be used: itself, or one that serves the castle */
    private Fort giveResidence(Npc npc, List<Player> players) {
        if (residence == Residence.FORT) {
            players.forEach(player -> player.getClan().setFortId(npc.getFort().getResidenceId()));
            return npc.getFort();
        }
        players.forEach(player -> player.getClan().setCastleId(npc.getCastle().getResidenceId()));
        return FortManager.getInstance().getForts().getFirst();
    }

    private static void restore(Map<String, Object> variables) {
        final GlobalVariablesManager manager = GlobalVariablesManager.getInstance();
        final Set<String> added = new HashSet<>(globalVariables().keySet());
        added.removeAll(variables.keySet());
        added.forEach(manager::remove);
        variables.forEach(manager::set);
    }

    private static Map<String, Object> globalVariables() {
        return ReflectionTestUtils.invokeMethod(GlobalVariablesManager.getInstance(), "allValues");
    }

    @Override
    public String toString() {
        final List<String> parts = new ArrayList<>();
        if (clanLevel != null) {
            parts.add("clan level " + clanLevel);
        }
        if (residence != null) {
            parts.add("clan holds the " + residence);
        }
        if (seedStage != null) {
            parts.add("seed at stage " + seedStage);
        }
        return String.join(", ", parts);
    }
}
