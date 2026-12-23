"""Adds the measuring of worn items and of the load of a character to the class FightSpeed. From the root of a checkout."""
p='chronicles/high-five/boot/src/test/java/app/l2nx/highfive/boot/integration/HighFiveApplicationTest.java'; s=open(p,encoding='utf-8').read()
a='        private String speedOf(Function<RecordedFight, FightSpeeds.Measured> scene) {'; assert s.count(a)==1
s=s.replace(a,'''        @Test
        void measureWorn() {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final Player[] of = new Player[1];
                final app.l2nx.highfive.entity.item.instance.Item[] weapon = new app.l2nx.highfive.entity.item.instance.Item[2];
                fight.act(() -> {
                    of[0] = fight.player("hero", PlayerClass.PHOENIX_KNIGHT, 1);
                    of[0].getStat().setLevel((byte) 85);
                    of[0].giveAvailableSkills(true, true, true);
                    for (int id : new int[] {365, 388, 512, 5_765, 5_777, 6_659, 14_664, 14_592, 10_140, 9_592}) {
                        fight.equip(of[0], id);
                    }
                    fight.give(of[0], 17, 1_000_000);
                    weapon[0] = fight.give(of[0], 13, 1);
                    weapon[1] = fight.give(of[0], 52, 1);
                    System.out.println("WORN skills " + of[0].getAllSkills().size());
                });
                final com.sun.management.ThreadMXBean threads =
                        (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
                for (String what : List.of("swap", "load", "swap-rich")) {
                    if (what.equals("swap-rich")) {
                        fight.act(() -> {
                            for (app.l2nx.highfive.entity.item.instance.Item worn : of[0].getInventory().getPaperdollItems()) {
                                if ((worn == weapon[0]) || (worn == weapon[1]) || (worn.getId() == 17)) {
                                    continue;
                                }
                                of[0].useEquippableItem(worn, false);
                                worn.setAugmentation(new app.l2nx.highfive.mechanics.options.Augmentation((1 << 16) + 14_575));
                                worn.setElementAttr((byte) 0, 60);
                                worn.setElementAttr((byte) 2, 60);
                                worn.setElementAttr((byte) 4, 60);
                                of[0].useEquippableItem(worn, false);
                            }
                            System.out.println("WORN rich " + of[0].getInventory().getPaperdollItems().size());
                        });
                    }
                    final List<Double> nanos = new ArrayList<>();
                    final long[] bytes = new long[1];
                    final int steps = what.equals("load") ? 60 : 400;
                    for (int round = 0; round < 260; round++) {
                        final int now = round;
                        fight.act(() -> {
                            final List<Supplier<Player>> saved = new ArrayList<>();
                            for (int i = 0; (i < steps) && what.equals("load"); i++) {
                                saved.add(StatScenario.saved(of[0]));
                            }
                            final List<Player> loaded = new ArrayList<>(steps);
                            final long before = threads.getCurrentThreadAllocatedBytes();
                            final long at = threads.getCurrentThreadCpuTime();
                            for (int i = 0; i < steps; i++) {
                                if (!what.equals("load")) {
                                    of[0].useEquippableItem(weapon[i % 2], false);
                                } else {
                                    loaded.add(saved.get(i).get());
                                }
                            }
                            final long took = threads.getCurrentThreadCpuTime() - at;
                            if (now >= 100) {
                                nanos.add((double) took / steps);
                                bytes[0] = (threads.getCurrentThreadAllocatedBytes() - before) / steps;
                            }
                            loaded.forEach(player -> player.getInventory().discard());
                        });
                        fight.play(Duration.ofSeconds(1));
                    }
                    java.util.Collections.sort(nanos);
                    System.out.println("WORN %s %.2f us %d B quartile %.2f".formatted(what, nanos.get(nanos.size() / 2) / 1e3, bytes[0], nanos.get(nanos.size() / 4) / 1e3));
                }
            }));
        }

'''+a); open(p,'w',encoding='utf-8',newline='\n').write(s)
