/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.prices;

import app.l2nx.highfive.scripts.prices.Deal.Thing;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/**
 * Looks for a way that begins and ends with adena and leaves more of it. Of each thing it keeps the least adena that buys
 * one and the most adena one brings, and goes over the deals until neither changes. A thing that brings more than it
 * costs is a profit.
 */
final class ProfitSearch {
    /** Only a circle that makes more of a thing each time comes to it. */
    private static final int MOST_ROUNDS = 200;

    private static final double ENDLESS = 1e15;
    private static final double ROUNDING = 1e-6;

    private final List<Deal> deals;
    private final Function<Deal, Map<Thing, Double>> goodsOf;
    private final IntFunction<String> names;
    private final Map<Thing, Double> costs = new HashMap<>(Map.of(Deal.ADENA, 1.0));
    private final Map<Thing, Double> yields = new HashMap<>(Map.of(Deal.ADENA, 1.0));
    private final Map<Thing, Deal> bought = new HashMap<>();
    private final Map<Thing, Deal> spent = new HashMap<>();

    private ProfitSearch(List<Deal> deals, Function<Deal, Map<Thing, Double>> goodsOf, IntFunction<String> names) {
        this.deals = deals;
        this.goodsOf = goodsOf;
        this.names = names;
    }

    /** @return each profit in words, from the adena paid to the adena got; one that needs another profit is left out */
    static List<String> certain(List<Deal> deals, IntFunction<String> names) {
        return new ProfitSearch(deals, Deal::certain, names).run();
    }

    /** By the mean of the chances: who plays long enough gets it. */
    static List<String> onAverage(List<Deal> deals, IntFunction<String> names) {
        return new ProfitSearch(deals, Deal::mean, names).run();
    }

    private List<String> run() {
        settle();
        final Set<List<Deal>> sources = new LinkedHashSet<>();
        for (Thing thing : bought.keySet()) {
            if (isProfit(thing)) {
                sources.add(sourceOf(thing));
            }
        }
        final List<List<Deal>> alone = sources.stream()
                .filter(source -> (source.size() > 1) || !needsAnotherProfit(source.getFirst()))
                .toList();
        // Things that pay only together need each other.
        return (alone.isEmpty() ? sources : alone)
                .stream().map(this::describe).distinct().toList();
    }

    /** What is dear by itself pays once a thing it is used with is too cheap. */
    private boolean needsAnotherProfit(Deal source) {
        final Set<Deal> sale = new LinkedHashSet<>(Set.of(source));
        tellSale(goodsOf.apply(source).keySet(), sale);
        final Set<Thing> reached = sale.stream()
                .flatMap(deal -> goodsOf.apply(deal).keySet().stream())
                .collect(Collectors.toSet());
        return sale.stream()
                .flatMap(deal -> deal.price().keySet().stream())
                .anyMatch(thing -> !reached.contains(thing) && isProfit(thing));
    }

    private void settle() {
        final Map<Thing, List<Integer>> dealsOf = new HashMap<>();
        final Deque<Integer> open = new ArrayDeque<>();
        final boolean[] waits = new boolean[deals.size()];
        final int[] rounds = new int[deals.size()];
        for (int i = 0; i < deals.size(); i++) {
            final Set<Thing> things = new HashSet<>(deals.get(i).price().keySet());
            things.addAll(goodsOf.apply(deals.get(i)).keySet());
            for (Thing thing : things) {
                dealsOf.computeIfAbsent(thing, _ -> new ArrayList<>()).add(i);
            }
            open.add(i);
        }
        Arrays.fill(waits, true);

        while (!open.isEmpty()) {
            final int next = open.remove();
            waits[next] = false;
            if (rounds[next]++ == MOST_ROUNDS) {
                rounds[next]--;
                continue;
            }
            for (Thing moved : follow(deals.get(next))) {
                for (int touched : dealsOf.get(moved)) {
                    if (!waits[touched]) {
                        waits[touched] = true;
                        open.add(touched);
                    }
                }
            }
        }
    }

