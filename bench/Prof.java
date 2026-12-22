import java.nio.file.*; import java.util.*; import java.util.regex.*; import jdk.jfr.consumer.*;
public class Prof {
    static final Pattern MARK = Pattern.compile("\\.skill\\.(Casts|Cast|CastTargets|CastPrice)$|\\.MagicUseTask$");
    static final Set<String> OLD = Set.of("beginCast", "doCast", "onMagicLaunchedTimer", "onMagicHitTimer", "onMagicFinalizer", "completeMagicFinalizer");
    record Out(Map<String, Double> classes, Map<String, Double> places, double[] sums) {}
    static Out read(String file) throws Exception {
        Out out = new Out(new HashMap<>(), new HashMap<>(), new double[3]);
        try (RecordingFile in = new RecordingFile(Path.of(file))) {
            while (in.hasMoreEvents()) {
                RecordedEvent e = in.readEvent();
                if (!e.getEventType().getName().equals("jdk.ObjectAllocationSample") || e.getStackTrace() == null) continue;
                double w = e.getLong("weight"); out.sums[0]++; out.sums[1] += w;
                String own = null; boolean blow = false;
                for (RecordedFrame f : e.getStackTrace().getFrames()) {
                    String t = f.getMethod().getType().getName(), m = f.getMethod().getName();
                    if (own == null && t.contains("l2nx")) own = t.replaceAll(".*\\.", "") + "." + m + ":" + f.getLineNumber();
                    if (MARK.matcher(t).find() || t.endsWith("actor.Creature") && OLD.contains(m)) { blow = true; }
                }
                if (!blow) continue;
                out.sums[2] += w; String c = e.getClass("objectClass").getName();
                out.classes.merge(c, w, Double::sum); out.places.merge(c + "  " + own, w, Double::sum);
            }
        }
        return out;
    }
    public static void main(String[] a) throws Exception {
        Out b = read(a[0]), n = read(a[1]);
        System.out.printf("RESULT samples %.0f -> %.0f, all MB %.0f -> %.0f, in a cast MB %.1f -> %.1f%n", b.sums[0], n.sums[0], b.sums[1]/1e6, n.sums[1]/1e6, b.sums[2]/1e6, n.sums[2]/1e6);
        Set<String> all = new HashSet<>(b.classes.keySet()); all.addAll(n.classes.keySet());
        System.out.println("RESULT == by class, the largest differences, MB");
        all.stream().sorted(Comparator.comparingDouble(k -> -Math.abs(n.classes.getOrDefault(k, 0.) - b.classes.getOrDefault(k, 0.)))).limit(30)
            .forEach(k -> System.out.printf("RESULT %8.1f -> %8.1f  %s%n", b.classes.getOrDefault(k, 0.)/1e6, n.classes.getOrDefault(k, 0.)/1e6, k));
        for (var o : List.of(Map.entry("before", b), Map.entry("after", n))) {
            System.out.println("RESULT == by place, " + o.getKey());
            o.getValue().places.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()).limit(55)
                .forEach(x -> System.out.printf("RESULT %8.1f  %s%n", x.getValue()/1e6, x.getKey()));
        }
    }
}
