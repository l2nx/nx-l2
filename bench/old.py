# the behaviour before: the timer takes them out itself, and so does who throws out
p='chronicles/high-five/server/src/main/java/app/l2nx/highfive/network/Disconnection.java'
s=open(p,encoding='utf8').read()
for a,b in (('() -> MassWork.run(Kind.PLAYER, () -> {','() -> now(() -> {'),('MassWork.run(Kind.PLAYER, () -> of(player).storeAndDelete());','now(() -> of(player).storeAndDelete());'),('    public void storeAndDeleteWith(ServerPacket packet) {','    private static void now(Runnable work) {\n        work.run();\n    }\n\n    public void storeAndDeleteWith(ServerPacket packet) {')):
    assert s.count(a)==1,a
    s=s.replace(a,b)
open(p,'w',encoding='utf8').write(s)
