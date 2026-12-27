package com.urifridland.crossfitter

import android.content.Context
import android.util.Log
import androidx.core.net.toUri
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.urifridland.crossfitter.core.WatchEntry
import com.urifridland.crossfitter.core.WatchSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException

private const val TAG = "WatchLink"

class WatchLink(context: Context) {
    private val client = Wearable.getDataClient(context)

    fun send(snapshot: WatchSnapshot) {
        val data = snapshot.encoded()
        val summary = "${data.size} bytes, ${snapshot.book.lifts.size} lifts, ${snapshot.book.benchmarks.size} benchmark results, ${snapshot.workouts.size} workout days"
        client.putDataItem(PutDataRequest.create(WatchSnapshot.PATH).setData(data).setUrgent())
            .addOnSuccessListener { Log.i(TAG, "Stored watch snapshot: $summary") }
            .addOnFailureListener { Log.w(TAG, "Storing watch snapshot failed, usually because this phone has no Wear OS support: $summary: $it") }
    }

    /** Collects results that arrived while the listener could not run, such as before this app was installed. */
    fun collectWaiting(receive: (WatchEntry) -> Unit) {
        client.getDataItems("wear://*${WatchEntry.PATH_PREFIX}".toUri(), DataClient.FILTER_PREFIX)
            .addOnSuccessListener { items -> items.use { waiting -> waiting.forEach { client.receive(it, receive) } } }
            .addOnFailureListener { Log.w(TAG, "Looking for waiting watch results failed, usually because this phone has no Wear OS support: $it") }
    }
}

private fun DataClient.receive(item: DataItem, receive: (WatchEntry) -> Unit) {
    val data = item.data ?: return
    val entry = try {
        WatchEntry.decode(data)
    } catch (e: SerializationException) {
        Log.e(TAG, "Could not decode the ${data.size} byte watch entry ${item.uri}", e)
        return
    }
    receive(entry)
    deleteDataItems(item.uri)
}

/** Receives results logged on the watch, also while the app is closed. */
class WatchListener : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        val client = Wearable.getDataClient(this)
        for (event in events) {
            if (event.type == DataEvent.TYPE_CHANGED) client.receive(event.dataItem) { runBlocking(Dispatchers.Main) { appModel.receiveFromWatch(it) } }
        }
    }
}
