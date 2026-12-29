package benchmark

import com.example.data.model.LiveComment
import com.example.domain.LiveMatchEngine
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.BufferOverflow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread

// Compile this against the PRE-phase-2 build. Reproduces the old downstream channel
// and matcher, not the first SharedFlow, network or Android UI.
private fun loadOld(rate:Int, seconds:Int=2) {
    val n=rate*seconds
    val q=Channel<LiveComment>(2048, BufferOverflow.DROP_OLDEST)
    val e=LiveMatchEngine()
    val start=System.nanoTime()+20_000_000
    e.startRound(listOf("answer"),true,start)
    val stop=AtomicBoolean(false)
    val durations=LongArray(n);var count=0
    val mem=Runtime.getRuntime(); val before=mem.totalMemory()-mem.freeMemory()
    val consumer=thread {
        while(true) {
            val result=q.tryReceive()
            val c=result.getOrNull()
            if(c!=null) {
                e.processCommentWithSnapshot(c)
                durations[count++]=System.nanoTime()-c.arrivedNano
            } else if(stop.get() && result.isClosed) break
            else LockSupport.parkNanos(50_000)
        }
    }
    repeat(n){i->
        val at=start+i*1_000_000_000L/rate
        while(System.nanoTime()<at) LockSupport.parkNanos((at-System.nanoTime()).coerceAtLeast(1))
        val t=System.nanoTime()
        val c=LiveComment("u$i","u$i","u$i","",if(i%25==0)"answer" else "unrelated $i",t,0,i.toLong())
        check(q.trySend(c).isSuccess)
    }
    q.close();stop.set(true);consumer.join(5000);check(!consumer.isAlive)
    val samples=durations.copyOf(count).sortedArray()
    val expected=(0 until n step 25).take(200).map{"u$it"}
    val order=e.getCurrentWinners().map{it.userId}==expected
    val elapsed=System.nanoTime()-start
    println("OLD rate=$rate n=$n processed=$count lost=${n-count} p50_us=${samples[count/2]/1000} p95_us=${samples[(count*.95).toInt()]/1000} p99_us=${samples[(count*.99).toInt()]/1000} throughput=${(count*1e9/elapsed).toInt()} heap_delta_bytes=${mem.totalMemory()-mem.freeMemory()-before} order=$order")
}
fun main(){loadOld(100,1);for(rate in listOf(100,500,1000,5000))loadOld(rate)}
