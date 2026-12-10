package com.rukn.app

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.InputType
import android.text.Layout
import android.text.Selection
import android.text.Spannable
import android.text.SpannableString
import android.text.TextWatcher
import android.text.method.ArrowKeyMovementMethod
import android.text.style.BackgroundColorSpan
import android.util.TypedValue
import android.view.ActionMode
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.OverScroller
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import java.util.Locale
import androidx.annotation.NonNull
import io.flutter.FlutterInjector
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory
import java.io.File
import java.io.FileOutputStream

class MainActivity: FlutterActivity() {
    private val CHANNEL = "com.rukn.app/native"
    private var bridgeChannel: MethodChannel? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsPendingText: String? = null
    private var ttsLangStatus = "unknown"

    private fun speakChunks(text: String) {
        val engine = tts ?: return
        val max = 3500
        var i = 0
        engine.stop()
        var n = 0
        while (i < text.length) {
            var end = minOf(i + max, text.length)
            if (end < text.length) {
                val cut = text.lastIndexOfAny(charArrayOf('\n', '.', '،', '؟', '!', ' '), end)
                if (cut > i + 200) end = cut + 1
            }
            engine.speak(text.substring(i, end), TextToSpeech.QUEUE_ADD, null, "rukn_" + (n++))
            i = end
        }
    }

