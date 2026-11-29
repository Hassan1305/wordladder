package app.wordladder.data

import android.util.Log
import app.wordladder.Fb
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source as FsSource
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import com.google.firebase.firestore.MetadataChanges
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.time.LocalDate
import java.time.ZoneId

/**
 * Firestore data layer, same layout as the web app so both apps share one account format.
 * Moments store TEXT only (word, category, visual description): camera photos never leave the phone.
 * The one exception is "My words", where the family deliberately shares a small photo with their circle.
 * Firestore keeps a local cache on Android, so writes made offline queue and sync later.
 */
object Store {
    private const val TAG = "Store"
    private val db get() = Fb.db

    private fun code6(): String {
        val abc = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        val r = SecureRandom()
        return (1..6).map { abc[r.nextInt(abc.length)] }.joinToString("")
    }

    private const val SERVER_WAIT_MS = 5_000L

    /** Server read with a short wait, then the phone's cache, so a slow network never hangs a screen. */
    /**
     * One read through a snapshot listener: the first server result, or after a short wait
     * the phone's cached result. Listeners proved more reliable than one-shot get() on
     * slow connections, and the cache answer keeps every screen working offline.
     */
    private suspend fun <S> listenOnce(register: ((S?, Exception?) -> Unit) -> ListenerRegistration, fromCache: (S) -> Boolean): S {
        var cached: S? = null
        var reg: ListenerRegistration? = null
        try {
            val fresh = withTimeoutOrNull(SERVER_WAIT_MS) {
                suspendCancellableCoroutine { cont ->
                    reg = register { snap, err ->
                        if (!cont.isActive) return@register
                        when {
                            err != null -> cont.resumeWith(Result.failure(err))
                            snap == null -> {}
                            fromCache(snap) -> cached = snap
                            else -> cont.resumeWith(Result.success(snap))
                        }
                    }
                }
            }
            return fresh ?: cached ?: throw IllegalStateException("Read timed out")
        } finally {
            reg?.remove()
        }
    }

    private suspend fun Query.fetch(): QuerySnapshot = listenOnce(
        { cb -> addSnapshotListener(MetadataChanges.INCLUDE) { s, e -> cb(s, e) } }, { it.metadata.isFromCache },
    )

    private suspend fun DocumentReference.fetch(): DocumentSnapshot = listenOnce(
        { cb -> addSnapshotListener(MetadataChanges.INCLUDE) { s, e -> cb(s, e) } }, { it.metadata.isFromCache },
    )

    fun wordId(w: String) = w.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-")

    fun todayKey(): String = LocalDate.now().toString() // yyyy-mm-dd
    fun yesterdayKey(): String = LocalDate.now().minusDays(1).toString()

    private fun profileFrom(uid: String, s: DocumentSnapshot) = Profile(
        uid = uid,
        role = Role.of(s.getString("role")),
        displayName = s.getString("displayName") ?: "",
        circleId = s.getString("circleId") ?: "",
        prefs = Prefs.from(s.get("prefs") as? Map<*, *>),
    )

    suspend fun loadProfile(uid: String): Profile? {
        val ref = db.collection("users").document(uid)
        suspend fun server(ms: Long) = try {
            withTimeoutOrNull(ms) { ref.get(FsSource.SERVER).await() }
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            null
        }
        // Quick server read; else the last known profile on this phone (works offline);
        // a phone with nothing cached (first launch) waits longer for the server.
        val s = server(SERVER_WAIT_MS)
            ?: runCatching { ref.get(FsSource.CACHE).await() }.getOrNull()?.takeIf { it.exists() }
            ?: server(30_000)
            ?: throw IllegalStateException("offline")
        return if (s.exists()) profileFrom(uid, s) else null
    }

