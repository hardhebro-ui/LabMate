package com.example.domain

import android.os.SystemClock

/**
 * Abstraction over Android's monotonic elapsed-realtime clock so stopwatch calculations
 * stay accurate across backgrounding/screen-off and remain deterministically testable.
 */
fun interface MonotonicClock {
    fun elapsedRealtimeNanos(): Long
}

class AndroidMonotonicClock : MonotonicClock {
    override fun elapsedRealtimeNanos(): Long = SystemClock.elapsedRealtimeNanos()
}