    private fun startSpeaking(text: String, result: MethodChannel.Result) {
        if (tts == null) {
            ttsPendingText = text
            tts = TextToSpeech(this) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    ttsReady = false
                    ttsLangStatus = "engine_error"
                } else {
                    val r = tts!!.setLanguage(Locale("ar"))
                    ttsReady = true
                    ttsLangStatus = if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) "no_arabic" else "ok"
                    val pending = ttsPendingText
                    ttsPendingText = null
                    if (pending != null && ttsLangStatus == "ok") speakChunks(pending)
                }
            }
            result.success("starting")
        } else if (!ttsReady) {
            result.success(ttsLangStatus)
        } else if (ttsLangStatus != "ok") {
            result.success(ttsLangStatus)
        } else {
            speakChunks(text)
            result.success("ok")
        }
    }

    private var initialExternalFile: Map<String, String>? = null
    private val REQUEST_PICK_FOLDER = 9411
    private var pendingFolderResult: MethodChannel.Result? = null

    override fun configureFlutterEngine(@NonNull flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        flutterEngine
            .platformViewsController
            .registry
            .registerViewFactory(
                "com.rukn.app/native_editor",
                RuknNativeEditorFactory(flutterEngine.dartExecutor.binaryMessenger)
            )
        handleIncomingIntent(intent)

        bridgeChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
        bridgeChannel!!.setMethodCallHandler { call, result ->
            when (call.method) {
                "setKeepScreenOn" -> {
                    val keep = (call.arguments as? Boolean) == true
                    if (keep) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    result.success(true)
                }
                "saveToDownloads" -> {
                    val fileName = call.argument<String>("fileName") ?: "rukn_file.txt"
                    val bytes = call.argument<ByteArray>("bytes")
                    val mimeType = call.argument<String>("mimeType") ?: "application/octet-stream"
                    if (bytes == null) {
                        result.error("INVALID", "No bytes provided", null)
                    } else {
                        val savedPath = saveFileToDownloads(fileName, bytes, mimeType)
                        result.success(savedPath)
                    }
                }
                "writeExternalFile" -> {
                    val uriStr = call.argument<String>("uri")
                    val text = call.argument<String>("content")
                    if (uriStr == null || text == null) {
                        result.success("error")
                    } else {
                        try {
                            val os = contentResolver.openOutputStream(Uri.parse(uriStr), "wt")
                            if (os == null) {
                                result.success("readonly")
                            } else {
                                os.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                                result.success("ok")
                            }
                        } catch (e: Exception) {
                            result.success("readonly")
                        }
                    }
                }
                "ttsSpeak" -> {
                    val text = call.argument<String>("text") ?: ""
                    if (text.isBlank()) result.success("empty") else startSpeaking(text, result)
                }
                "ttsStop" -> {
                    tts?.stop()
                    result.success("ok")
                }
                "ttsStatus" -> {
                    val speaking = try { tts?.isSpeaking == true } catch (e: Exception) { false }
                    result.success(if (speaking) "speaking" else ttsLangStatus)
                }
                "getInitialExternalFile" -> {
                    result.success(initialExternalFile)
                    initialExternalFile = null
                }
                "pickFolderPath" -> {
                    if (pendingFolderResult != null) {
                        try { pendingFolderResult?.success(null) } catch (_: Exception) {}
                        pendingFolderResult = null
                    }
                    try {
                        pendingFolderResult = result
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                            addFlags(
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                            )
                            try {
                                putExtra("android.content.extra.SHOW_ADVANCED", true)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    putExtra(
                                        DocumentsContract.EXTRA_INITIAL_URI,
                                        Uri.parse("content://com.android.externalstorage.documents/document/primary%3A")
                                    )
                                }
                            } catch (_: Exception) {}
                        }
                        startActivityForResult(intent, REQUEST_PICK_FOLDER)
                    } catch (_: Exception) {
                        try {
                            val basicIntent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                                addFlags(
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                                )
                            }
                            startActivityForResult(basicIntent, REQUEST_PICK_FOLDER)
                        } catch (e2: Exception) {
                            pendingFolderResult = null
                            result.error("PICKER_UNAVAILABLE", e2.localizedMessage ?: "تعذر فتح منتقي المجلدات", null)
                        }
                    }
                }
                "getFolderDisplayName" -> {
                    val uriStr = call.argument<String>("uri") ?: ""
                    result.success(resolveTreeDisplayName(uriStr))
                }
                "listFolderTxtFiles" -> {
                    val uriStr = call.argument<String>("uri") ?: ""
                    result.success(listTxtDocumentsInTree(uriStr))
                }
                "writeTreeTextFile" -> {
                    val docUri = call.argument<String>("docUri")
                    val text = call.argument<String>("content")
                    result.success(writeDocUriText(docUri, text))
                }
                "createTreeTextFile" -> {
                    val treeUri = call.argument<String>("treeUri") ?: ""
                    val fileName = call.argument<String>("fileName") ?: "note.txt"
                    val text = call.argument<String>("content") ?: ""
                    result.success(createDocInTree(treeUri, fileName, text))
                }
                "renameTreeTextFile" -> {
                    val docUri = call.argument<String>("docUri") ?: ""
                    val newName = call.argument<String>("newName") ?: "note.txt"
                    result.success(renameDocInTree(docUri, newName))
                }
                "deleteTreeTextFile" -> {
                    val docUri = call.argument<String>("docUri") ?: ""
                    result.success(deleteDocInTree(docUri))
                }
                else -> result.notImplemented()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PICK_FOLDER) {
            val pending = pendingFolderResult
            pendingFolderResult = null
            if (pending == null) return
            val treeUri = if (resultCode == Activity.RESULT_OK) data?.data else null
            if (treeUri != null) {
                try {
                    val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    contentResolver.takePersistableUriPermission(treeUri, rwFlags)
                } catch (_: Exception) {
                    try {
                        contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) {}
                }
                pending.success(treeUri.toString())
            } else {
                pending.success(null)
            }
        }
    }

    private fun resolveTreeDisplayName(treeUriStr: String): String {
        return try {
            val treeUri = Uri.parse(treeUriStr)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parts = docId.split(":")
            val tail = if (parts.size > 1) parts[1] else docId
            val seg = tail.trimEnd('/').substringAfterLast('/')
            if (seg.isNotBlank()) seg else "مجلد خارجي"
        } catch (_: Exception) {
            "مجلد خارجي"
        }
    }

    private fun listTxtDocumentsInTree(treeUriStr: String): List<Map<String, Any>> {
        val out = mutableListOf<Map<String, Any>>()
        try {
            val treeUri = Uri.parse(treeUriStr)
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val modCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    val mime = cursor.getString(mimeCol) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (!name.lowercase(Locale.ROOT).endsWith(".txt")) continue
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val text = try {
                        contentResolver.openInputStream(docUri)?.use { inp ->
                            inp.readBytes().toString(Charsets.UTF_8)
                        } ?: continue
                    } catch (_: Exception) { continue }
                    val title = name.substring(0, name.length - 4)
                    val modifiedMs = try { cursor.getLong(modCol) } catch (_: Exception) { System.currentTimeMillis() }
                    out.add(
                        mapOf(
                            "docUri" to docUri.toString(),
                            "title" to title,
                            "fileName" to name,
                            "content" to text,
                            "modifiedMs" to modifiedMs
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return out
    }

    private fun writeDocUriText(docUriStr: String?, text: String?): String {
        if (docUriStr.isNullOrBlank() || text == null) return "error"
        return try {
            val uri = Uri.parse(docUriStr)
            val os = contentResolver.openOutputStream(uri, "wt") ?: return "readonly"
            os.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            "ok"
        } catch (_: Exception) {
            "readonly"
        }
    }

    private fun createDocInTree(treeUriStr: String, fileName: String, text: String): Map<String, String>? {
        return try {
            val treeUri = Uri.parse(treeUriStr)
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = DocumentsContract.createDocument(contentResolver, parentDocUri, "text/plain", fileName)
                ?: return null
            if (text.isNotEmpty()) {
                val output = contentResolver.openOutputStream(createdUri, "wt")
                    ?: throw IllegalStateException("Document provider did not open the created file")
                output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }
            mapOf("docUri" to createdUri.toString())
        } catch (_: Exception) {
            null
        }
    }

    private fun renameDocInTree(docUriStr: String, newName: String): String? {
        return try {
            val renamed = DocumentsContract.renameDocument(contentResolver, Uri.parse(docUriStr), newName)
            renamed?.toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun deleteDocInTree(docUriStr: String): Boolean {
        return try {
            DocumentsContract.deleteDocument(contentResolver, Uri.parse(docUriStr))
        } catch (_: Exception) {
            false
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
        val pending = initialExternalFile
        if (pending != null) {
            bridgeChannel?.invokeMethod("externalFileOpened", pending)
            initialExternalFile = null
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            val uri = intent.data!!
            try {
                val title = queryFileName(uri) ?: "ملف_خارجي"
                val inputStream = contentResolver.openInputStream(uri)
                val rawBytes = inputStream!!.use { it.readBytes() }
                val decoder = Charsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                val content = decoder.decode(java.nio.ByteBuffer.wrap(rawBytes)).toString()
                initialExternalFile = mapOf("title" to title, "content" to content, "uri" to uri.toString())
            } catch (e: java.nio.charset.CharacterCodingException) {
                initialExternalFile = mapOf("error" to "الملف ليس بترميز UTF-8، لم يُفتح حتى لا يتلف عند الحفظ")
            } catch (e: Exception) {
                e.printStackTrace()
                initialExternalFile = mapOf("error" to "تعذر قراءة الملف من مكانه الأصلي")
            }
        }
    }

    private fun queryFileName(uri: Uri): String? {
        var name: String? = null
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = cursor.getString(idx)
            }
        }
        return name?.replace(".txt", "", ignoreCase = true)
    }

    private fun saveFileToDownloads(fileName: String, bytes: ByteArray, mimeType: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Rukn")
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    "Downloads/Rukn/$fileName"
                } else {
                    ""
                }
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Rukn")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { it.write(bytes) }
                file.absolutePath
            }
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }
}

class SelectionAwareEditText(context: Context) : EditText(context) {
    var selectionChangedCallback: ((Int, Int) -> Unit)? = null
    var scrollChangedCallback: ((Int, Int) -> Unit)? = null

    fun revealScrollBars() {
        awakenScrollBars()
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        selectionChangedCallback?.invoke(selStart, selEnd)
    }

    override fun onScrollChanged(horiz: Int, vert: Int, oldHoriz: Int, oldVert: Int) {
        super.onScrollChanged(horiz, vert, oldHoriz, oldVert)
        val l = layout
        val maxY = if (l != null) {
            (l.height + totalPaddingTop + totalPaddingBottom - height).coerceAtLeast(0)
        } else {
            0
        }
        scrollChangedCallback?.invoke(vert, maxY)
    }
}

class SelectionAwareTextView(context: Context) : TextView(context) {
    var selectionChangedCallback: ((Int, Int) -> Unit)? = null
    var scrollChangedCallback: ((Int, Int) -> Unit)? = null

    fun revealScrollBars() {
        awakenScrollBars()
    }

    init {
        setTextIsSelectable(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            showSoftInputOnFocus = false
        }
    }

    override fun onCheckIsTextEditor(): Boolean = false

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        selectionChangedCallback?.invoke(selStart, selEnd)
    }

    override fun onScrollChanged(horiz: Int, vert: Int, oldHoriz: Int, oldVert: Int) {
        super.onScrollChanged(horiz, vert, oldHoriz, oldVert)
        val l = layout
        val maxY = if (l != null) {
            (l.height + totalPaddingTop + totalPaddingBottom - height).coerceAtLeast(0)
        } else {
            0
        }
        scrollChangedCallback?.invoke(vert, maxY)
    }
}

