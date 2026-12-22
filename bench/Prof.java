import java.nio.file.*; import java.util.*; import java.util.regex.*; import jdk.jfr.consumer.*;
public class Prof {
    static final Pattern MARK = Pattern.compile("\\.skill\\.(Casts|Cast|CastTargets|CastPrice)$|\\.MagicUseTask$");
    static final Set<String> OLD = Set.of("beginCast", "doCast", "onMagicLaunchedTimer", "onMagicHitTimer", "onMagicFinalizer", "completeMagicFinalizer");
    static String name(RecordedFrame f) { return f.getMethod().getType().getName().replaceAll(".*\\.", "").replaceAll("\\$\\$Lambda.*", "Lambda") + "." + f.getMethod().getName(); }
    record Out(Map<String, Integer> self, Map<String, Integer> under, int[] sums) {}
    static Out read(String v) throws Exception {
        Out out = new Out(new HashMap<>(), new HashMap<>(), new int[2]);
        for (int n = 1; n <= 4; n++) try (RecordingFile in = new RecordingFile(Path.of("/tmp/r/" + v + n + ".jfr"))) {
            while (in.hasMoreEvents()) {
                RecordedEvent e = in.readEvent();
                if (!e.getEventType().getName().equals("jdk.CPUTimeSample") || !e.hasField("stackTrace") || e.getStackTrace() == null) continue;
                out.sums[0]++;
                List<RecordedFrame> frames = e.getStackTrace().getFrames(); boolean cast = false;
                for (RecordedFrame f : frames) {
                    String t = f.getMethod().getType().getName();
                    if (MARK.matcher(t).find() || t.endsWith("actor.Creature") && OLD.contains(f.getMethod().getName())) { cast = true; break; }
                }
                if (!cast) continue;
                out.sums[1]++; out.self.merge(name(frames.get(0)), 1, Integer::sum);
                Set<String> seen = new HashSet<>();
                for (RecordedFrame f : frames) if (f.getMethod().getType().getName().contains("l2nx") && seen.add(name(f))) out.under.merge(name(f), 1, Integer::sum);
            }
        }
        return out;
    }
    static void show(String title, Map<String, Integer> b, Map<String, Integer> a) {
        System.out.println("RESULT == " + title);
        Set<String> all = new HashSet<>(b.keySet()); all.addAll(a.keySet());
        all.stream().sorted(Comparator.comparingInt(k -> -Math.max(b.getOrDefault(k, 0), a.getOrDefault(k, 0)))).limit(75)
            .forEach(k -> System.out.printf("RESULT %6d -> %6d  %s%n", b.getOrDefault(k, 0), a.getOrDefault(k, 0), k));
    }
    public static void main(String[] x) throws Exception {
        Out b = read("before"), a = read("after");
        System.out.printf("RESULT samples %d -> %d, in a cast %d -> %d%n", b.sums[0], a.sums[0], b.sums[1], a.sums[1]);
        show("inclusive", b.under, a.under); show("self", b.self, a.self);
    }
}
