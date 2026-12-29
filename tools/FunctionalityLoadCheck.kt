package benchmark

import com.example.data.model.LiveComment
import com.example.data.model.RoundMode
import com.example.domain.IngressSource
import com.example.domain.IngressFrame
import com.example.domain.RoundEventInbox
import com.example.domain.LiveMatchEngine
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread

private val source = IngressSource(1, RoundMode.LIVE)
private fun comment(i: Int, stamp: Long, correct: Boolean = true, user: String = "u$i", event: String? = "e$i") =
    LiveComment(user, user, user, "", if (correct) "answer" else "unrelated $i", stamp, 0, i.toLong(), event)
private fun offer(q: RoundEventInbox, i: Int, t: Long, correct: Boolean = true, user: String = "u$i", event: String? = "e$i") {
    val ticket = q.begin(source, t) ?: error("Admission refused")
    q.complete(ticket, IngressFrame(listOf(comment(i, t, correct, user, event)), 1))
}
private fun invariants() {
    val q = RoundEventInbox(4); val engine = LiveMatchEngine()
    q.reset(engine.startRound(listOf("answer"), true, 100), source, 100, true)
    check(q.begin(source, 99) == null)
    check(engine.processComment(comment(0,99)) == null)
    check(q.begin(IngressSource(2,RoundMode.SIMULATION),101)==null)
    offer(q,1,101); offer(q,2,101,user="u1"); offer(q,3,102,event="e1")
    q.pause(); check(q.begin(source,103)==null)
    check(q.resume(source,105)); check(q.begin(source,104)==null)
    val pending=q.begin(source,106)!!
    q.close(); check(!q.isDrained()); check(q.begin(source,107)==null)
    q.complete(pending, IngressFrame(listOf(comment(4,106)),1))
    while(true) { val c=q.poll()?:break; engine.processComment(c); q.processed() }
    check(q.isDrained()); check(engine.getCurrentWinners().map{it.userId}==listOf("u1","u4"))
    check(engine.getSnapshot().uniqueParticipants==2)
    check(engine.getSnapshot().duplicateComments==2)
    q.reset(2,source,200,true); val stale=q.begin(source,200)!!
    q.reset(3,source,201,true); q.complete(stale,IngressFrame(listOf(comment(1,200)),1))
    check(q.stats().accepted==0L)
    repeat(5){offer(q,it,201L+it)}
    check(q.invalidReason!=null && q.stats().overload && q.stats().dropped==5L && q.poll()==null)
    q.reset(4,source,300,true); q.sourceLost(source)
    check(q.invalidReason!=null && q.stats().unknownLoss)
    q.reset(5,source,400,true)
    q.complete(q.begin(source,400)!!,IngressFrame(emptyList(),129,dropped=129))
    check(q.invalidReason!=null && q.stats().dropped==129L)
    val tiny=LiveMatchEngine(maxTrackedUsers=2,maxWinnersPerRound=1)
    tiny.startRound(listOf("answer"),true,0)
    tiny.processComment(comment(1,1));tiny.processComment(comment(2,2));tiny.processComment(comment(3,3))
    check(tiny.isIntegrityLost());check(tiny.getCurrentWinners().size==1)
    val aliases=LiveMatchEngine()
    aliases.startRound(listOf("answer"),true,0)
    aliases.processComment(comment(1,1,user="handle:alias").copy(uniqueUsername="alias"))
    aliases.processComment(comment(2,2,user="stable-42").copy(uniqueUsername="alias"))
    aliases.processComment(comment(3,3,user="stable-42").copy(uniqueUsername="renamed"))
    check(aliases.getCurrentWinners().size==1 && aliases.getSnapshot().uniqueParticipants==1)
    aliases.processComment(comment(4,4,user="other-stable").copy(uniqueUsername="alias"))
    check(aliases.isIntegrityLost())
    q.reset(6,source,500,true);offer(q,1,502);offer(q,2,501)
    check(q.invalidReason!=null && q.stats().unknownLoss)
    println("INVARIANTS PASS (prestart, source, duplicates, pause, drain, generation, overflow, disconnect, frame limit, participant cap, identity aliases, nonmonotonic time)")
}
private fun load(rate:Int, seconds:Int=2) {
    val n=rate*seconds
    val q=RoundEventInbox();val e=LiveMatchEngine();val lock=Any()
    val start=System.nanoTime()+20_000_000
    q.reset(e.startRound(listOf("answer"),true,start),source,start,true)
    val stop=AtomicBoolean(false);val durations=LongArray(n);var count=0
    val mem=Runtime.getRuntime();val before=mem.totalMemory()-mem.freeMemory()
    val consumer=thread {
        while(!stop.get()||!q.isDrained()){
            val consumed=synchronized(lock) {
                val c=q.poll()?:return@synchronized false
                e.processCommentWithSnapshot(c);q.processed()
                durations[count++]=System.nanoTime()-c.arrivedNano
                true
            }
            if(!consumed) { if(q.invalidReason!=null) break; LockSupport.parkNanos(50_000) }
        }
    }
    repeat(n){i->
        val at=start+i*1_000_000_000L/rate
        while(System.nanoTime()<at) LockSupport.parkNanos((at-System.nanoTime()).coerceAtLeast(1))
        val t=System.nanoTime()
        // Same linearized admission and consumer match lock as VM; parse is not included.
        val ticket=synchronized(lock){q.begin(source,t)}?:error("Rejected at $rate")
        synchronized(lock){q.complete(ticket,IngressFrame(listOf(comment(i,t,i%25==0)),1))}
    }
    synchronized(lock){q.close()}; stop.set(true); consumer.join(5000)
    check(!consumer.isAlive);check(q.invalidReason==null);check(count==n);check(q.isDrained())
    val expected=(0 until n step 25).take(200).map{"u$it"}
    check(e.getCurrentWinners().map{it.userId}==expected)
    check(e.getSnapshot().uniqueParticipants==n)
    durations.sort();val elapsed=System.nanoTime()-start
    val memDelta=mem.totalMemory()-mem.freeMemory()-before
    println("LOAD rate=$rate n=$n processed=$count dropped=${q.stats().dropped} peak=${q.stats().peakBacklog} p50_us=${durations[n/2]/1000} p95_us=${durations[(n*.95).toInt()]/1000} p99_us=${durations[(n*.99).toInt()]/1000} throughput=${(n*1e9/elapsed).toInt()} heap_delta_bytes=$memDelta winners=${expected.size} order=PASS")
}
fun main(){invariants();load(100,1);for(rate in listOf(100,500,1000,5000))load(rate)}