class RuknNativeEditorFactory(
    private val messenger: BinaryMessenger
) : PlatformViewFactory(StandardMessageCodec.INSTANCE) {
    override fun create(context: Context, viewId: Int, args: Any?): PlatformView {
        val params = args as? Map<*, *>
        return RuknNativeEditorView(context, messenger, viewId, params)
    }
}

class RuknNativeEditorView(
    private val context: Context,
    messenger: BinaryMessenger,
    viewId: Int,
    initialParams: Map<*, *>?
) : PlatformView {
    private val channel = MethodChannel(messenger, "com.rukn.app/native_editor_$viewId")
    private val isReadOnly: Boolean = (initialParams?.get("readOnly") as? Boolean) ?: false
    private val editView: SelectionAwareEditText? = if (!isReadOnly) SelectionAwareEditText(context) else null
    private val readView: SelectionAwareTextView? = if (isReadOnly) SelectionAwareTextView(context) else null
    private val textView: TextView = editView ?: readView!!
    private val density = context.resources.displayMetrics.density

    private var suppressCallbacks = false
    private var currentHandleColor: Int = Color.parseColor("#172B4D")
    private var handlesTintedForCurrentColor = false
    private var isTintingHandles = false
    private var currentHighlightColor: Int = Color.argb(115, 229, 190, 92)
    private var currentHighlightRanges: List<Int> = emptyList()
    private var scrollAnimator: ObjectAnimator? = null
    private var isDisposed = false
    private val container = FrameLayout(context)
    private val scrollTrack = FrameLayout(context)
    private val scrollThumb = View(context)
    private val flingScroller = OverScroller(context)
    private var velocityTracker: VelocityTracker? = null
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var thumbTouchOffset = 0f
    private val flingStep = object : Runnable {
        override fun run() {
            if (isDisposed || !flingScroller.computeScrollOffset()) return
            textView.scrollTo(textView.scrollX, flingScroller.currY.coerceIn(0, computeMaxScrollY()))
            textView.postOnAnimation(this)
        }
    }

    private fun stopMotion() {
        scrollAnimator?.cancel()
        flingScroller.forceFinished(true)
        textView.removeCallbacks(flingStep)
    }

    private fun updateScrollThumb() {
        val height = scrollTrack.height
        val max = computeMaxScrollY()
        if (height <= 0) return
        scrollTrack.visibility = if (max > 0) View.VISIBLE else View.INVISIBLE
        if (max <= 0) return
        // Keep the thumb compact even when content barely exceeds the viewport.
        // Never exceed the track, including unusually small landscape layouts.
        val minThumb = (48 * density).toInt().coerceAtMost(height)
        val maxThumb = (96 * density).toInt().coerceIn(minThumb, height)
        val thumbHeight = (height.toFloat() * textView.height / (textView.height + max))
            .toInt().coerceIn(minThumb, maxThumb)
        val travel = height - thumbHeight
        val y = (travel * textView.scrollY.coerceIn(0, max).toFloat() / max).toInt()
        scrollThumb.layoutParams = FrameLayout.LayoutParams((6 * density).toInt().coerceAtLeast(1), thumbHeight, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = y }
    }

    private fun configureScrolling() {
        container.addView(textView)
        container.addView(scrollTrack, FrameLayout.LayoutParams((28 * density).toInt(), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT or Gravity.TOP))
        scrollTrack.addView(scrollThumb)
        scrollTrack.contentDescription = "شريط تمرير المستند"
        scrollThumb.background = GradientDrawable().apply {
            setColor(currentHandleColor)
            cornerRadius = 8 * density
        }
        scrollTrack.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    stopMotion()
                    thumbTouchOffset = if (event.y >= scrollThumb.top && event.y <= scrollThumb.bottom) event.y - scrollThumb.top else scrollThumb.height / 2f
                    scrollTrack.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val travel = scrollTrack.height - scrollThumb.height
                    if (travel > 0) {
                        val fraction = ((event.y - thumbTouchOffset) / travel).coerceIn(0f, 1f)
                        textView.scrollTo(textView.scrollX, (fraction * computeMaxScrollY()).toInt())
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    scrollTrack.parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> true
            }
        }
        textView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    stopMotion()
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain().also { it.addMovement(event) }
                    touchStartY = event.y
                    touchStartTime = event.eventTime
                }
                MotionEvent.ACTION_MOVE -> velocityTracker?.addMovement(event)
                MotionEvent.ACTION_UP -> {
                    velocityTracker?.let { tracker ->
                        tracker.addMovement(event)
                        tracker.computeCurrentVelocity(1000)
                        val config = ViewConfiguration.get(context)
                        val velocity = -tracker.yVelocity.toInt().coerceIn(-config.scaledMaximumFlingVelocity, config.scaledMaximumFlingVelocity)
                        if (event.eventTime - touchStartTime < ViewConfiguration.getLongPressTimeout() &&
                            kotlin.math.abs(event.y - touchStartY) > config.scaledTouchSlop &&
                            kotlin.math.abs(velocity) >= config.scaledMinimumFlingVelocity && computeMaxScrollY() > 0) {
                            flingScroller.fling(0, textView.scrollY, 0, velocity, 0, 0, 0, computeMaxScrollY())
                            textView.postOnAnimation(flingStep)
                        }
                        tracker.recycle()
                    }
                    velocityTracker = null
                }
                MotionEvent.ACTION_CANCEL -> { velocityTracker?.recycle(); velocityTracker = null }
            }
            false
        }
        scrollTrack.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateScrollThumb() }
        textView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateScrollThumb() }
    }

    private fun revealScrollBars() {
        editView?.revealScrollBars()
        readView?.revealScrollBars()
    }

    init {
        fun dp(v: Int): Int = (v * density).toInt()

        textView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        textView.background = null
        // دعم محاذاة واتجاه ثنائي اللغة (العربية من اليمين والإنجليزية من اليسار) حتى لا يتعارض سحب مقابض التحديد الإنجليزية
        // Keep the Android view itself RTL without changing the paragraph heuristic or the text.
        textView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        textView.gravity = Gravity.TOP or Gravity.START
        textView.textDirection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View.TEXT_DIRECTION_FIRST_STRONG_RTL
        } else {
            View.TEXT_DIRECTION_FIRST_STRONG
        }
        textView.textAlignment = View.TEXT_ALIGNMENT_TEXT_START
        textView.isVerticalScrollBarEnabled = false
        textView.isHorizontalScrollBarEnabled = false
        textView.setPadding(dp(20), dp(10), dp(18), dp(76))

        if (editView != null) {
            editView.inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            editView.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
            editView.movementMethod = ArrowKeyMovementMethod.getInstance()
        } else if (readView != null) {
            readView.setTextIsSelectable(true)
        }

        val cleanMenuCallback = buildCleanActionModeCallback()
        textView.customSelectionActionModeCallback = cleanMenuCallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && editView != null) {
            editView.customInsertionActionModeCallback = cleanMenuCallback
        }

        configureScrolling()
        applyStyle(initialParams)
        val initialText = (initialParams?.get("text") as? String) ?: ""
        val initBase = ((initialParams?.get("base") as? Number)?.toInt() ?: initialText.length)
            .coerceIn(0, initialText.length)
        val initExtent = ((initialParams?.get("extent") as? Number)?.toInt() ?: initBase)
            .coerceIn(0, initialText.length)
        setNativeTextAndSelection(initialText, initBase, initExtent)

        val initFrac = (initialParams?.get("initialScrollFraction") as? Number)?.toDouble() ?: 0.0
        if (initFrac > 0.0) {
            scrollToFraction(initFrac, animate = false)
        } else {
            whenLayoutReady {
                val maxY = computeMaxScrollY()
                channel.invokeMethod("onScroll", mapOf("scrollY" to textView.scrollY, "maxScrollY" to maxY))
            }
        }

        if ((initialParams?.get("autoFocus") as? Boolean) == true && editView != null) {
            editView.post {
                editView.requestFocus()
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(editView, InputMethodManager.SHOW_IMPLICIT)
            }
        }

        editView?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                textView.post {
                    if (!isDisposed) {
                        updateScrollThumb()
                        channel.invokeMethod("onScroll", mapOf("scrollY" to textView.scrollY, "maxScrollY" to computeMaxScrollY()))
                    }
                }
                if (suppressCallbacks) return
                channel.invokeMethod(
                    "onChanged",
                    mapOf(
                        "text" to (s?.toString() ?: ""),
                        "base" to editView.selectionStart,
                        "extent" to editView.selectionEnd
                    )
                )
            }
        })

        val onSel: (Int, Int) -> Unit = { selStart, selEnd ->
            if (!handlesTintedForCurrentColor && !isTintingHandles) {
                applyHandleAndCursorTint(currentHandleColor)
            }
            if (!suppressCallbacks) {
                channel.invokeMethod(
                    "onSelection",
                    mapOf("base" to selStart, "extent" to selEnd)
                )
            }
        }
        editView?.selectionChangedCallback = onSel
        readView?.selectionChangedCallback = onSel

        val onScr: (Int, Int) -> Unit = { vert, maxY ->
            updateScrollThumb()
            channel.invokeMethod("onScroll", mapOf("scrollY" to vert, "maxScrollY" to maxY))
        }
        editView?.scrollChangedCallback = onScr
        readView?.scrollChangedCallback = onScr

        channel.setMethodCallHandler { call, result ->
            when (call.method) {
                "setValue" -> {
                    val newText = call.argument<String>("text") ?: ""
                    val reqBase = call.argument<Int>("base") ?: newText.length
                    val reqExtent = call.argument<Int>("extent") ?: reqBase
                    setNativeTextAndSelection(newText, reqBase, reqExtent)
                    result.success(null)
                }
                "setStyle" -> {
                    val args = call.arguments as? Map<*, *>
                    val prevRanges = currentHighlightRanges
                    val prevHlColor = currentHighlightColor
                    applyStyle(args)
                    if (isReadOnly && (currentHighlightRanges != prevRanges || currentHighlightColor != prevHlColor)) {
                        val txt = textView.text?.toString() ?: ""
                        setNativeTextAndSelection(txt, textView.selectionStart, textView.selectionEnd)
                    }
                    result.success(null)
                }
                "requestFocus" -> {
                    textView.requestFocus()
                    if (editView != null) {
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showSoftInput(editView, InputMethodManager.SHOW_IMPLICIT)
                    }
                    result.success(null)
                }
                "hideKeyboard" -> {
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(textView.windowToken, 0)
                    textView.clearFocus()
                    result.success(null)
                }
                "scrollToEdge" -> {
                    val toTop = (call.argument<Boolean>("toTop") ?: true)
                    scrollToEdge(toTop)
                    result.success(null)
                }
                "scrollToFraction" -> {
                    val f = (call.argument<Number>("fraction")?.toDouble() ?: 0.0)
                    scrollToFraction(f, animate = false)
                    result.success(null)
                }
                "scrollToOffset" -> {
                    val off = (call.argument<Int>("offset") ?: 0)
                    scrollToOffset(off)
                    result.success(null)
                }
                else -> result.notImplemented()
            }
        }
    }

    private fun pruneActionMenu(menu: Menu?) {
        if (menu == null) return
        val allowed = if (isReadOnly) {
            setOf(android.R.id.copy, android.R.id.selectAll)
        } else {
            setOf(
                android.R.id.copy,
                android.R.id.cut,
                android.R.id.paste,
                android.R.id.selectAll
            )
        }
        for (i in menu.size() - 1 downTo 0) {
            val item = menu.getItem(i)
            if (item.itemId !in allowed) {
                menu.removeItem(item.itemId)
            }
        }
    }

    private fun buildCleanActionModeCallback(): ActionMode.Callback {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return object : ActionMode.Callback2() {
                override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                    pruneActionMenu(menu)
                    return true
                }
                override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                    pruneActionMenu(menu)
                    return true
                }
                override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false
                override fun onDestroyActionMode(mode: ActionMode?) {}
            }
        }
        return object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                pruneActionMenu(menu)
                return true
            }
            override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                pruneActionMenu(menu)
                return true
            }
            override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false
            override fun onDestroyActionMode(mode: ActionMode?) {}
        }
    }

    private fun applyHandleAndCursorTint(color: Int) {
        if (handlesTintedForCurrentColor && color == currentHandleColor) return
        currentHandleColor = color
        handlesTintedForCurrentColor = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isTintingHandles = true
            try {
                val filter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
                fun tintOne(d: Drawable?, setter: (Drawable) -> Unit): Boolean {
                    val target = d?.mutate() ?: return false
                    try { target.setTintList(null) } catch (_: Exception) {}
                    target.colorFilter = filter
                    setter(target)
                    return true
                }
                val cOk = if (editView != null) {
                    tintOne(textView.textSelectHandle) { textView.setTextSelectHandle(it) }
                } else {
                    true
                }
                val lOk = tintOne(textView.textSelectHandleLeft) { textView.setTextSelectHandleLeft(it) }
                val rOk = tintOne(textView.textSelectHandleRight) { textView.setTextSelectHandleRight(it) }
                handlesTintedForCurrentColor = cOk && lOk && rOk
                if (editView != null) {
                    val cursor = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        setSize((2.2f * density).toInt().coerceAtLeast(2), -1)
                        setColor(color)
                    }
                    editView.textCursorDrawable = cursor
                }
            } finally {
                isTintingHandles = false
            }
        }
    }

    private fun buildDisplayCharSequence(raw: String): CharSequence {
        if (!isReadOnly || currentHighlightRanges.size < 2) return raw
        val sp = SpannableString(raw)
        var i = 0
        while (i + 1 < currentHighlightRanges.size) {
            val s = currentHighlightRanges[i].coerceIn(0, raw.length)
            val e = currentHighlightRanges[i + 1].coerceIn(0, raw.length)
            if (e > s) {
                sp.setSpan(BackgroundColorSpan(currentHighlightColor), s, e, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            i += 2
        }
        return sp
    }

    private fun setNativeTextAndSelection(newText: String, reqBase: Int, reqExtent: Int) {
        suppressCallbacks = true
        try {
            if (editView != null) {
                if (editView.text?.toString() != newText) {
                    editView.setText(newText)
                }
                val len = editView.text?.length ?: 0
                val b = reqBase.coerceIn(0, len)
                val e = reqExtent.coerceIn(0, len)
                if (editView.selectionStart != b || editView.selectionEnd != e) {
                    editView.setSelection(b, e)
                }
            } else if (readView != null) {
                val seq = buildDisplayCharSequence(newText)
                readView.setText(seq, TextView.BufferType.SPANNABLE)
                val sp = readView.text as? Spannable
                if (sp != null) {
                    val len = sp.length
                    val b = reqBase.coerceIn(0, len)
                    val e = reqExtent.coerceIn(0, len)
                    if (b != e) {
                        Selection.setSelection(sp, b, e)
                    }
                }
            }
        } finally {
            suppressCallbacks = false
        }
    }

    private fun computeMaxScrollY(): Int {
        val l = textView.layout ?: return 0
        return (l.height + textView.totalPaddingTop + textView.totalPaddingBottom - textView.height)
            .coerceAtLeast(0)
    }

    private fun whenLayoutReady(action: () -> Unit) {
        if (isDisposed) return
        if (textView.layout != null && textView.height > 0) {
            textView.post {
                if (!isDisposed && textView.layout != null && textView.height > 0) action()
            }
            return
        }
        val vto = textView.viewTreeObserver
        if (vto.isAlive) {
            vto.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    if (isDisposed) {
                        if (textView.viewTreeObserver.isAlive) {
                            textView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                        }
                        return
                    }
                    if (textView.layout != null && textView.height > 0) {
                        if (textView.viewTreeObserver.isAlive) {
                            textView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                        }
                        action()
                    }
                }
            })
        }
    }

    private fun animateScrollY(targetY: Int, maxY: Int, onFinish: (() -> Unit)? = null) {
        if (isDisposed) return
        stopMotion()
        val safeTarget = targetY.coerceIn(0, maxY)
        val startY = textView.scrollY
        if (kotlin.math.abs(safeTarget - startY) <= 4) {
            textView.scrollTo(textView.scrollX, safeTarget)
            onFinish?.invoke()
            revealScrollBars()
            textView.postInvalidateOnAnimation()
            channel.invokeMethod("onScroll", mapOf("scrollY" to safeTarget, "maxScrollY" to maxY))
            return
        }
        var wasCancelled = false
        scrollAnimator = ObjectAnimator.ofInt(textView, "scrollY", startY, safeTarget).apply {
            duration = 260L
            interpolator = DecelerateInterpolator()
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    wasCancelled = true
                }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (wasCancelled || isDisposed) return
                    onFinish?.invoke()
                    revealScrollBars()
                    textView.postInvalidateOnAnimation()
                    channel.invokeMethod("onScroll", mapOf("scrollY" to textView.scrollY, "maxScrollY" to maxY))
                }
            })
            start()
        }
        revealScrollBars()
    }

    private fun scrollToEdge(toTop: Boolean) {
        if (isDisposed) return
        textView.stopNestedScroll()
        whenLayoutReady {
            val maxY = computeMaxScrollY()
            val targetY = if (toTop) 0 else maxY
            val syncCursorToEdge = {
                // نقل المؤشر بعد انتهاء حركة التمرير يمنع EditText من القفز المفاجئ أو اقتطاع الهامش السفلي
                if (!isDisposed && editView != null && editView.selectionStart == editView.selectionEnd) {
                    suppressCallbacks = true
                    try {
                        val targetOffset = if (toTop) 0 else (editView.text?.length ?: 0)
                        editView.setSelection(targetOffset)
                        channel.invokeMethod(
                            "onSelection",
                            mapOf("base" to targetOffset, "extent" to targetOffset)
                        )
                    } finally {
                        suppressCallbacks = false
                    }
                    textView.post {
                        if (!isDisposed) {
                            textView.scrollTo(textView.scrollX, targetY.coerceIn(0, computeMaxScrollY()))
                        }
                    }
                }
            }
            animateScrollY(targetY, maxY, syncCursorToEdge)
        }
    }

    private fun scrollToFraction(fraction: Double, animate: Boolean = false) {
        val f = fraction.coerceIn(0.0, 1.0)
        whenLayoutReady {
            val maxY = computeMaxScrollY()
            val targetY = (maxY * f).toInt().coerceIn(0, maxY)
            if (animate) {
                animateScrollY(targetY, maxY)
            } else {
                stopMotion()
                textView.scrollTo(textView.scrollX, targetY)
                revealScrollBars()
                textView.postInvalidateOnAnimation()
                channel.invokeMethod("onScroll", mapOf("scrollY" to targetY, "maxScrollY" to maxY))
            }
        }
    }

    private fun scrollToOffset(offset: Int) {
        whenLayoutReady {
            val l = textView.layout ?: return@whenLayoutReady
            val len = textView.text?.length ?: 0
            val safe = offset.coerceIn(0, len)
            val line = l.getLineForOffset(safe)
            val targetY = (l.getLineTop(line) - textView.height / 4).coerceAtLeast(0)
            val maxY = computeMaxScrollY()
            animateScrollY(targetY.coerceAtMost(maxY), maxY)
        }
    }

    private fun applyStyle(params: Map<*, *>?) {
        if (params == null) return
        val fontSize = (params["fontSize"] as? Number)?.toFloat() ?: 18f
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize)

        val textColor = (params["textColor"] as? Number)?.toInt() ?: Color.BLACK
        textView.setTextColor(textColor)

        val hintColor = (params["hintColor"] as? Number)?.toInt() ?: Color.GRAY
        textView.setHintTextColor(hintColor)

        val selColor = (params["selectionColor"] as? Number)?.toInt() ?: 0x44172B4D
        textView.highlightColor = selColor

        val handleColor = (params["handleColor"] as? Number)?.toInt() ?: currentHandleColor
        if (handleColor != currentHandleColor) {
            handlesTintedForCurrentColor = false
        }
        applyHandleAndCursorTint(handleColor)
        (scrollThumb.background as? GradientDrawable)?.setColor(handleColor)
        textView.post { updateScrollThumb() }
        textView.post { applyHandleAndCursorTint(handleColor) }

        val hlColor = (params["highlightColor"] as? Number)?.toInt()
        if (hlColor != null) currentHighlightColor = hlColor

        val rawRanges = params["highlightRanges"] as? List<*>
        if (rawRanges != null) {
            currentHighlightRanges = rawRanges.mapNotNull { (it as? Number)?.toInt() }
        }

        val hintText = params["hintText"] as? String
        if (hintText != null && editView != null) {
            editView.hint = hintText
        }

        val family = (params["fontFamily"] as? String) ?: "Tajawal"
        val assetPath = when (family) {
            "Tajawal" -> "assets/fonts/Tajawal-Regular.ttf"
            "Cairo" -> "assets/fonts/Cairo-Regular.ttf"
            "Almarai" -> "assets/fonts/Almarai-Regular.ttf"
            "ReadexPro" -> "assets/fonts/ReadexPro-Regular.ttf"
            "IBMPlexSansArabic" -> "assets/fonts/IBMPlexSansArabic-Regular.ttf"
            "NotoSansArabic" -> "assets/fonts/NotoSansArabic-Regular.ttf"
            "SegoeUICompat" -> "assets/fonts/SegoeUICompat-Regular.ttf"
            "ArialCompat" -> "assets/fonts/ArialCompat-Regular.ttf"
            "Amiri" -> "assets/fonts/Amiri-Regular.ttf"
            "ScheherazadeNew" -> "assets/fonts/ScheherazadeNew-Regular.ttf"
            "NotoNaskhArabic" -> "assets/fonts/NotoNaskhArabic-Regular.ttf"
            "DroidArabicNaskh" -> "assets/fonts/DroidNaskh-Regular.ttf"
            "PlaypenSansArabic" -> "assets/fonts/PlaypenSansArabic-Regular.ttf"
            "ArefRuqaa" -> "assets/fonts/ArefRuqaa-Regular.ttf"
            "ReemKufi" -> "assets/fonts/ReemKufi-Regular.ttf"
            "DroidArabicKufi" -> "assets/fonts/DroidKufi-Regular.ttf"
            else -> "assets/fonts/Tajawal-Regular.ttf"
        }
        try {
            val lookupKey = FlutterInjector.instance().flutterLoader().getLookupKeyForAsset(assetPath)
            textView.typeface = Typeface.createFromAsset(context.assets, lookupKey)
        } catch (_: Exception) {
            textView.typeface = Typeface.DEFAULT
        }

        val lineSpacing = ((params["lineSpacing"] as? Number)?.toFloat() ?: 1.45f).coerceIn(0.80f, 1.85f)
        textView.includeFontPadding = lineSpacing >= 1.0f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            textView.breakStrategy = Layout.BREAK_STRATEGY_HIGH_QUALITY
        }
        textView.setLineSpacing(0f, lineSpacing)
    }

    override fun getView(): View = container

    override fun dispose() {
        isDisposed = true
        stopMotion()
        velocityTracker?.recycle()
        velocityTracker = null
        scrollAnimator = null
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(textView.windowToken, 0)
        textView.clearFocus()
        textView.visibility = View.GONE
        editView?.selectionChangedCallback = null
        editView?.scrollChangedCallback = null
        readView?.selectionChangedCallback = null
        readView?.scrollChangedCallback = null
        channel.setMethodCallHandler(null)
    }
}
