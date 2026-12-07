package io.github.monticorethelion.importantthings

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Date

data class Item(
    val id: String,
    val text: String,
    val order: Double,
    val done: Boolean,
    val doneAt: Timestamp?,
    val createdAt: Timestamp?,
    val createdBy: String,
    val putAwayUntil: Timestamp?,
) {
    fun isPutAway(now: Long): Boolean = !done && (putAwayUntil?.toDate()?.time ?: 0L) > now

    fun toMap(): Map<String, Any?> = mapOf(
        "text" to text,
        "order" to order,
        "done" to done,
        "doneAt" to doneAt,
        "createdAt" to createdAt,
        "createdBy" to createdBy,
        "putAwayUntil" to putAwayUntil,
    )
}

private fun DocumentSnapshot.toItem() = Item(
    id = id,
    text = getString("text") ?: "",
    order = getDouble("order") ?: 0.0,
    done = getBoolean("done") ?: false,
    doneAt = getTimestamp("doneAt"),
    createdAt = getTimestamp("createdAt"),
    createdBy = getString("createdBy") ?: "",
    putAwayUntil = getTimestamp("putAwayUntil"),
)

data class ListState(val items: List<Item>, val error: String? = null)

/** Who may use the app, from the private `allowed` collection in Firestore. */
sealed interface Access {
    data object Checking : Access
    data object Denied : Access
    data class Error(val message: String) : Access
    data class Granted(val emails: List<String>) : Access
}

/**
 * Firestore layout:
 *   allowed/{email}               (created by hand in the Firebase console; not in the repo)
 *   users/{email}                 { name, email }
 *   lists/{ownerEmail}/items/{id} { text, order, done, doneAt, createdAt, createdBy, putAwayUntil }
 *
 * Writes don't need awaiting: Firestore applies them locally at once and syncs
 * in the background (also when offline).
 */
class Repo(private val db: FirebaseFirestore = Firebase.firestore) {

    private fun items(owner: String) =
        db.collection("lists").document(owner).collection("items")

    fun itemsFlow(owner: String): Flow<ListState> = callbackFlow {
        val reg = items(owner).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(ListState(emptyList(), err.message ?: "Couldn't load the list"))
            } else if (snap != null) {
                trySend(ListState(snap.documents.map { it.toItem() }.sortedBy { it.order }))
            }
        }
        awaitClose { reg.remove() }
    }

    /**
     * The allowed accounts. The security rules only let allowed accounts read
     * this list, so a permission error means "not allowed".
     */
    fun accessFlow(me: String): Flow<Access> = callbackFlow {
        val reg = db.collection("allowed").addSnapshotListener { snap, err ->
            when {
                err is FirebaseFirestoreException &&
                    err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(Access.Denied)
                err != null -> trySend(Access.Error(err.message ?: "Couldn't check access"))
                snap != null -> {
                    val emails = snap.documents.map { it.id.lowercase() }
                    trySend(if (me in emails) Access.Granted(emails) else Access.Denied)
                }
            }
        }
        awaitClose { reg.remove() }
    }

    fun nameFlow(email: String): Flow<String?> = callbackFlow {
        val reg = db.collection("users").document(email).addSnapshotListener { snap, _ ->
            trySend(snap?.getString("name"))
        }
        awaitClose { reg.remove() }
    }

    fun saveProfile(email: String, name: String) {
        db.collection("users").document(email)
            .set(mapOf("name" to name, "email" to email), SetOptions.merge())
    }

    fun add(owner: String, text: String, by: String, order: Double) {
        items(owner).add(
            mapOf(
                "text" to text,
                "order" to order,
                "done" to false,
                "doneAt" to null,
                "createdAt" to FieldValue.serverTimestamp(),
                "createdBy" to by,
                "putAwayUntil" to null,
            )
        )
    }

    fun setText(owner: String, id: String, text: String) {
        items(owner).document(id).update("text", text)
    }

    fun setDone(owner: String, id: String, done: Boolean) {
        items(owner).document(id).update(
            mapOf(
                "done" to done,
                "doneAt" to if (done) FieldValue.serverTimestamp() else null,
                "putAwayUntil" to null,
            )
        )
    }

    fun putAway(owner: String, id: String, until: Date?) {
        items(owner).document(id).update("putAwayUntil", until?.let { Timestamp(it) })
    }

    fun delete(owner: String, id: String) {
        items(owner).document(id).delete()
    }

    fun restore(owner: String, item: Item) {
        items(owner).document(item.id).set(item.toMap())
    }

    /** Saves a new priority order: first id = top of the list. */
    fun reorder(owner: String, ids: List<String>) {
        val batch = db.batch()
        ids.forEachIndexed { i, id -> batch.update(items(owner).document(id), "order", i.toDouble()) }
        batch.commit()
    }
}