    /** First launch on the survivor's phone: create a private circle. */
    suspend fun createCircle(uid: String, displayName: String, role: Role = Role.SURVIVOR, prefs: Prefs = Prefs()): Profile {
        val circleRef = db.collection("circles").document()
        val inviteCode = code6()
        // Circle doc must exist before the rules can check createdBy for the other writes.
        circleRef.set(mapOf("createdBy" to uid, "inviteCode" to inviteCode, "createdAt" to FieldValue.serverTimestamp())).await()
        val profile = Profile(uid, role, displayName, circleRef.id, prefs)
        db.batch().apply {
            set(db.collection("invites").document(inviteCode), mapOf("circleId" to circleRef.id))
            set(circleRef.collection("members").document(uid), mapOf("role" to "survivor", "displayName" to displayName))
            set(db.collection("users").document(uid), profileMap(profile))
        }.commit().await()
        return profile
    }

    private fun profileMap(p: Profile) = mapOf(
        "role" to p.role.key, "displayName" to p.displayName, "circleId" to p.circleId, "prefs" to p.prefs.toMap(),
    )

    class InviteNotFound : Exception("Invite code not found")

    /** Family member joins with the 6-character invite code. */
    suspend fun joinCircle(uid: String, code: String, displayName: String): Profile {
        val c = code.trim().uppercase()
        val inv = db.collection("invites").document(c).get().await()
        if (!inv.exists()) throw InviteNotFound()
        val circleId = inv.getString("circleId")!!
        db.collection("circles").document(circleId).collection("members").document(uid)
            .set(mapOf("role" to "family", "displayName" to displayName, "inviteCode" to c)).await()
        val profile = Profile(uid, Role.FAMILY, displayName, circleId, Prefs())
        db.collection("users").document(uid).set(profileMap(profile)).await()
        return profile
    }

    suspend fun inviteCode(circleId: String): String =
        db.collection("circles").document(circleId).fetch().getString("inviteCode") ?: ""

    fun savePrefs(uid: String, prefs: Prefs) {
        db.collection("users").document(uid).update("prefs", prefs.toMap())
            .addOnFailureListener { Log.w(TAG, "savePrefs", it) }
    }

