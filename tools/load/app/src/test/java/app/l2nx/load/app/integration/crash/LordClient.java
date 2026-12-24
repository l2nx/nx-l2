/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldCastle;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The lord of a castle, who moves adena into its treasury and out of it, pays for its gates and functions, and takes and exchanges
 * the Blood Alliances of its clan.
 */
final class LordClient extends DialogClient<HeldCastle> {
    static final String NAME = "crashlord";
    static final int CHAMBERLAIN = 35_142;
    static final int KEEPER = 35_141;

    private static final String CHAMBERLAIN_LINK = "Script CastleChamberlain ";
    private static final String KEEPER_LINK = "Script CastleWarehouse ";
    /** Of all it has in the bag. */
    private static final int LARGEST_SHARE = 10;

    private static final int ONE_IN = 4;

    private final SplittableRandom random;
    /**
     * Each kind of gate and each function changes once in the life of a server: two changes in one save would leave the price
     * of the first one unexplained.
     */
    private final List<Purchase> purchases = new ArrayList<>();

    private boolean playing;
    private Deed deed;

    /**
     * @param npc who does it
     * @param last the link of the last page that has the server do it, as the page offers it
     * @param typed the same with what the lord types
     */
    private record Deed(int npc, List<String> links, String last, String typed, HeldCastle after) {}

    private record Purchase(boolean ofGates, int kind) {}

    LordClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME);
        this.random = random;
    }

    void play() {
        LordLaws.GATES.keySet().forEach(gate -> purchases.add(new Purchase(true, gate)));
        LordLaws.FUNCTION_FEES.keySet().forEach(function -> purchases.add(new Purchase(false, function)));
        playing = true;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        if (!playing) {
            return;
        }
        if (!purchases.isEmpty() && random.nextInt(ONE_IN) == 0) {
            final Purchase next = purchases.remove(random.nextInt(purchases.size()));
            deed = next.ofGates() ? strongerGates(next.kind()) : function(next.kind());
        } else if (has().earned() + has().alliances() > 0 && random.nextInt(ONE_IN) == 0) {
            deed = has().earned() > 0 ? receipt() : exchange();
        } else if (has().treasury() > LordScenes.PRICE_OF_A_PERIOD && random.nextBoolean()) {
            // With less than that the manor has no next period, and nobody can buy seeds.
            deed = withdrawal(1 + random.nextLong(has().treasury() - LordScenes.PRICE_OF_A_PERIOD));
        } else {
            deed = deposit(1 + random.nextLong(has().adena() / LARGEST_SHARE));
        }
        if (deed != null) {
            talk(deed.npc(), deed.links());
        }
    }

    /** All of them at once. */
    private Deed receipt() {
        return ofTheKeeper(
                "Receive",
                has().toBuilder()
                        .earned(0)
                        .alliances(has().alliances() + has().earned())
                        .build());
    }

    private Deed exchange() {
        return ofTheKeeper(
                "Exchange",
                has().toBuilder()
                        .alliances(has().alliances() - 1)
                        .oaths(has().oaths() + LordLaws.OATHS)
                        .build());
    }

    private static Deed ofTheKeeper(String event, HeldCastle after) {
        return new Deed(
                KEEPER, List.of(KEEPER_LINK + "warehouse-04.html"), KEEPER_LINK + event, KEEPER_LINK + event, after);
    }

    private Deed deposit(long adena) {
        return new Deed(
                CHAMBERLAIN,
                links("manage_vault"),
                CHAMBERLAIN_LINK + "deposit $data1",
                CHAMBERLAIN_LINK + "deposit " + adena,
                has().toBuilder()
                        .adena(has().adena() - adena)
                        .treasury(has().treasury() + adena)
                        .build());
    }

    private Deed withdrawal(long adena) {
        return new Deed(
                CHAMBERLAIN,
                links("manage_vault"),
                CHAMBERLAIN_LINK + "withdraw $data1",
                CHAMBERLAIN_LINK + "withdraw " + adena,
                has().toBuilder()
                        .adena(has().adena() + adena)
                        .treasury(has().treasury() - adena)
                        .build());
    }

    /** @return {@code null} when they cannot be stronger */
    private Deed strongerGates(int gate) {
        final int before = has().gates().getOrDefault(gate, 0);
        final List<Integer> levels = LordLaws.GATE_PRICES.get(gate).keySet().stream()
                .filter(level -> level > before)
                .sorted()
                .toList();
        if (levels.isEmpty()) {
            return null;
        }
        final int level = levels.get(random.nextInt(levels.size()));
        final String doors =
                LordLaws.GATES.get(gate).stream().sorted().map(String::valueOf).collect(Collectors.joining(" "));
        final String confirmation = CHAMBERLAIN_LINK + "upgrade_doors_confirm " + gate + " " + level + " " + doors;
        final Map<Integer, Integer> gates = new HashMap<>(has().gates());
        gates.put(gate, level);
        return new Deed(
                CHAMBERLAIN,
                links(
                        "manage_functions",
                        "siege_functions",
                        "manage_doors",
                        "manage_doors " + gate + " " + doors,
                        "upgrade_doors " + gate + " " + level + " " + doors),
                confirmation,
                confirmation,
                has().toBuilder()
                        .adena(has().adena() - LordLaws.GATE_PRICES.get(gate).get(level))
                        .gates(gates)
                        .build());
    }

    private Deed function(int function) {
        final Map<Integer, Long> fees = LordLaws.FUNCTION_FEES.get(function);
        final Integer before = has().functions().get(function);
        final List<Integer> levels = fees.keySet().stream()
                .filter(level -> !level.equals(before))
                .sorted()
                .toList();
        final int level = levels.get(random.nextInt(levels.size()));
        final String choice = CHAMBERLAIN_LINK + "set_func " + function + " " + level;
        final Map<Integer, Integer> functions = new HashMap<>(has().functions());
        functions.put(function, level);
        return new Deed(
                CHAMBERLAIN,
                links(
                        "manage_functions",
                        "additional_functions",
                        "recovery",
                        LordLaws.FUNCTION_LINKS.get(function) + " " + level),
                choice,
                choice,
                has().toBuilder()
                        .adena(has().adena() - fees.get(level))
                        .functions(functions)
                        .build());
    }

    private static List<String> links(String... events) {
        return Stream.of(events).map(CHAMBERLAIN_LINK::concat).toList();
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(deed.last())) {
            ask(deed.typed(), deed.after());
        }
    }

    /** No message tells of the deed as such, but each changes something in the bag. */
    @Override
    protected void waitsForAnAnswer() {
        if (adena() == deed.after().adena()
                && count(ClanLaws.BLOOD_ALLIANCE) == deed.after().alliances()
                && count(ClanLaws.BLOOD_OATH) == deed.after().oaths()) {
            agreed();
        }
    }

    @Override
    protected String deed() {
        return String.valueOf(deed);
    }
}
