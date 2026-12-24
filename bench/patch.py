"""Temporary, for both builds: what a pass over 20 ms or with a hit at a crowd was made of. Reads two files of the worktree given."""
import sys
root = sys.argv[1]
def r(path, pairs):
    p = f'{root}/{path}'; s = open(p, encoding='utf8').read()
    for a, c in pairs:
        assert s.count(a) == 1, (path, s.count(a), a)
        s = s.replace(a, c)
    open(p, 'w', encoding='utf8').write(s)
r('engine/core/src/main/java/app/l2nx/engine/core/loop/Loop.java', [
('''    private void runPhases(long now, boolean simulate) {
''', '''    public static String mark;
    private static final java.nio.file.Path SCHEDSTAT = java.nio.file.Path.of("/proc/thread-self/schedstat");

    /** Time on a core and time ready to run without one, both of this thread, in nanoseconds. */
    private static long[] onCoreAndWaiting() {
        try {
            final String[] parts = java.nio.file.Files.readString(SCHEDSTAT).trim().split(" ");
            // After the name in brackets, which may hold spaces: the third field is the state.
            final String stat = java.nio.file.Files.readString(java.nio.file.Path.of("/proc/thread-self/stat"));
            final String[] fields = stat.substring(stat.lastIndexOf(')') + 2).split(" ");
            long throttled = 0;
            for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of("/sys/fs/cgroup/cpu.stat"))) {
                if (line.startsWith("throttled_usec ")) {
                    throttled = Long.parseLong(line.substring(15));
                }
            }
            // Faults that read a file, time waiting for a disk in ticks of 10 ms, time the container was held back in microseconds.
            return new long[] {Long.parseLong(parts[0]), Long.parseLong(parts[1]), Long.parseLong(fields[9]), Long.parseLong(fields[39]), throttled};
        } catch (java.io.IOException e) {
            return new long[5];
        }
    }

    private long[] coreBefore;
    private long passBeganMillis;

    private void tellOfThePass(long durationNanos) {
        if (durationNanos > 20_000_000 || mark != null) {
            final long[] core = onCoreAndWaiting();
            System.out.println("PASS " + passBeganMillis + " " + durationNanos / 1_000 + " " + (core[0] - coreBefore[0]) / 1_000 + " "
                    + (core[1] - coreBefore[1]) / 1_000 + " | read " + (core[2] - coreBefore[2]) + " " + (core[3] - coreBefore[3]) * 10 + " "
                    + (core[4] - coreBefore[4]) / 1_000 + " | " + (mark == null ? "-" : mark) + " | " + breakdown(phaseNanos) + " | "
                    + slowestOfThePass());
            mark = null;
        }
    }

    private void runPhases(long now, boolean simulate) {
        coreBefore = onCoreAndWaiting();
        passBeganMillis = System.currentTimeMillis();
'''),
('''        metrics.pass(
                durationNanos,
''', '''        tellOfThePass(durationNanos);
        metrics.pass(
                durationNanos,
'''),
])
r('chronicles/high-five/server/src/main/java/app/l2nx/highfive/skill/CrowdHit.java', [
('''    static void land(Creature caster, Skill skill, List<WorldObject> targets) {
''', '''    static void land(Creature caster, Skill skill, List<WorldObject> targets) {
        app.l2nx.engine.core.loop.Loop.mark = "skill " + skill.getId() + " at " + targets.size();
'''),
])