    /**
     * Log a stuck moment and update the per-word summary. A word moves to the
     * "words found again" wall when it is found with fewer hints than the first time.
     * Not awaited for the server: works offline, syncs later.
     */
    suspend fun logMoment(circleId: String, m: Moment) {
        val circle = db.collection("circles").document(circleId)
        val warn = { e: Exception -> Log.w(TAG, "logMoment sync failed", e); Unit }
        circle.collection("moments").add(
            mapOf(
                "word" to m.word, "category" to m.category, "visual" to m.visual,
                "cueLevelReached" to m.cueLevelReached, "found" to m.found, "source" to m.source.key,
                "inferenceSource" to m.inferenceSource, "platform" to "android",
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).addOnFailureListener(warn)

        val id = wordId(m.word)
        val wordRef = circle.collection("words").document(id)
        val stuck = m.source != MomentSource.PRACTICE
        val prev = try {
            wordRef.get(FsSource.CACHE).await()
        } catch (e: Exception) {
            runCatching { wordRef.fetch() }.getOrNull()
        }
        if (prev == null || !prev.exists()) {
            val data = mutableMapOf<String, Any?>(
                "word" to m.word, "category" to m.category, "visual" to m.visual,
                "firstCueLevel" to m.cueLevelReached, "bestCueLevel" to m.cueLevelReached,
                "timesSeen" to 1, "lastAt" to FieldValue.serverTimestamp(),
            )
            // Only real stuck moments (not practice runs) put a word in today's deck.
            if (stuck) data["lastStuckAt"] = Timestamp.now()
            wordRef.set(data).addOnFailureListener(warn)
            return
        }
        val first = prev.getLong("firstCueLevel")?.toInt() ?: 4
        val best = prev.getLong("bestCueLevel")?.toInt() ?: 4
        val upd = mutableMapOf<String, Any>(
            "bestCueLevel" to minOf(best, m.cueLevelReached),
            "timesSeen" to (prev.getLong("timesSeen") ?: 0) + 1,
            "lastAt" to FieldValue.serverTimestamp(),
        )
        if (stuck) upd["lastStuckAt"] = Timestamp.now()
        m.visual?.let { upd["visual"] = it }
        wordRef.update(upd).addOnFailureListener(warn)
        if (m.found && m.cueLevelReached < first) {
            circle.collection("wins").document(id).set(
                mapOf(
                    "word" to m.word, "firstCueLevel" to first, "latestCueLevel" to m.cueLevelReached,
                    "foundAgainAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            ).addOnFailureListener(warn)
        }
    }

    /** Read the word summaries once so they are in the offline cache. */
    suspend fun warmCache(circleId: String) {
        runCatching { db.collection("circles").document(circleId).collection("words").get().await() }
    }

    suspend fun todaysWords(circleId: String, max: Int): List<StuckWord> {
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val q = db.collection("circles").document(circleId).collection("words")
            .whereGreaterThanOrEqualTo("lastStuckAt", Timestamp(start.epochSecond, 0))
        val snap = q.fetch()
        return snap.documents.map {
            StuckWord(
                word = it.getString("word") ?: "",
                visual = it.getString("visual"),
                category = it.getString("category"),
                bestCueLevel = it.getLong("bestCueLevel")?.toInt() ?: 4,
            )
        }.sortedByDescending { it.bestCueLevel }.take(max) // hardest first
    }

    fun subscribeWins(circleId: String, cb: (List<Win>) -> Unit): ListenerRegistration =
        db.collection("circles").document(circleId).collection("wins")
            .orderBy("foundAgainAt", Query.Direction.DESCENDING)
            .addSnapshotListener { s, e ->
                if (e != null) { Log.w(TAG, "wins", e); return@addSnapshotListener }
                cb(s?.documents.orEmpty().map { d ->
                    Win(
                        id = d.id,
                        word = d.getString("word") ?: "",
                        firstCueLevel = d.getLong("firstCueLevel")?.toInt() ?: 4,
                        latestCueLevel = d.getLong("latestCueLevel")?.toInt() ?: 4,
                        reactions = (d.get("reactions") as? Map<*, *>).orEmpty()
                            .entries.associate { (k, v) -> k.toString() to v.toString() },
                    )
                })
            }

    fun react(circleId: String, winId: String, uid: String) {
        db.collection("circles").document(circleId).collection("wins").document(winId)
            .update("reactions.$uid", "heart").addOnFailureListener { Log.w(TAG, "react", it) }
    }

    private val deckJson = Json { ignoreUnknownKeys = true }

    /** Decks from the Android app keep cards as one JSON text field; web decks use nested maps. */
    private fun deckFrom(d: DocumentSnapshot) = Deck(
        d.id,
        d.getString("cardsJson")?.let { runCatching { deckJson.decodeFromString<List<DeckCard>>(it) }.getOrNull() }
            ?: (d.get("cards") as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.let(DeckCard::from) },
    )

    /**
     * Most recent deck (today's if it exists), so an older deck still shows on a quiet day.
     * Decks are keyed by date, so today and yesterday are direct reads; older ones need a query.
     */
    suspend fun loadLatestDeck(circleId: String): Deck? {
        val decks = db.collection("circles").document(circleId).collection("decks")
        val recent = coroutineScope {
            listOf(todayKey(), yesterdayKey()).map { key -> async { runCatching { decks.document(key).fetch() }.getOrNull() } }.awaitAll()
        }
        recent.firstOrNull { it?.exists() == true }?.let { return deckFrom(it) }
        val snap = runCatching { decks.orderBy("createdAt", Query.Direction.DESCENDING).limit(1).fetch() }.getOrNull()
        return snap?.documents?.firstOrNull()?.let(::deckFrom)
    }

    suspend fun saveDeck(circleId: String, cards: List<DeckCard>, date: String = todayKey()) {
        db.collection("circles").document(circleId).collection("decks").document(date).set(
            // One flat text field: Firestore's Android SDK can spin for minutes comparing deeply
            // nested maps (cards > ladder > cues) when a document written in this session is read back.
            mapOf("status" to "ready", "cardsJson" to deckJson.encodeToString(cards), "createdAt" to FieldValue.serverTimestamp()),
        ).await()
    }

    // ---- My words -------------------------------------------------------------

    private fun items(circleId: String) = db.collection("circles").document(circleId).collection("items")

    private fun itemFrom(d: DocumentSnapshot) = MyItem(
        id = d.id, name = d.getString("name") ?: "", kind = d.getString("kind") ?: "thing",
        room = d.getString("room") ?: "",
        hints = HintPick.merge(d.get("hints") as? List<*>, d.getString("hint") ?: "", d.getString("hint2") ?: ""), hintSource = d.getString("hintSource") ?: "family",
        photo = d.getString("photo") ?: "",
        addedByName = d.getString("addedByName") ?: "",
        addedBy = d.getString("addedBy") ?: "",
    )

    fun subscribeItems(circleId: String, cb: (List<MyItem>) -> Unit): ListenerRegistration =
        items(circleId).orderBy("createdAt", Query.Direction.DESCENDING).addSnapshotListener { s, e ->
            if (e != null) { Log.w(TAG, "items", e); return@addSnapshotListener }
            cb(s?.documents.orEmpty().map(::itemFrom).filter { it.name.isNotBlank() })
        }

    suspend fun loadItems(circleId: String): List<MyItem> =
        runCatching { items(circleId).fetch().documents.map(::itemFrom).filter { it.name.isNotBlank() } }.getOrDefault(emptyList())

    /** Saved to the local cache at once and synced when online. */
    fun addItem(circleId: String, p: Profile, name: String, kind: String, room: String, hints: List<String>, photo: String, hintSource: String) {
        items(circleId).add(
            itemFields(name, kind, room, hints, photo, hintSource) +
                mapOf("addedBy" to p.uid, "addedByName" to p.displayName, "createdAt" to FieldValue.serverTimestamp()),
        ).addOnFailureListener { Log.w(TAG, "addItem", it) }
    }

    /**
     * Saves an edit (local cache at once, synced when online). The rules accept a write only when
     * addedBy is the writer, so addedBy stays as it is when they saved it themselves; when someone
     * else in the family edits it, it becomes theirs (as on the web app). createdAt never changes.
     */
    fun updateItem(circleId: String, p: Profile, item: MyItem, name: String, kind: String, room: String, hints: List<String>, photo: String, hintSource: String) {
        val owner = if (item.addedBy == p.uid) emptyMap() else mapOf("addedBy" to p.uid, "addedByName" to p.displayName)
        items(circleId).document(item.id).update(itemFields(name, kind, room, hints, photo, hintSource) + owner)
            .addOnFailureListener { Log.w(TAG, "updateItem", it) }
    }

    private fun itemFields(name: String, kind: String, room: String, hints: List<String>, photo: String, hintSource: String): Map<String, Any> {
        val clean = HintPick.clean(hints)
        // hint and hint2 stay in step with hints[0], hints[1] so older app versions still read the item.
        return mapOf(
            "name" to name.trim(), "kind" to kind, "room" to room, "hints" to clean, "hint" to clean.getOrElse(0) { "" }, "hint2" to clean.getOrElse(1) { "" },
            "hintSource" to hintSource, "photo" to photo,
        )
    }

    fun deleteItem(circleId: String, id: String) {
        items(circleId).document(id).delete().addOnFailureListener { Log.w(TAG, "deleteItem", it) }
    }

    suspend fun itemPhoto(circleId: String, id: String): String? =
        runCatching { items(circleId).document(id).fetch().getString("photo") }.getOrNull()

    /** A deck file saved by the web app in Firestore ("asset:<id>") as a data: URL. */
    suspend fun deckAssetDataUrl(circleId: String, url: String): String? {
        if (!url.startsWith("asset:")) return null
        return db.collection("circles").document(circleId).collection("deckAssets").document(url.removePrefix("asset:"))
            .fetch().getString("dataUrl")
    }
}
