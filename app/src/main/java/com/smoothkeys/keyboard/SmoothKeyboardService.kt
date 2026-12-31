package com.smoothkeys.keyboard

import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.core.view.WindowCompat

class SmoothKeyboardService : InputMethodService(), KeyboardView.Listener {

    private var kv: KeyboardView? = null
    private val uiHandler = Handler(Looper.getMainLooper())
    private val shiftRunnable = Runnable { updateShiftNow() }

    private lateinit var corrector: AutoCorrector
    private var autoCap = false
    private var autoCorrect = true
    private var correctionAllowed = true
    private var lastCorrection: Pair<String, String>? = null   // (orihinal, itinama)
    private var lastSeparator = " "

    override fun onCreate() {
        super.onCreate()
        corrector = AutoCorrector(this)
    }

    override fun onCreateInputView(): View {
        val v = KeyboardView(this)
        v.listener = this
        v.loadPrefs()
        kv = v
        return v
    }

    // huwag mag-fullscreen kahit landscape
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val v = kv ?: return
        v.refreshTheme()
        v.loadPrefs()
        if (!restarting) {
            val cls = info.inputType and InputType.TYPE_MASK_CLASS
            v.resetState(cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE)
        }
        v.setEnterLabel(enterLabelFor(info))
        applyNavBar(v)

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        autoCap = prefs.getBoolean(PREF_AUTOCAP, false)
        autoCorrect = prefs.getBoolean(PREF_AUTOCORRECT, true)
        lastCorrection = null
        val type = info.inputType
        val variation = type and InputType.TYPE_MASK_VARIATION
        correctionAllowed = (type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT &&
            variation != InputType.TYPE_TEXT_VARIATION_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_URI &&
            variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS &&
            variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
        updateShift()
    }

    // kulayan ang navigation bar sa ilalim para walang itim na guhit
    private fun applyNavBar(v: KeyboardView) {
        val w = window?.window ?: return
        val edge = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getBoolean(PREF_EDGE, true)
        // edge-to-edge: transparent ang nav bar at ang glass ang lumalabas sa likod nito
        w.navigationBarColor = if (edge) Color.TRANSPARENT else v.navBarColor
        WindowCompat.setDecorFitsSystemWindows(w, !edge)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            w.navigationBarDividerColor = Color.TRANSPARENT
        }
        WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightNavigationBars = !v.isNight
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        kv?.cancelAll()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int,
        newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd
        )
        updateShift()
    }

    // ------------------------------------------------------------ KeyboardView.Listener

    override fun onText(text: String) {
        val ic = currentInputConnection ?: return
        lastCorrection = null
        val isSeparator = text.length == 1 && (text[0] == ' ' || text[0] in ".,!?;:")
        if (autoCorrect && correctionAllowed && isSeparator && tryAutoCorrect(ic, text)) {
            updateShift()
            return
        }
        ic.commitText(text, 1)
        updateShift()
    }

    /** Itatama ang salitang kakatapos lang i-type, kasabay ng paglalagay ng space/bantas. */
    private fun tryAutoCorrect(ic: InputConnection, separator: String): Boolean {
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return false
        val end = before.length
        var start = end
        while (start > 0 && (before[start - 1].isLetter() || before[start - 1] == '\'')) start--
        if (start == end) return false
        if (before[start] == '\'' || before[end - 1] == '\'') return false
        if (start > 0 && (before[start - 1].isDigit() || before[start - 1] in "@/.#_:-")) return false
        val word = before.substring(start)
        val fix = corrector.correct(word) ?: return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(fix + separator, 1)
        ic.endBatchEdit()
        lastCorrection = word to fix
        lastSeparator = separator
        return true
    }

    override fun onBackspace() {
        // kapag binura agad pagkatapos ng auto-correct: ibalik ang orihinal at huwag na itong itama ulit
        val lc = lastCorrection
        val ic = currentInputConnection
        if (lc != null && ic != null) {
            val expected = lc.second + lastSeparator
            if (ic.getTextBeforeCursor(expected.length, 0)?.toString() == expected) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(expected.length, 0)
                ic.commitText(lc.first, 1)
                ic.endBatchEdit()
                corrector.learn(lc.first)
                lastCorrection = null
                updateShift()
                return
            }
        }
        lastCorrection = null
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        updateShift()
    }

    override fun onEnter() {
        val info = currentInputEditorInfo
        if (info == null) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            return
        }
        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val noAction = info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (noAction || action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        } else {
            currentInputConnection?.performEditorAction(action)
        }
    }

    override fun onMoveCursor(steps: Int) {
        val key = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(minOf(kotlin.math.abs(steps), 8)) { sendDownUpKeyEvents(key) }
        lastCorrection = null
    }

    override fun onReplaceLast(text: String) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(1, 0)
        ic.commitText(text, 1)
        ic.endBatchEdit()
        lastCorrection = null
        updateShift()
    }

    override fun onSwitchKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (!switchToNextInputMethod(false)) imm.showInputMethodPicker()
        } else {
            imm.showInputMethodPicker()
        }
    }

    // ------------------------------------------------------------ helpers

    // pinagsasama ang sunod-sunod na tawag para hindi bumagal ang pag-type (binder call ang getCursorCapsMode)
    private fun updateShift() {
        uiHandler.removeCallbacks(shiftRunnable)
        uiHandler.postDelayed(shiftRunnable, 40L)
    }

    private fun updateShiftNow() {
        if (!autoCap) {
            kv?.setAutoShift(false)
            return
        }
        val info = currentInputEditorInfo ?: return
        val ic = currentInputConnection ?: return
        val caps = if (info.inputType != InputType.TYPE_NULL) ic.getCursorCapsMode(info.inputType) else 0
        kv?.setAutoShift(caps != 0)
    }

    private fun enterLabelFor(info: EditorInfo): String {
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return "return"
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> "go"
            EditorInfo.IME_ACTION_SEARCH -> "search"
            EditorInfo.IME_ACTION_SEND -> "send"
            EditorInfo.IME_ACTION_NEXT -> "next"
            EditorInfo.IME_ACTION_DONE -> "done"
            EditorInfo.IME_ACTION_PREVIOUS -> "prev"
            else -> "return"
        }
    }
}
