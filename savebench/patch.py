"""Adds ItemSaveBenchmark: one item changes, the part of the items is compared and gets the answer of its commit. From the root of a checkout."""
D='chronicles/high-five/server/src/jmh/java/app/l2nx/highfive/partition/'
p=D+'CharacterFixture.java'; s=open(p,encoding='utf-8').read(); a='    private <K, R> void commit(AggregatePart<K, R> part) {'; assert s.count(a)==1
s=s.replace(a,'''    private int saved;
    private List<Item> bag;

    void saveOneChangedItem(AggregatePart<?, ?> part) {
        if (bag == null) {
            bag = player.getInventory().getItems().stream().toList();
        }
        final Item item = bag.get(saved++ % bag.size());
        item.setCount(item.getCount() + 1);
        commit(part);
    }

'''+a); open(p,'w',encoding='utf-8',newline='\n').write(s)
open(D+'ItemSaveBenchmark.java','w',encoding='utf-8',newline='\n').write('''package app.l2nx.highfive.partition;

import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(3)
@State(Scope.Thread)
public class ItemSaveBenchmark {
    @Param({"150", "1000"})
    public int items;

    private CharacterFixture fixture;
    private AggregatePart<?, ?> part;

    @Setup
    public void setUp() {
        fixture = new CharacterFixture(200, items - items * 2 / 15, items * 2 / 15);
        fixture.open();
        part = fixture.savedParts().stream().filter(each -> each.table().equals("items")).findFirst().orElseThrow();
    }

    @TearDown
    public void tearDown() {
        fixture.close();
    }

    @Benchmark
    public void save() {
        fixture.saveOneChangedItem(part);
    }
}
''')