    /** @return the things that became cheaper or bring more */
    private Set<Thing> follow(Deal deal) {
        final Map<Thing, Double> goods = goodsOf.apply(deal);
        final Set<Thing> moved = new HashSet<>();
        final double paid = costOf(deal);
        final double got = yieldOf(goods);
        if (paid < Double.POSITIVE_INFINITY) {
            goods.forEach((thing, count) -> {
                // The rest of the goods pays its part of the price.
                final double cost = Math.max(0, (paid - (got - yields.getOrDefault(thing, 0.0) * count)) / count);
                if (!thing.equals(Deal.ADENA) && (cost < costOf(thing) * (1 - ROUNDING))) {
                    costs.put(thing, cost);
                    bought.put(thing, deal);
                    moved.add(thing);
                }
            });
        }
        deal.price().forEach((thing, count) -> {
            final double others = deal.price().entrySet().stream()
                    .filter(other -> !other.getKey().equals(thing))
                    .mapToDouble(other -> costOf(other.getKey()) * other.getValue())
                    .sum();
            final double yield = Math.min(ENDLESS, (got - others) / count);
            if (!thing.equals(Deal.ADENA) && (yield > yields.getOrDefault(thing, 0.0) * (1 + ROUNDING) + ROUNDING)) {
                yields.put(thing, yield);
                spent.put(thing, deal);
                moved.add(thing);
            }
        });
        return moved;
    }

    private double costOf(Thing thing) {
        return costs.getOrDefault(thing, Double.POSITIVE_INFINITY);
    }

    private double costOf(Deal deal) {
        return deal.price().entrySet().stream()
                .mapToDouble(entry -> costOf(entry.getKey()) * entry.getValue())
                .sum();
    }

    private double yieldOf(Map<Thing, Double> goods) {
        return goods.entrySet().stream()
                .mapToDouble(entry -> yields.getOrDefault(entry.getKey(), 0.0) * entry.getValue())
                .sum();
    }

    private boolean isProfit(Thing thing) {
        return bought.containsKey(thing)
                && (yields.getOrDefault(thing, 0.0) > costOf(thing) * (1 + ROUNDING) + ROUNDING);
    }

    /** @return the deals from the first that pays, or those of a circle, whose things pay for one another */
    private List<Deal> sourceOf(Thing profit) {
        final List<Deal> way = new ArrayList<>();
        Thing thing = profit;
        while (thing != null) {
            final Deal deal = bought.get(thing);
            final int before = way.indexOf(deal);
            if (before >= 0) {
                return way.subList(before, way.size()).reversed();
            }
            way.add(deal);
            thing = deal.price().keySet().stream()
                    .filter(this::isProfit)
                    .findFirst()
                    .orElse(null);
        }
        return List.of(way.getLast());
    }

    private String describe(List<Deal> source) {
        final List<String> steps = new ArrayList<>();
        if (source.size() > 1) {
            steps.add("each round of this circle leaves more:");
            source.stream().map(this::step).sorted().forEach(steps::add);
            return String.join("\n    ", steps);
        }
        final Deal deal = source.getFirst();
        final Map<Thing, Double> goods = goodsOf.apply(deal);
        final double paid = costOf(deal);
        final double got = yieldOf(goods);
        steps.add("%s adena become %s, %s more:".formatted(number(paid), number(got), number(got - paid)));
        final Set<Deal> told = new LinkedHashSet<>();
        tellPurchase(deal.price().keySet(), told);
        told.add(deal);
        tellSale(goods.keySet(), told);
        told.stream().map(this::step).forEach(steps::add);
        return String.join("\n    ", steps);
    }

    private void tellPurchase(Collection<Thing> things, Set<Deal> told) {
        for (Thing thing : things) {
            final Deal deal = bought.get(thing);
            if ((deal != null) && !told.contains(deal)) {
                tellPurchase(deal.price().keySet(), told);
                told.add(deal);
            }
        }
    }

    private void tellSale(Collection<Thing> things, Set<Deal> told) {
        for (Thing thing : things) {
            final Deal deal = spent.get(thing);
            if ((deal != null) && told.add(deal)) {
                tellSale(goodsOf.apply(deal).keySet(), told);
            }
        }
    }

    private String step(Deal deal) {
        return deal.where() + ": " + list(deal.price()) + " for " + list(goodsOf.apply(deal));
    }

    private String list(Map<Thing, Double> things) {
        return things.entrySet().stream()
                .map(entry -> number(entry.getValue()) + " " + name(entry.getKey()))
                .sorted()
                .collect(Collectors.joining(", "));
    }

    private String name(Thing thing) {
        if (thing.equals(Deal.ADENA)) {
            return "adena";
        }
        return names.apply(thing.itemId()) + (thing.enchant() == 0 ? "" : " +" + thing.enchant());
    }

    private static String number(double value) {
        return value == Math.rint(value)
                ? String.format(Locale.ROOT, "%,.0f", value)
                : String.format(Locale.ROOT, "%,.2f", value);
    }
}
